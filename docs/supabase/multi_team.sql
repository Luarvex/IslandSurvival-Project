-- =====================================================================================
-- 孤島求生 1.0.1：可以同時參加最多 3 個團隊。要先跑過 teams.sql 和 team_card_sub.sql。
-- 可以重複執行。
--
-- 規則：
--   - 一個人最多 3 個團隊（team_limit）。App 一次顯示一個「目前的團隊」（team_current），
--     可以切換（switch_team）；原本只看自己團隊的函式都改成看目前的團隊。
--   - 專注對每個團隊都算：每個團隊各自記專注紀錄，各自的副本都會被打。每日上限 600 分改成
--     每個副本各自算。
--   - 團隊讀書室：隊員從團隊頁直接進去，不用代碼；不是隊員的人拿到代碼也進不去。團隊讀書室
--     的人數上限跟團隊一樣（10，有群島月卡 20）。
--   - 群島月卡：買的時候算給「目前的團隊」。
-- =====================================================================================

-- Memberships: one row per team a player is in (was: one per player).
do $do$
begin
  if exists (
    select 1 from pg_constraint c
     where c.conrelid = 'public.team_members'::regclass and c.contype = 'p'
       and array_length(c.conkey, 1) = 1
  ) then
    alter table public.team_members drop constraint team_members_pkey;
    alter table public.team_members add primary key (team_id, user_id);
  end if;
  -- 專注紀錄 per team, and a session hits each team's raid once.
  if exists (
    select 1 from pg_constraint c
     where c.conrelid = 'public.team_focus'::regclass and c.contype = 'p'
       and array_length(c.conkey, 1) = 2
  ) then
    alter table public.team_focus drop constraint team_focus_pkey;
    alter table public.team_focus add primary key (user_id, session_key, team_id);
  end if;
  if exists (
    select 1 from pg_constraint c
     where c.conrelid = 'public.team_raid_hits'::regclass and c.contype = 'p'
       and array_length(c.conkey, 1) = 2
  ) then
    alter table public.team_raid_hits drop constraint team_raid_hits_pkey;
    alter table public.team_raid_hits add primary key (user_id, session_key, raid_id);
  end if;
end
$do$;
create index if not exists team_members_user on public.team_members (user_id, joined_at);

-- The team the app shows now.
create table if not exists public.team_current (
  user_id uuid primary key references auth.users (id) on delete cascade,
  team_id bigint not null references public.teams (id) on delete cascade
);
alter table public.team_current enable row level security;
revoke all on public.team_current from anon, authenticated;

create or replace function public.team_limit() returns int language sql immutable as $$ select 3 $$;

-- The team [p_user] has open now: the one picked last, else the first one joined.
create or replace function public.current_team(p_user uuid)
returns bigint language sql stable security definer set search_path = public as $$
  select coalesce(
    (select c.team_id from public.team_current c
       join public.team_members m on m.team_id = c.team_id and m.user_id = c.user_id
      where c.user_id = p_user),
    (select m.team_id from public.team_members m where m.user_id = p_user order by m.joined_at, m.team_id limit 1));
$$;
revoke all on function public.current_team(uuid) from public, anon, authenticated;

create or replace function public.set_current_team(p_user uuid, p_team bigint)
returns void language sql security definer set search_path = public as $$
  insert into public.team_current (user_id, team_id) values (p_user, p_team)
  on conflict (user_id) do update set team_id = excluded.team_id;
$$;
revoke all on function public.set_current_team(uuid, bigint) from public, anon, authenticated;

