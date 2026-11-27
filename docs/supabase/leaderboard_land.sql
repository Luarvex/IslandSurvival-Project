-- 競賽版：排行榜「島嶼面積」（owned tiles）. Run once in the Supabase SQL Editor, after
-- schema.sql and social.sql. Safe to run again.
--
-- The land is counted from each cloud save itself (a trigger), so save_game doesn't change and
-- both the competition build and the full version keep uploading as before. leaderboard() gets
-- a third kind, 'land', and every row now also carries `land`; older apps ignore the extra
-- column.

alter table public.saves add column if not exists land int not null default 0;

-- Owned tiles in a save file: data → tables → tile, rows with owned = 1.
create or replace function public.save_land(p_data jsonb)
returns int language sql immutable set search_path = public as $$
  select coalesce((
    select count(*)::int
      from jsonb_array_elements(case when jsonb_typeof(p_data->'tables'->'tile') = 'array'
                                     then p_data->'tables'->'tile' else '[]'::jsonb end) t
     where coalesce(t->>'owned', '1') in ('1', 'true')
  ), 0);
$$;

create or replace function public.saves_set_land()
returns trigger language plpgsql set search_path = public as $$
begin
  new.land := public.save_land(new.data);
  return new;
end;
$$;

drop trigger if exists saves_set_land on public.saves;
create trigger saves_set_land before insert or update of data on public.saves
  for each row execute function public.saves_set_land();

-- Saves uploaded before this script.
update public.saves set land = public.save_land(data) where land = 0;

create index if not exists saves_land_rank on public.saves (land desc, level desc);

-- Top 500 by level, focus minutes or land (ties share a place), plus the caller's own row.
-- Admins and flagged saves are left out, as before.
drop function if exists public.leaderboard(text);
create or replace function public.leaderboard(p_by text default 'level')
returns table (place bigint, name text, username text, island_name text, level int, focus_minutes bigint, is_me boolean, land int)
language plpgsql stable security definer set search_path = public as $$
declare me uuid := auth.uid();
begin
  if me is null then raise exception 'not_signed_in'; end if;
  if p_by not in ('level', 'focus', 'land') then raise exception 'bad_kind'; end if;
  return query
    with ranked as (
      select s.user_id,
             case p_by
               when 'focus' then rank() over (order by s.focus_minutes desc, s.level desc)
               when 'land'  then rank() over (order by s.land desc, s.level desc)
               else rank() over (order by s.level desc, s.focus_minutes desc) end as r,
             s.level, s.focus_minutes, s.land, coalesce(s.island_name, p.island_name) as island
        from public.saves s
        join public.profiles p on p.id = s.user_id
       where p.role <> 'admin' and not s.flagged
    )
    , top as (
      select * from ranked order by r, user_id limit 500
    )
    select k.r, public.player_name(k.user_id), p.username::text, k.island, k.level, k.focus_minutes, k.user_id = me, k.land
      from top k join public.profiles p on p.id = k.user_id
    union all
    select k.r, public.player_name(k.user_id), p.username::text, k.island, k.level, k.focus_minutes, true, k.land
      from ranked k join public.profiles p on p.id = k.user_id
     where k.user_id = me and not exists (select 1 from top t where t.user_id = me);
end;
$$;

revoke all on function public.leaderboard(text) from public, anon;
grant execute on function public.leaderboard(text) to authenticated;
