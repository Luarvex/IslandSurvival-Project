-- 1.0.11：團隊副本要隊員按「加入」才算參加。
-- * 提供副本的人自動加入。其他隊員在副本卡片按「加入」或「不參加」；不參加的之後還可以改成加入。
-- * 只有加入的人，專注才會打這個副本（專注要在加入之後才結束），打贏也只有他們有獎勵（獎勵本來就照出力算）。
-- * 血量照「加入的人數」算（至少 2 人）：開始時算一次，開始後每多一個人加入就再加一人份的血量和怒氣。
-- * 已經在進行中的副本：提供的人和已經打過的人自動算加入，其他人要按加入。
-- 需要 teams.sql、multi_team.sql、raid_balance.sql 之後執行。可重複執行。

create table if not exists public.team_raid_joins (
  raid_id bigint not null references public.team_raids(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  status  text not null check (status in ('in', 'out')),
  at      timestamptz not null default now(),
  primary key (raid_id, user_id)
);
create index if not exists team_raid_joins_user on public.team_raid_joins (user_id);
alter table public.team_raid_joins enable row level security;
revoke all on public.team_raid_joins from anon, authenticated;

-- 副本還沒結束的：提供的人、已經打過的人算加入（只在第一次執行時有作用）。
insert into public.team_raid_joins (raid_id, user_id, status, at)
select r.id, r.started_by, 'in', r.created_at from public.team_raids r
 where r.started_by is not null and r.won_at is null and (r.ends_at is null or r.ends_at > now())
on conflict do nothing;
insert into public.team_raid_joins (raid_id, user_id, status, at)
select distinct h.raid_id, h.user_id, 'in', r.created_at from public.team_raid_hits h
  join public.team_raids r on r.id = h.raid_id
 where r.won_at is null and (r.ends_at is null or r.ends_at > now())
on conflict (raid_id, user_id) do update set status = 'in', at = least(public.team_raid_joins.at, excluded.at);

-- 提供副本的人自動加入。
create or replace function public.team_raid_owner_joins()
returns trigger language plpgsql security definer set search_path = public as $$
begin
  if new.started_by is not null then
    insert into public.team_raid_joins (raid_id, user_id, status, at) values (new.id, new.started_by, 'in', new.created_at)
    on conflict (raid_id, user_id) do update set status = 'in';
  end if;
  return new;
end;
$$;
drop trigger if exists team_raid_owner_joins on public.team_raids;
create trigger team_raid_owner_joins after insert on public.team_raids
  for each row execute function public.team_raid_owner_joins();

-- 加入的時間（沒加入：null）。
create or replace function public.raid_joined_at(p_raid bigint, p_user uuid)
returns timestamptz language sql stable security definer set search_path = public as $$
  select j.at from public.team_raid_joins j where j.raid_id = p_raid and j.user_id = p_user and j.status = 'in';
$$;
revoke all on function public.raid_joined_at(bigint, uuid) from public, anon, authenticated;

create or replace function public.raid_joined_count(p_raid bigint)
returns integer language sql stable security definer set search_path = public as $$
  select count(*)::int from public.team_raid_joins j
    join public.team_raids r on r.id = j.raid_id
    join public.team_members m on m.team_id = r.team_id and m.user_id = j.user_id
   where j.raid_id = p_raid and j.status = 'in';
$$;
revoke all on function public.raid_joined_count(bigint) from public, anon, authenticated;

-- 隊員按「加入」（p_in = true）或「不參加」。加入後不能退出。回傳目前的團隊。
create or replace function public.join_team_raid(p_raid bigint, p_in boolean)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  r public.team_raids;
  s record;
  was text;
  n int;
begin
  if me is null then raise exception 'not_signed_in'; end if;
  perform public.study_room_guard(me);
  select * into r from public.team_raids where id = p_raid for update;
  if r.id is null or not exists (select 1 from public.team_members m where m.team_id = r.team_id and m.user_id = me) then
    raise exception 'no_raid';
  end if;
  if r.won_at is not null or (r.ends_at is not null and r.ends_at <= now()) then raise exception 'raid_over'; end if;
  select status into was from public.team_raid_joins where raid_id = r.id and user_id = me;
  if was = 'in' then
    if p_in then return public.my_team(); end if;
    raise exception 'raid_joined';
  end if;
  if not p_in then
    insert into public.team_raid_joins (raid_id, user_id, status) values (r.id, me, 'out')
    on conflict (raid_id, user_id) do update set status = 'out', at = now();
    return public.my_team();
  end if;
  insert into public.team_raid_joins (raid_id, user_id, status) values (r.id, me, 'in')
  on conflict (raid_id, user_id) do update set status = 'in', at = now();
  -- Joined after the start: one more person's HP and rage (the first 2 are in the base).
  if r.started_at is not null then
    n := public.raid_joined_count(r.id);
    if n > 2 then
      select * into s from public.raid_spec(r.kind);
      update public.team_raids set hp = hp + s.per_member, rage_max = rage_max + s.rage_per_member where id = r.id;
    end if;
  end if;
  return public.my_team();
end;
$$;
revoke all on function public.join_team_raid(bigint, boolean) from public, anon;
grant execute on function public.join_team_raid(bigint, boolean) to authenticated;

-- 開始：血量照加入的人數；今天已經完成的專注只算加入的人、在加入之後結束的。
create or replace function public.begin_team_raid()
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  tid bigint := public.current_team(auth.uid());
  r public.team_raids;
  s record;
  n int;
  f record;
begin
  perform public.study_room_guard(me);
  if tid is null then raise exception 'not_in_team'; end if;
  select * into r from public.team_raids where team_id = tid and started_at is null order by created_at desc limit 1 for update;
  if r.id is null then raise exception 'no_raid'; end if;
  if r.started_by is distinct from me then raise exception 'not_raid_owner'; end if;
  perform public.team_guard(tid);
  select * into s from public.raid_spec(r.kind);
  n := public.raid_joined_count(r.id);
  update public.team_raids
     set hp = s.per_member * greatest(n, 2), rage_max = s.rage_per_member * greatest(n, 2),
         started_at = now(),
         -- 群島月卡: a day longer.
         ends_at = now() + make_interval(hours => s.hours + case when public.team_has_card(tid) then 24 else 0 end)
   where id = r.id;
  for f in select x.user_id, x.session_key, x.minutes, x.pct from public.team_focus x
             join public.team_raid_joins j on j.raid_id = r.id and j.user_id = x.user_id and j.status = 'in'
            where x.team_id = tid and x.started_at + make_interval(mins => x.minutes) >= public.raid_day_start()
              and x.started_at + make_interval(mins => x.minutes) >= j.at
              and not exists (select 1 from public.team_raid_hits h
                               where h.user_id = x.user_id and h.session_key = x.session_key and h.raid_id = r.id)
            order by x.started_at loop
    perform public.raid_apply_hit(r.id, f.user_id, f.session_key, public.raid_damage(f.minutes, f.pct));
  end loop;
  return public.my_team();
end;
$$;

-- 一次專注打團隊的副本：沒加入的不打（回傳 joined = false），加入前就結束的專注不算傷害。
create or replace function public.report_raid_focus_team(p_me uuid, p_team bigint, p_key text, p_started_ms bigint, p_minutes integer, p_pct integer)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  r public.team_raids;
  st timestamptz;
  en timestamptz;
  dmg int;
  before int;
  joined timestamptz;
begin
  if exists (select 1 from public.teams where id = p_team and suspended_at is not null) then return null; end if;
  if p_started_ms is not null and coalesce(p_minutes, 0) > 0 then
    st := to_timestamp(p_started_ms / 1000.0);
    if st + make_interval(mins => least(p_minutes, 240)) between now() - interval '1 day' and now() + interval '5 minutes' then
      insert into public.team_focus (user_id, session_key, team_id, minutes, started_at, pct)
      values (p_me, p_key, p_team, least(p_minutes, 240), st, p_pct) on conflict do nothing;
    end if;
  end if;
  select * into r from public.team_raids where team_id = p_team and started_at is not null and won_at is null and ends_at > now()
   order by started_at desc limit 1 for update;
  if r.id is null then return null; end if;
  perform public.raid_tick(r.id);
  joined := public.raid_joined_at(r.id, p_me);
  if joined is null then
    return jsonb_build_object('credited', 0, 'hp', r.hp, 'done', least(r.done, r.hp), 'won', false, 'rage', r.rage, 'rage_max', r.rage_max,
                              'pct', p_pct, 'joined', false);
  end if;
  if exists (select 1 from public.team_raid_hits where user_id = p_me and session_key = p_key and raid_id = r.id) then
    return jsonb_build_object('credited', 0, 'hp', r.hp, 'done', least(r.done, r.hp), 'won', false, 'rage', r.rage, 'rage_max', r.rage_max, 'pct', p_pct);
  end if;
  st := to_timestamp(coalesce(p_started_ms, 0) / 1000.0);
  en := st + make_interval(mins => least(greatest(coalesce(p_minutes, 0), 0), 240));
  if en > now() + interval '5 minutes' or en < now() - interval '1 day' or en < least(r.started_at, public.raid_day_start()) or en < joined then
    dmg := 0;
  else
    dmg := public.raid_damage(p_minutes, p_pct);
  end if;
  before := r.done;
  r := public.raid_apply_hit(r.id, p_me, p_key, dmg);
  return jsonb_build_object('credited', r.done - before, 'hp', r.hp, 'done', least(r.done, r.hp), 'won', r.won_at is not null,
                            'rage', r.rage, 'rage_max', r.rage_max, 'pct', p_pct);
end;
$$;

-- 副本資料多了 joined（我加入了沒）、declined（我按了不參加）、joined_n（加入的人數）。
create or replace function public.raid_json(r team_raids, p_me uuid)
returns jsonb language sql stable security definer set search_path = public as $$
  select jsonb_build_object(
    'id', r.id,
    'kind', r.kind,
    'state', case when r.started_at is null then 'ready' when r.won_at is not null then 'won'
                  when r.ends_at <= now() then 'lost' else 'running' end,
    'hp', r.hp,
    'done', least(r.done, r.hp),
    'created', (extract(epoch from r.created_at) * 1000)::bigint,
    'started', (extract(epoch from r.started_at) * 1000)::bigint,
    'ends', (extract(epoch from r.ends_at) * 1000)::bigint,
    'won', r.won_at is not null,
    'over', r.won_at is not null or r.ends_at <= now(),
    'need', public.raid_full_need(r.hp),
    'mine', coalesce((select sum(h.minutes)::int from public.team_raid_hits h where h.raid_id = r.id and h.user_id = p_me), 0),
    'by', coalesce(public.player_name(r.started_by), '島民'),
    'by_me', r.started_by is not distinct from p_me,
    'paid', r.paid,
    'member', r.member,
    'rage', r.rage,
    'rage_max', r.rage_max,
    'joined', exists (select 1 from public.team_raid_joins j where j.raid_id = r.id and j.user_id = p_me and j.status = 'in'),
    'declined', exists (select 1 from public.team_raid_joins j where j.raid_id = r.id and j.user_id = p_me and j.status = 'out'),
    'joined_n', public.raid_joined_count(r.id),
    'events', coalesce((
      select jsonb_agg(jsonb_build_object('id', e.id, 'kind', e.kind, 'at', (extract(epoch from e.at) * 1000)::bigint) order by e.at, e.id)
        from (select * from public.team_raid_events e
               where e.raid_id = r.id
                 and e.at >= coalesce((select m.joined_at from public.team_members m where m.user_id = p_me and m.team_id = r.team_id), '-infinity'::timestamptz)
               order by e.at desc, e.id desc limit 100) e
    ), '[]'::jsonb)
  );
$$;