-- My teams, for the switcher (the current one first is up to the app).
create or replace function public.team_list(p_me uuid)
returns jsonb language sql stable security definer set search_path = public as $$
  select coalesce(jsonb_agg(jsonb_build_object(
           'code', t.code,
           'name', t.name,
           'current', t.id = public.current_team(p_me),
           'members', (select count(*) from public.team_members x where x.team_id = t.id),
           'card', public.team_has_card(t.id),
           'emblem', case when public.team_has_card(t.id) then t.emblem else 0 end,
           -- Its latest raid (the app takes a provided raid out of the bag and settles the boss's
           -- strikes for every team, not only the one on screen).
           'raid', (select public.raid_json(r, p_me) from public.team_raids r
                     where r.team_id = t.id and r.created_at > now() - interval '14 days'
                     order by r.created_at desc limit 1),
           'unclaimed', exists (
             select 1 from public.team_raids tr
               join public.team_raid_hits h on h.raid_id = tr.id and h.user_id = p_me and h.minutes > 0
              where tr.team_id = t.id and (tr.won_at is not null or tr.ends_at <= now())
                and tr.started_at > now() - interval '60 days'
                and not exists (select 1 from public.team_raid_claims c where c.raid_id = tr.id and c.user_id = p_me)))
         order by m.joined_at), '[]'::jsonb)
    from public.team_members m join public.teams t on t.id = m.team_id
   where m.user_id = p_me;
$$;
revoke all on function public.team_list(uuid) from public, anon, authenticated;

create or replace function public.my_team()
returns jsonb language plpgsql volatile security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  tid bigint;
begin
  if me is null then raise exception 'not_signed_in'; end if;
  tid := public.current_team(me);
  if tid is null then return null; end if;
  perform public.raid_tick(x.id) from public.team_raids x
    join public.team_members m on m.team_id = x.team_id and m.user_id = me
    where x.started_at is not null and x.created_at > now() - interval '14 days';
  return public.team_view(tid, me) || jsonb_build_object('teams', public.team_list(me), 'limit', public.team_limit());
end;
$$;

-- Opens another of my teams (by its code).
create or replace function public.switch_team(p_code text)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  tid bigint;
begin
  if me is null then raise exception 'not_signed_in'; end if;
  select t.id into tid from public.teams t join public.team_members m on m.team_id = t.id and m.user_id = me
   where t.code = upper(trim(coalesce(p_code, '')));
  if tid is null then raise exception 'not_in_team'; end if;
  perform public.set_current_team(me, tid);
  return public.my_team();
end;
$$;

create or replace function public.create_team(p_name text)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  nm text := left(trim(coalesce(p_name, '')), 12);
  c text;
  tid bigint;
  alphabet constant text := 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
begin
  perform public.study_room_guard(me);
  if (select count(*) from public.team_members where user_id = me) >= public.team_limit() then raise exception 'team_limit'; end if;
  if nm = '' then raise exception 'bad_team_name'; end if;
  if not public.name_ok(nm) then raise exception 'bad_team_name'; end if;
  if (select count(*) from public.teams where created_by = me and created_at > now() - interval '1 day') >= 3 then
    raise exception 'too_many_teams';
  end if;
  loop
    c := '';
    for i in 1..6 loop
      c := c || substr(alphabet, 1 + floor(random() * length(alphabet))::int, 1);
    end loop;
    begin
      insert into public.teams (code, name, leader, created_by) values (c, nm, me, me) returning id into tid;
      exit;
    exception when unique_violation then
      -- try another code
    end;
  end loop;
  insert into public.team_members (user_id, team_id) values (me, tid);
  perform public.set_current_team(me, tid);
  return public.my_team();
end;
$$;

create or replace function public.join_team(p_code text)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  t public.teams;
begin
  perform public.study_room_guard(me);
  select * into t from public.teams where code = upper(trim(coalesce(p_code, ''))) and closed_at is null;
  if t.id is null then raise exception 'team_not_found'; end if;
  if exists (select 1 from public.team_members where user_id = me and team_id = t.id) then
    perform public.set_current_team(me, t.id);
    return public.my_team();
  end if;
  if (select count(*) from public.team_members where user_id = me) >= public.team_limit() then raise exception 'team_limit'; end if;
  perform public.team_guard(t.id);
  if not t.open_join then raise exception 'team_not_open'; end if;
  perform 1 from public.teams where id = t.id for update;
  if (select count(*) from public.team_members where team_id = t.id) >= public.team_max(t.id) then raise exception 'team_full'; end if;
  insert into public.team_members (user_id, team_id) values (me, t.id);
  perform public.set_current_team(me, t.id);
  return public.my_team();
end;
$$;

-- Takes [p_user] out of [p_team]: a new leader if needed, closed when empty.
create or replace function public.team_remove(p_user uuid, p_team bigint)
returns void language plpgsql security definer set search_path = public as $$
declare
  tid bigint;
  heir uuid;
