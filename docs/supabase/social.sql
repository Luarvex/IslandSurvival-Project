-- 孤島求生: 排行榜與好友專注紀錄 (0.53.0)
-- Run after schema.sql, roles.sql and friends.sql. Safe to run again.
--
--   focus_stats            each player's focus summary (last 30 days, totals), uploaded by the app
--   share_focus(summary)   the app uploads its own summary (after each cloud save)
--   friend_focus(friend)   a friend's summary (friends only; yourself too)
--   leaderboard(by)        the top 500 island owners by 'level' or 'focus', plus your own place;
--                          admins are not ranked

-- 0.54.0: saves whose numbers can't be right are flagged (left off the leaderboard, no free gifts).
alter table public.saves add column if not exists flagged boolean not null default false;

create table if not exists public.focus_stats (
  user_id    uuid primary key references auth.users (id) on delete cascade,
  summary    jsonb not null,
  updated_at timestamptz not null default now()
);
alter table public.focus_stats enable row level security;
drop policy if exists "focus_stats: mine" on public.focus_stats;
create policy "focus_stats: mine" on public.focus_stats for select to authenticated
  using (user_id = auth.uid());

create index if not exists saves_level_rank on public.saves (level desc, focus_minutes desc);
create index if not exists saves_focus_rank on public.saves (focus_minutes desc, level desc);

-- The app's summary: {"days":[{"d":"2026-11-06","m":45,"s":2}, ...], "total":…, "sessions":…, "streak":…, "goal":…}
create or replace function public.share_focus(p_summary jsonb)
returns void language plpgsql security definer set search_path = public as $$
declare me uuid := auth.uid();
begin
  if me is null then raise exception 'not_signed_in'; end if;
  if p_summary is null or jsonb_typeof(p_summary) <> 'object' or octet_length(p_summary::text) > 8192 then
    raise exception 'bad_summary';
  end if;
  if jsonb_typeof(p_summary->'days') <> 'array' or jsonb_array_length(p_summary->'days') > 31 then
    raise exception 'bad_summary';
  end if;
  insert into public.focus_stats (user_id, summary, updated_at) values (me, p_summary, now())
  on conflict (user_id) do update set summary = excluded.summary, updated_at = now();
end;
$$;

-- A friend's focus summary (null when they haven't shared one yet).
create or replace function public.friend_focus(p_friend uuid)
returns jsonb language plpgsql stable security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  result jsonb;
begin
  if me is null then raise exception 'not_signed_in'; end if;
  if p_friend <> me and not public.are_friends(me, p_friend) then raise exception 'not_friends'; end if;
  select f.summary || jsonb_build_object('updated_at', f.updated_at) into result
    from public.focus_stats f where f.user_id = p_friend;
  return result;
end;
$$;

-- Top 500 (by level then focus minutes, or by focus minutes then level), and the caller's own
-- row (is_me) even when it is further down. Admins and flagged saves (schema.sql) are left
-- out; ties share a place.
-- Rows come in no particular order (the app sorts by place).
drop function if exists public.leaderboard(text);
create or replace function public.leaderboard(p_by text default 'level')
returns table (place bigint, name text, username text, island_name text, level int, focus_minutes bigint, is_me boolean)
language plpgsql stable security definer set search_path = public as $$
declare me uuid := auth.uid();
begin
  if me is null then raise exception 'not_signed_in'; end if;
  if p_by not in ('level', 'focus') then raise exception 'bad_kind'; end if;
  return query
    with ranked as (
      select s.user_id,
             case when p_by = 'focus'
                  then rank() over (order by s.focus_minutes desc, s.level desc)
                  else rank() over (order by s.level desc, s.focus_minutes desc) end as r,
             s.level, s.focus_minutes, coalesce(s.island_name, p.island_name) as island
        from public.saves s
        join public.profiles p on p.id = s.user_id
       where p.role <> 'admin' and not s.flagged
    )
    , top as (
      select * from ranked order by r, user_id limit 500
    )
    select k.r, public.player_name(k.user_id), p.username::text, k.island, k.level, k.focus_minutes, k.user_id = me
      from top k join public.profiles p on p.id = k.user_id
    union all
    select k.r, public.player_name(k.user_id), p.username::text, k.island, k.level, k.focus_minutes, true
      from ranked k join public.profiles p on p.id = k.user_id
     where k.user_id = me and not exists (select 1 from top t where t.user_id = me);
end;
$$;

revoke all on function public.share_focus(jsonb) from public, anon;
revoke all on function public.friend_focus(uuid) from public, anon;
revoke all on function public.leaderboard(text) from public, anon;
grant execute on function public.share_focus(jsonb)  to authenticated;
grant execute on function public.friend_focus(uuid)  to authenticated;
grant execute on function public.leaderboard(text)   to authenticated;
