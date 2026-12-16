-- 1.0.10：管理員的專注分類（只有 admin 的 App 會上傳），讓後台一鍵清掉「其他・測試」的專注。
-- 清掉的是伺服器上的：團隊專注（team_focus）、一起專注的時段（focus_sessions），
-- 以及「還在進行中」的副本傷害（扣回副本進度）。已經打完或過期的副本不動（獎勵已經算了）。
-- 可重複執行。

create table if not exists public.focus_tags (
  user_id     uuid not null references auth.users(id) on delete cascade,
  session_key text not null check (char_length(session_key) between 1 and 64),
  started_at  timestamptz not null,
  tag         text not null check (char_length(tag) between 1 and 40),
  at          timestamptz not null default now(),
  primary key (user_id, session_key)
);
alter table public.focus_tags enable row level security;
revoke all on public.focus_tags from anon, authenticated;

-- [{s: 開始時間 ms, t: "OTHER/測試"}]，最多 200 筆。不是管理員就什麼都不存。
create or replace function public.tag_focus_sessions(p_sessions jsonb)
returns integer language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  x jsonb;
  n int := 0;
begin
  if me is null then raise exception 'not_signed_in'; end if;
  if not exists (select 1 from public.profiles where id = me and role = 'admin') then return 0; end if;
  if p_sessions is null or jsonb_typeof(p_sessions) <> 'array' or jsonb_array_length(p_sessions) > 200 then
    raise exception 'bad_sessions';
  end if;
  for x in select * from jsonb_array_elements(p_sessions) loop
    continue when jsonb_typeof(x->'s') <> 'number' or jsonb_typeof(x->'t') <> 'string';
    continue when char_length(x->>'t') not between 1 and 40;
    insert into public.focus_tags (user_id, session_key, started_at, tag)
    values (me, 's' || ((x->>'s')::numeric::bigint)::text, to_timestamp((x->>'s')::numeric / 1000), x->>'t')
    on conflict (user_id, session_key) do update set tag = excluded.tag, at = now();
    n := n + 1;
  end loop;
  delete from public.focus_tags where user_id = me and started_at < now() - interval '60 days';
  return n;
end;
$$;
revoke all on function public.tag_focus_sessions(jsonb) from public, anon;
grant execute on function public.tag_focus_sessions(jsonb) to authenticated;

-- 後台：所有管理員標成 p_tag（預設「其他・測試」）的專注。p_run = false 只看數量，true 才刪。
create or replace function public.admin_purge_test_focus(p_run boolean default false, p_tag text default 'OTHER/測試')
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  k record;
  h record;
  n_sessions int := 0;
  n_team int := 0;
  n_raid int := 0;
  n_raid_min int := 0;
  n_minutes int := 0;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  for k in
    select t.user_id, t.session_key, t.started_at from public.focus_tags t
      join public.profiles p on p.id = t.user_id and p.role = 'admin'
     where t.tag = p_tag or t.tag = 'MINE:' || p_tag
  loop
    n_sessions := n_sessions + 1;
    n_minutes := n_minutes + coalesce((select max(f.minutes) from public.team_focus f
                                        where f.user_id = k.user_id and f.session_key = k.session_key), 0);
    n_team := n_team + (select count(*) from public.team_focus f where f.user_id = k.user_id and f.session_key = k.session_key);
    for h in
      select x.raid_id, x.minutes from public.team_raid_hits x
        join public.team_raids r on r.id = x.raid_id and r.won_at is null and r.ends_at > now()
       where x.user_id = k.user_id and x.session_key = k.session_key
    loop
      n_raid := n_raid + 1;
      n_raid_min := n_raid_min + h.minutes;
      if p_run then
        update public.team_raids set done = greatest(0, done - h.minutes) where id = h.raid_id;
        delete from public.team_raid_hits where user_id = k.user_id and session_key = k.session_key and raid_id = h.raid_id;
      end if;
    end loop;
    if p_run then
      delete from public.team_focus where user_id = k.user_id and session_key = k.session_key;
      delete from public.focus_sessions where user_id = k.user_id and started_at = k.started_at;
      delete from public.focus_tags where user_id = k.user_id and session_key = k.session_key;
    end if;
  end loop;
  return jsonb_build_object('sessions', n_sessions, 'minutes', n_minutes, 'team_rows', n_team,
                            'raid_hits', n_raid, 'raid_minutes', n_raid_min, 'done', p_run);
end;
$$;
revoke all on function public.admin_purge_test_focus(boolean, text) from public, anon;
grant execute on function public.admin_purge_test_focus(boolean, text) to authenticated;