begin
  delete from public.team_members where user_id = p_user and team_id = p_team returning team_id into tid;
  if tid is null then return; end if;
  delete from public.team_current where user_id = p_user and team_id = tid;
  -- Out of the team's study room too.
  delete from public.study_room_members sm using public.study_rooms s
   where sm.room_id = s.id and s.team_id = tid and sm.user_id = p_user;
  select user_id into heir from public.team_members where team_id = tid order by vice desc, joined_at, user_id limit 1;
  if heir is null then
    update public.teams set closed_at = now(), leader = null where id = tid and closed_at is null;
  else
    update public.teams set leader = heir where id = tid and (leader is null or leader = p_user);
    update public.team_members set vice = false
     where user_id = heir and team_id = tid and exists (select 1 from public.teams where id = tid and leader = heir);
  end if;
end;
$$;
revoke all on function public.team_remove(uuid, bigint) from public, anon, authenticated;

-- The 1-argument version: out of the current team (kept for older callers).
create or replace function public.team_remove(p_user uuid)
returns void language sql security definer set search_path = public as $$
  select public.team_remove(p_user, public.current_team(p_user));
$$;
revoke all on function public.team_remove(uuid) from public, anon, authenticated;

-- Leaves the current team (the app shows another one if there is one).
create or replace function public.leave_team()
returns void language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
begin
  if me is null then raise exception 'not_signed_in'; end if;
  perform public.team_remove(me, public.current_team(me));
end;
$$;

create or replace function public.kick_team_member(p_user uuid)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  tid bigint := public.current_team(auth.uid());
begin
  perform public.study_room_guard(me);
  if tid is null or not exists (
    select 1 from public.team_members m join public.teams t on t.id = m.team_id
     where m.user_id = me and m.team_id = tid and (t.leader = me or (m.vice and public.team_has_card(t.id)))) then
    raise exception 'not_leader';
  end if;
  if p_user = me then raise exception 'cannot_kick_self'; end if;
  if not exists (select 1 from public.team_members where user_id = p_user and team_id = tid) then
    return public.my_team();
  end if;
  -- A 副隊長 removes members only (not the leader, not the other 副隊長).
  if not exists (select 1 from public.teams where id = tid and leader = me)
     and (exists (select 1 from public.teams where id = tid and leader = p_user)
          or exists (select 1 from public.team_members where user_id = p_user and team_id = tid and vice)) then
    raise exception 'not_leader';
  end if;
  perform public.team_remove(p_user, tid);
  return public.my_team();
end;
$$;

-- The team's 讀書室: join the open one, or open one named after the team. No code needed.
create or replace function public.open_team_study_room()
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  t public.teams;
  rid bigint;
  room jsonb;
begin
  perform public.study_room_guard(me);
  select * into t from public.teams where id = public.current_team(me);
  if t.id is null then raise exception 'not_in_team'; end if;
  perform public.team_guard(t.id);
  perform public.study_rooms_tidy();
  select s.id into rid from public.study_rooms s
   where s.team_id = t.id and s.closed_at is null
     and exists (select 1 from public.study_room_members m where m.room_id = s.id)
   order by s.created_at desc limit 1;
  if rid is not null then
    if not exists (select 1 from public.study_room_members where user_id = me and room_id = rid) then
      if (select count(*) from public.study_room_members where room_id = rid) >= public.team_max(t.id) then raise exception 'room_full'; end if;
      perform public.leave_study_room();
      insert into public.study_room_members (user_id, room_id) values (me, rid);
    end if;
    return public.study_room_view(rid, me);
  end if;
  room := public.create_study_room(t.name);
  update public.study_rooms set team_id = t.id where code = room->>'code' returning id into rid;
  return public.study_room_view(rid, me);
end;
$$;

-- 1.0.5：再開一間團隊讀書室（自己取名，空白就用團隊名稱）。同時開著的有上限（team_room_limit）。
-- 開好就進去；要進隊友開的那間，用 join_study_room(代碼)。
create or replace function public.new_team_study_room(p_name text)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  t public.teams;
  rid bigint;
  room jsonb;
begin
  perform public.study_room_guard(me);
  select * into t from public.teams where id = public.current_team(me);
  if t.id is null then raise exception 'not_in_team'; end if;
  perform public.team_guard(t.id);
  perform 1 from public.teams where id = t.id for update;
  perform public.study_rooms_tidy();
  if (select count(*) from public.study_rooms s
       where s.team_id = t.id and s.closed_at is null
         and exists (select 1 from public.study_room_members m where m.room_id = s.id)) >= public.team_room_limit(t.id) then
    raise exception 'team_rooms_full';
  end if;
  room := public.create_study_room(coalesce(nullif(trim(coalesce(p_name, '')), ''), t.name));
  update public.study_rooms set team_id = t.id where code = room->>'code' returning id into rid;
  return public.study_room_view(rid, me);
end;
$$;
revoke all on function public.new_team_study_room(text) from public, anon;
grant execute on function public.new_team_study_room(text) to authenticated;

-- A room by its code. A team's room is for its members only (they come in from the team page).
create or replace function public.join_study_room(p_code text)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  r public.study_rooms;
  cur bigint;
  cap int;
begin
  perform public.study_room_guard(me);
  perform public.study_rooms_tidy();
  select * into r from public.study_rooms
   where code = upper(trim(coalesce(p_code, ''))) and closed_at is null;
  if r.id is null then raise exception 'room_not_found'; end if;
  select room_id into cur from public.study_room_members where user_id = me;
  if cur = r.id then return public.study_room_view(r.id, me); end if;
  if r.team_id is not null and not exists (select 1 from public.team_members where user_id = me and team_id = r.team_id) then
    raise exception 'team_room_only';
  end if;
  if r.team_id is null then cap := 8; else cap := public.team_max(r.team_id); end if;
  if (select count(*) from public.study_room_members where room_id = r.id) >= cap then raise exception 'room_full'; end if;
  perform public.leave_study_room();
  insert into public.study_room_members (user_id, room_id) values (me, r.id);
  return public.study_room_view(r.id, me);
end;
$$;

-- The room as the app sees it; a team's room says which team (the app hides its code).
create or replace function public.study_room_view(p_room bigint, p_me uuid)
returns jsonb language sql stable security definer set search_path = public as $$
  select jsonb_build_object(
    'code', r.code,
    'name', r.name,
    'mine', r.owner = p_me,
    'team', (select t.name from public.teams t where t.id = r.team_id),
    'max', case when r.team_id is null then 8 else public.team_max(r.team_id) end,
    'members', coalesce((
      select jsonb_agg(jsonb_build_object(
               'id', m.user_id,
               'name', coalesce(nullif(p.display_name, ''), p.username::text, '島民'),
               'username', p.username,
               'me', m.user_id = p_me,
               'owner', m.user_id = r.owner,
               'state', m.state,
               'started', (extract(epoch from m.focus_started) * 1000)::bigint,
               'until', (extract(epoch from m.focus_until) * 1000)::bigint,
               'today', m.today_minutes,
               'seen', greatest(0, extract(epoch from now() - m.seen_at)::int)
             ) order by m.joined_at)
        from public.study_room_members m
        left join public.profiles p on p.id = m.user_id
       where m.room_id = r.id
         and (m.user_id = p_me or not public.is_blocked(p_me, m.user_id))
    ), '[]'::jsonb)
  )
  from public.study_rooms r where r.id = p_room;
$$;
revoke all on function public.study_room_view(bigint, uuid) from public, anon, authenticated;

create or replace function public.prepare_team_raid(p_kind text, p_member boolean default false)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  tid bigint := public.current_team(auth.uid());
  s record;
  n int;
begin
  perform public.study_room_guard(me);
  if tid is null then raise exception 'not_in_team'; end if;
  select * into s from public.raid_spec(p_kind);
  if s.per_member is null then raise exception 'bad_raid'; end if;
  if s.member and not coalesce(p_member, false) then raise exception 'members_only'; end if;
  perform public.team_guard(tid);
  if exists (select 1 from public.teams where id = tid and raid_rule = 'leader' and leader is distinct from me)
     and not exists (select 1 from public.team_members where user_id = me and team_id = tid and vice and public.team_has_card(tid)) then
    raise exception 'leader_only_raid';
  end if;
  perform 1 from public.teams where id = tid for update;
  if exists (select 1 from public.team_raids where team_id = tid and won_at is null and (started_at is null or ends_at > now())) then
    raise exception 'raid_running';
  end if;
  -- The raid comes out of the player's bag (the app takes it and gives it back on cancel).
  select count(*) into n from public.team_members where team_id = tid;
  insert into public.team_raids (team_id, kind, hp, started_by, paid, member)
  values (tid, p_kind, s.per_member * greatest(n, 2), me, s.paid, s.member);
  return public.my_team();
end;
$$;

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
  select count(*) into n from public.team_members where team_id = tid;
  -- HP and rage follow the team as it is when the fight starts.
  update public.team_raids
     set hp = s.per_member * greatest(n, 2), rage_max = s.rage_per_member * greatest(n, 2),
         started_at = now(),
         -- 群島月卡: a day longer.
         ends_at = now() + make_interval(hours => s.hours + case when public.team_has_card(tid) then 24 else 0 end)
   where id = r.id;
  -- Focus the team already finished today (before the start) hits it at once.
  for f in select x.user_id, x.session_key, x.minutes, x.pct from public.team_focus x
            where x.team_id = tid and x.started_at + make_interval(mins => x.minutes) >= public.raid_day_start()
              and not exists (select 1 from public.team_raid_hits h
                               where h.user_id = x.user_id and h.session_key = x.session_key and h.raid_id = r.id)
            order by x.started_at loop
    perform public.raid_apply_hit(r.id, f.user_id, f.session_key, public.raid_damage(f.minutes, f.pct));
  end loop;
  return public.my_team();
end;
$$;

create or replace function public.cancel_team_raid()
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  tid bigint := public.current_team(auth.uid());
  r public.team_raids;
begin
  perform public.study_room_guard(me);
  if tid is null then raise exception 'not_in_team'; end if;
  select * into r from public.team_raids where team_id = tid and started_at is null order by created_at desc limit 1 for update;
  if r.id is null then raise exception 'no_raid'; end if;
  if r.started_by is distinct from me then raise exception 'not_raid_owner'; end if;
  delete from public.team_raids where id = r.id;
  return public.my_team() || jsonb_build_object('cancelled', jsonb_build_object('id', r.id, 'kind', r.kind, 'paid', r.paid));
end;
$$;

-- A hit on one raid, at most 600 minutes a day per player and raid.
create or replace function public.raid_apply_hit(p_raid bigint, p_user uuid, p_key text, p_damage int)
returns public.team_raids language plpgsql security definer set search_path = public as $$
declare
  r public.team_raids;
  today int;
  credit int;
begin
  select coalesce(sum(minutes), 0) into today from public.team_raid_hits
   where user_id = p_user and raid_id = p_raid and at > now() - interval '1 day';
  credit := greatest(0, least(coalesce(p_damage, 0), 240, public.raid_day_cap() - today));
  insert into public.team_raid_hits (user_id, session_key, raid_id, minutes) values (p_user, p_key, p_raid, credit)
    on conflict do nothing;
  if not found then
    select * into r from public.team_raids where id = p_raid;
    return r;
  end if;
  update public.team_raids set done = done + credit,
         won_at = case when won_at is not null then won_at when done + credit >= hp then now() else null end,
         rage = case when rage_max > 0 then rage + credit else 0 end
   where id = p_raid returning * into r;
  -- Its rage is full: a 大招 at the whole team (not once it is beaten).
  while r.rage_max > 0 and r.rage >= r.rage_max loop
    update public.team_raids set rage = rage - rage_max, ults = ults + 1 where id = r.id returning * into r;
    if r.won_at is null then
      insert into public.team_raid_events (raid_id, kind, n, at) values (r.id, 'ult', r.ults, now()) on conflict do nothing;
    end if;
  end loop;
  return r;
end;
$$;
revoke all on function public.raid_apply_hit(bigint, uuid, text, int) from public, anon, authenticated;

-- One finished session for one team: its 專注紀錄 and a hit on its running raid (null: no raid).
create or replace function public.report_raid_focus_team(p_me uuid, p_team bigint, p_key text, p_started_ms bigint, p_minutes int, p_pct int)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  r public.team_raids;
  st timestamptz;
  en timestamptz;
  dmg int;
  before int;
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
  if exists (select 1 from public.team_raid_hits where user_id = p_me and session_key = p_key and raid_id = r.id) then
    return jsonb_build_object('credited', 0, 'hp', r.hp, 'done', least(r.done, r.hp), 'won', false, 'rage', r.rage, 'rage_max', r.rage_max, 'pct', p_pct);
  end if;
  st := to_timestamp(coalesce(p_started_ms, 0) / 1000.0);
  en := st + make_interval(mins => least(greatest(coalesce(p_minutes, 0), 0), 240));
  if en > now() + interval '5 minutes' or en < now() - interval '1 day' or en < least(r.started_at, public.raid_day_start()) then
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
revoke all on function public.report_raid_focus_team(uuid, bigint, text, bigint, int, int) from public, anon, authenticated;

-- A finished session counts for every team I'm in. The answer is the current team's raid (or,
-- without one there, the first team's that has one), plus how many teams it hit.
create or replace function public.report_raid_focus(p_key text, p_started_ms bigint, p_minutes int, p_streak int default 0)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  cur bigint := public.current_team(auth.uid());
  pct int := public.raid_streak_pct(p_streak);
  x record;
  one jsonb;
  best jsonb;
  hits int := 0;
begin
  perform public.study_room_guard(me);
  if p_key is null or char_length(p_key) not between 1 and 64 then raise exception 'bad_session'; end if;
  for x in select m.team_id from public.team_members m where m.user_id = me
            order by (m.team_id = cur) desc, m.joined_at loop
    one := public.report_raid_focus_team(me, x.team_id, p_key, p_started_ms, p_minutes, pct);
    if one is not null then
      if (one->>'credited')::int > 0 then hits := hits + 1; end if;
      if best is null then best := one; end if;
    end if;
  end loop;
  if best is null then return null; end if;
  return best || jsonb_build_object('teams_hit', hits);
end;
$$;

create or replace function public.update_team(p_name text default null, p_notice text default null,
                                              p_show_focus boolean default null, p_open boolean default null,
                                              p_raid_rule text default null, p_emblem int default null)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  t public.teams;
  nm text := left(trim(coalesce(p_name, '')), 12);
  nt text := left(trim(coalesce(p_notice, '')), 60);
begin
  perform public.study_room_guard(me);
  select * into t from public.teams where id = public.current_team(me);
  if t.id is null then raise exception 'not_in_team'; end if;
  perform public.team_guard(t.id);
  if t.leader is distinct from me then
    -- A 副隊長 may change the notice, nothing else.
    if not (public.team_has_card(t.id) and exists (select 1 from public.team_members where user_id = me and team_id = t.id and vice))
       or p_name is not null or p_show_focus is not null or p_open is not null or p_raid_rule is not null or p_emblem is not null then
      raise exception 'not_leader';
    end if;
  end if;
  if (p_notice is not null or p_emblem is not null) and not public.team_has_card(t.id) then raise exception 'needs_team_card'; end if;
  if p_emblem is not null and p_emblem not between 0 and 11 then raise exception 'bad_emblem'; end if;
  if p_name is not null and (nm = '' or not public.name_ok(nm)) then raise exception 'bad_team_name'; end if;
  if p_notice is not null and not public.name_ok(nt) then raise exception 'bad_team_notice'; end if;
  if p_raid_rule is not null and p_raid_rule not in ('all', 'leader') then raise exception 'bad_raid_rule'; end if;
  update public.teams set
    name = case when p_name is null then name else nm end,
    notice = case when p_notice is null then notice else nt end,
    show_focus = coalesce(p_show_focus, show_focus),
    open_join = coalesce(p_open, open_join),
    raid_rule = coalesce(p_raid_rule, raid_rule),
    emblem = coalesce(p_emblem, emblem)
  where id = t.id;
  return public.my_team();
end;
$$;

create or replace function public.transfer_team_leader(p_user uuid)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  tid bigint;
begin
  perform public.study_room_guard(me);
  select t.id into tid from public.teams t where t.id = public.current_team(me) and t.leader = me;
  if tid is null then raise exception 'not_leader'; end if;
  if p_user is null or p_user = me or not exists (select 1 from public.team_members where user_id = p_user and team_id = tid) then
    raise exception 'not_in_team';
  end if;
  update public.teams set leader = p_user where id = tid;
  update public.team_members set vice = false where user_id = p_user and team_id = tid;
  return public.my_team();
end;
$$;

create or replace function public.new_team_code()
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  tid bigint;
  c text;
  alphabet constant text := 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
begin
  perform public.study_room_guard(me);
  select t.id into tid from public.teams t where t.id = public.current_team(me) and t.leader = me;
  if tid is null then raise exception 'not_leader'; end if;
  perform public.team_guard(tid);
  loop
    c := '';
    for i in 1..6 loop
      c := c || substr(alphabet, 1 + floor(random() * length(alphabet))::int, 1);
    end loop;
    begin
      update public.teams set code = c where id = tid;
      exit;
    exception when unique_violation then
      -- try another code
    end;
  end loop;
  return public.my_team();
end;
$$;

create or replace function public.set_team_vice(p_user uuid, p_on boolean)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  tid bigint;
begin
  perform public.study_room_guard(me);
  select t.id into tid from public.teams t where t.id = public.current_team(me) and t.leader = me;
  if tid is null then raise exception 'not_leader'; end if;
  perform public.team_guard(tid);
  if p_user is null or p_user = me or not exists (select 1 from public.team_members where user_id = p_user and team_id = tid) then
    raise exception 'not_in_team';
  end if;
  if coalesce(p_on, false) then
    if not public.team_has_card(tid) then raise exception 'needs_team_card'; end if;
    perform 1 from public.teams where id = tid for update;
    if (select count(*) from public.team_members where team_id = tid and vice and user_id <> p_user) >= 2 then
      raise exception 'too_many_vice';
    end if;
  end if;
  update public.team_members set vice = coalesce(p_on, false) where user_id = p_user and team_id = tid;
  return public.my_team();
end;
$$;

-- 群島月卡 (see team_card_sub.sql): a new card goes to the current team.
create or replace function public.activate_team_card(p_token text)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  tid bigint;
  pu public.purchases;
  c public.team_cards;
  st timestamptz;
  base text;
  paid timestamptz;
begin
  perform public.study_room_guard(me);
  select * into pu from public.purchases where purchase_token = p_token;
  if pu.id is null or pu.user_id <> me or pu.status <> 'granted'
     or pu.product_id !~ '^(team_card(_off[0-9]{2})?|archipelago_card)$' then
    raise exception 'no_team_card';
  end if;

  if pu.product_id = 'archipelago_card' then
    base := split_part(p_token, '#', 1);
    paid := coalesce(pu.expires_at, pu.created_at + interval '30 days');
    select * into c from public.team_cards where sub_token = base for update;
    if c.id is not null then
      -- A renewal: only for the team it was bought for, while the buyer is still in it.
      if exists (select 1 from public.team_card_cancels x where x.sub_token = base)
         or not exists (select 1 from public.team_members m where m.team_id = c.team_id and m.user_id = me) then
        raise exception 'team_card_left';
      end if;
      update public.team_cards
         set paid_until = greatest(coalesce(paid_until, paid), paid),
             auto_renew = true,
             ends_at = greatest(ends_at, greatest(coalesce(paid_until, paid), paid) + public.team_card_grace())
       where id = c.id;
      return public.my_team();
    end if;
    if exists (select 1 from public.team_card_cancels x where x.sub_token = base) then raise exception 'team_card_left'; end if;
    tid := public.current_team(me);
    if tid is null then raise exception 'not_in_team'; end if;
    perform public.team_guard(tid);
    perform 1 from public.teams where id = tid for update;
    insert into public.team_cards (team_id, bought_by, purchase_token, sub_token, days, starts_at, paid_until, ends_at, auto_renew, checked_at)
    values (tid, me, p_token, base, 30, now(), paid, paid + public.team_card_grace(), true, now());
    return public.my_team();
  end if;

  select team_id into tid from public.team_cards where purchase_token = p_token;
  if tid is not null then return public.my_team(); end if;
  tid := public.current_team(me);
  if tid is null then raise exception 'not_in_team'; end if;
  perform public.team_guard(tid);
  perform 1 from public.teams where id = tid for update;
  st := greatest(now(), coalesce(public.team_card_until(tid), now()));
  insert into public.team_cards (team_id, bought_by, purchase_token, days, starts_at, ends_at)
  values (tid, me, p_token, 30, st, st + interval '30 days');
  return public.my_team();
end;
$$;

-- This month's 豪華通行證 from a 群島月卡: the current team's, or any other team of mine with one.
create or replace function public.claim_team_pass()
returns text language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  cur bigint := public.current_team(auth.uid());
  mon text := public.team_pass_month();
  cid bigint;
  tid bigint;
begin
  perform public.study_room_guard(me);
  if exists (select 1 from public.team_pass_claims where user_id = me and month = mon) then return mon; end if;
  if cur is null then raise exception 'not_in_team'; end if;
  -- The card on now (the one that started first, if they were stacked), in a team not suspended.
  select c.id, c.team_id into cid, tid from public.team_cards c
    join public.team_members m on m.team_id = c.team_id and m.user_id = me
    join public.teams t on t.id = c.team_id and t.suspended_at is null
   where c.starts_at <= now() and c.ends_at > now()
     and (c.purchase_token is null or exists (
       select 1 from public.purchases p where p.purchase_token = c.purchase_token and p.status = 'granted'))
     and (select count(*) from public.team_pass_claims x where x.card_id = c.id) < 20
   order by (c.team_id = cur) desc, c.starts_at limit 1;
  if cid is null then raise exception 'no_team_card'; end if;
  perform 1 from public.team_cards where id = cid for update;
  if (select count(*) from public.team_pass_claims where card_id = cid) >= 20 then raise exception 'team_card_full'; end if;
  insert into public.team_pass_claims (user_id, month, team_id, card_id) values (me, mon, tid, cid) on conflict do nothing;
  return mon;
end;
$$;

revoke all on function public.my_team() from public, anon;
revoke all on function public.switch_team(text) from public, anon;
revoke all on function public.create_team(text) from public, anon;
revoke all on function public.join_team(text) from public, anon;
revoke all on function public.leave_team() from public, anon;
revoke all on function public.kick_team_member(uuid) from public, anon;
revoke all on function public.open_team_study_room() from public, anon;
revoke all on function public.join_study_room(text) from public, anon;
revoke all on function public.prepare_team_raid(text, boolean) from public, anon;
revoke all on function public.begin_team_raid() from public, anon;
revoke all on function public.cancel_team_raid() from public, anon;
revoke all on function public.report_raid_focus(text, bigint, int, int) from public, anon;
revoke all on function public.update_team(text, text, boolean, boolean, text, int) from public, anon;
revoke all on function public.transfer_team_leader(uuid) from public, anon;
revoke all on function public.new_team_code() from public, anon;
revoke all on function public.set_team_vice(uuid, boolean) from public, anon;
revoke all on function public.activate_team_card(text) from public, anon;
revoke all on function public.claim_team_pass() from public, anon;
grant execute on function public.my_team() to authenticated;
grant execute on function public.switch_team(text) to authenticated;
grant execute on function public.create_team(text) to authenticated;
grant execute on function public.join_team(text) to authenticated;
grant execute on function public.leave_team() to authenticated;
grant execute on function public.kick_team_member(uuid) to authenticated;
grant execute on function public.open_team_study_room() to authenticated;
grant execute on function public.join_study_room(text) to authenticated;
grant execute on function public.prepare_team_raid(text, boolean) to authenticated;
grant execute on function public.begin_team_raid() to authenticated;
grant execute on function public.cancel_team_raid() to authenticated;
grant execute on function public.report_raid_focus(text, bigint, int, int) to authenticated;
grant execute on function public.update_team(text, text, boolean, boolean, text, int) to authenticated;
grant execute on function public.transfer_team_leader(uuid) to authenticated;
grant execute on function public.new_team_code() to authenticated;
grant execute on function public.set_team_vice(uuid, boolean) to authenticated;
grant execute on function public.activate_team_card(text) to authenticated;
grant execute on function public.claim_team_pass() to authenticated;
