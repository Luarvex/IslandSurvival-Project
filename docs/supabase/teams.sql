-- =====================================================================================
-- 孤島求生 · 團隊與副本（1.0.0）
-- Run after schema.sql, moderation.sql, ops.sql and study_rooms.sql (Supabase → SQL Editor).
-- Safe to run again.
-- =====================================================================================
-- 團隊: a lasting group of up to 10 players (study rooms come and go; a team stays). Each player
-- is in at most one team. Anyone signed in makes one and gets a 6-letter code (and an invite
-- link). The leader can remove members; when the leader leaves, the longest-standing member
-- leads; the team closes when its last member leaves.
--
-- A team can open its own 讀書室 (a study room tied to the team): everyone in the team sees it
-- is open and joins it with one tap.
--
-- 副本: a boss the whole team beats by focusing. Its HP is minutes of focus (per member, at
-- least 2 members' worth); every finished session of a member counts. Beat it before the time
-- runs out: everyone who helped gets the rewards and a building only found there. One raid at a
-- time per team. The regular raids are paid with coins or diamonds in the app; the limited raid
-- with a 副本券 bought on Google Play (product raid_dragon, verified by verify-purchase into
-- public.purchases): each one starts one raid.
--
--   create_team(name)              makes a team and joins it; returns the team
--   join_team(code)                joins; returns the team
--   leave_team()                   leaves
--   kick_team_member(user)         the leader removes someone
--   my_team()                      the team (null: not in one)
--   open_team_study_room()         joins the team's open 讀書室, or opens one; returns the room
--                                  (the study_room_view jsonb of study_rooms.sql)
--   start_team_raid(kind)          starts a raid; returns the team
--   report_raid_focus(key, started_ms, minutes)
--                                  a finished session (key: the app's session id) hits the
--                                  team's raid; returns { credited, hp, done, won }
--   claim_raid_reward(raid)        once per player and raid: { kind, won, minutes }
--
-- The team (jsonb): { code, name, mine (I lead it), members: [ { id, name, username, me,
--   leader, raid (minutes in the current raid) } ], room: { code, name, members, focusing } or
--   null, raid: { id, kind, hp, done, started, ends (epoch ms), won, over, mine (my minutes),
--   by (who started it), by_me, paid } or null, unclaimed: [ { id, kind, won, minutes } ], tickets (副本券) }.

create table if not exists public.teams (
  id         bigserial primary key,
  code       text not null unique check (code ~ '^[A-HJ-NP-Z2-9]{6}$'),
  name       text not null check (char_length(name) between 1 and 12),
  leader     uuid references auth.users (id) on delete set null,
  created_by uuid references auth.users (id) on delete set null,
  created_at timestamptz not null default now(),
  closed_at  timestamptz
);
create index if not exists teams_created_by on public.teams (created_by, created_at);
alter table public.teams enable row level security;
revoke all on public.teams from anon, authenticated;

create table if not exists public.team_members (
  user_id   uuid primary key references auth.users (id) on delete cascade,
  team_id   bigint not null references public.teams (id) on delete cascade,
  joined_at timestamptz not null default now()
);
create index if not exists team_members_team on public.team_members (team_id, joined_at);
alter table public.team_members enable row level security;
revoke all on public.team_members from anon, authenticated;

-- A team's own 讀書室.
alter table public.study_rooms add column if not exists team_id bigint references public.teams (id) on delete set null;
create index if not exists study_rooms_team on public.study_rooms (team_id) where closed_at is null;

create table if not exists public.team_raids (
  id         bigserial primary key,
  team_id    bigint not null references public.teams (id) on delete cascade,
  kind       text not null check (kind in ('pirate', 'kraken', 'golem', 'dragon')),
  hp         int not null check (hp > 0),
  done       int not null default 0,
  started_by uuid references auth.users (id) on delete set null,
  paid       text not null check (paid in ('coins', 'diamonds', 'ticket')),
  started_at timestamptz not null default now(),
  ends_at    timestamptz not null,
  won_at     timestamptz
);
create index if not exists team_raids_team on public.team_raids (team_id, started_at desc);
create index if not exists team_raids_ticket on public.team_raids (started_by) where paid = 'ticket';
alter table public.team_raids enable row level security;
revoke all on public.team_raids from anon, authenticated;

create table if not exists public.team_raid_hits (
  user_id     uuid not null references auth.users (id) on delete cascade,
  session_key text not null check (char_length(session_key) between 1 and 64),
  raid_id     bigint not null references public.team_raids (id) on delete cascade,
  minutes     int not null check (minutes between 0 and 240),
  at          timestamptz not null default now(),
  primary key (user_id, session_key)
);
create index if not exists team_raid_hits_raid on public.team_raid_hits (raid_id, user_id);
create index if not exists team_raid_hits_day on public.team_raid_hits (user_id, at);
alter table public.team_raid_hits enable row level security;
revoke all on public.team_raid_hits from anon, authenticated;

create table if not exists public.team_raid_claims (
  raid_id    bigint not null references public.team_raids (id) on delete cascade,
  user_id    uuid not null references auth.users (id) on delete cascade,
  claimed_at timestamptz not null default now(),
  primary key (raid_id, user_id)
);
alter table public.team_raid_claims enable row level security;
revoke all on public.team_raid_claims from anon, authenticated;
-- No policies: only the functions below read or write them.

-- The raids (keep in step with the app's domain/Teams.kt): HP minutes per member, hours to beat it.
create or replace function public.raid_spec(p_kind text, out per_member int, out hours int, out paid text)
language sql immutable as $$
  select s.per_member, s.hours, s.paid
    from (values ('pirate', 40, 48, 'coins'), ('kraken', 80, 96, 'diamonds'),
                 ('golem', 150, 144, 'coins'), ('dragon', 200, 168, 'ticket')) as s (kind, per_member, hours, paid)
   where s.kind = p_kind;
$$;

-- Most raid minutes a player can put in a day.
create or replace function public.raid_day_cap() returns int language sql immutable as $$ select 600 $$;

-- 副本券 left: verified raid_dragon purchases minus raids started with one.
create or replace function public.raid_tickets(p_user uuid)
returns int language sql stable security definer set search_path = public as $$
  select greatest(0,
    (select count(*)::int from public.purchases
      where user_id = p_user and status = 'granted' and product_id ~ '^raid_dragon(_off[0-9]{2})?$')
    - (select count(*)::int from public.team_raids where started_by = p_user and paid = 'ticket'));
$$;
revoke all on function public.raid_tickets(uuid) from public, anon, authenticated;

create or replace function public.raid_json(r public.team_raids, p_me uuid)
returns jsonb language sql stable security definer set search_path = public as $$
  select jsonb_build_object(
    'id', r.id,
    'kind', r.kind,
    'hp', r.hp,
    'done', least(r.done, r.hp),
    'started', (extract(epoch from r.started_at) * 1000)::bigint,
    'ends', (extract(epoch from r.ends_at) * 1000)::bigint,
    'won', r.won_at is not null,
    'over', r.won_at is not null or r.ends_at <= now(),
    'mine', coalesce((select sum(h.minutes)::int from public.team_raid_hits h where h.raid_id = r.id and h.user_id = p_me), 0),
    'by', coalesce(public.player_name(r.started_by), '島民'),
    'by_me', r.started_by is not distinct from p_me,
    'paid', r.paid
  );
$$;
revoke all on function public.raid_json(public.team_raids, uuid) from public, anon, authenticated;

-- The team as [p_me] sees it.
create or replace function public.team_view(p_team bigint, p_me uuid)
returns jsonb language plpgsql stable security definer set search_path = public as $$
declare
  t public.teams;
  r public.team_raids;
  rm public.study_rooms;
begin
  select * into t from public.teams where id = p_team;
  if t.id is null then return null; end if;
  select * into r from public.team_raids where team_id = t.id and started_at > now() - interval '14 days'
   order by started_at desc limit 1;
  select * into rm from public.study_rooms s
   where s.team_id = t.id and s.closed_at is null
     and exists (select 1 from public.study_room_members m where m.room_id = s.id)
   order by s.created_at desc limit 1;
  return jsonb_build_object(
    'code', t.code,
    'name', t.name,
    'mine', t.leader = p_me,
    'members', coalesce((
      select jsonb_agg(jsonb_build_object(
               'id', m.user_id,
               'name', coalesce(nullif(p.display_name, ''), p.username::text, '島民'),
               'username', p.username,
               'me', m.user_id = p_me,
               'leader', m.user_id = t.leader,
               'raid', case when r.id is null then 0 else coalesce(
                  (select sum(h.minutes)::int from public.team_raid_hits h where h.raid_id = r.id and h.user_id = m.user_id), 0) end
             ) order by m.joined_at)
        from public.team_members m
        left join public.profiles p on p.id = m.user_id
       where m.team_id = t.id
         and (m.user_id = p_me or not public.is_blocked(p_me, m.user_id))
    ), '[]'::jsonb),
    'room', case when rm.id is null then null else jsonb_build_object(
      'code', rm.code,
      'name', rm.name,
      'members', (select count(*) from public.study_room_members m where m.room_id = rm.id),
      'focusing', (select count(*) from public.study_room_members m where m.room_id = rm.id and m.state = 'focus' and m.focus_until > now())
    ) end,
    'raid', case when r.id is null then null else public.raid_json(r, p_me) end,
    'unclaimed', coalesce((
      select jsonb_agg(jsonb_build_object('id', x.id, 'kind', x.kind, 'won', x.won_at is not null, 'minutes', x.mins) order by x.id)
        from (
          select tr.id, tr.kind, tr.won_at, sum(h.minutes)::int as mins
            from public.team_raids tr
            join public.team_raid_hits h on h.raid_id = tr.id and h.user_id = p_me
           where (tr.won_at is not null or tr.ends_at <= now())
             and tr.started_at > now() - interval '60 days'
             and not exists (select 1 from public.team_raid_claims c where c.raid_id = tr.id and c.user_id = p_me)
           group by tr.id
          having sum(h.minutes) > 0
        ) x
    ), '[]'::jsonb),
    'tickets', public.raid_tickets(p_me)
  );
end;
$$;
revoke all on function public.team_view(bigint, uuid) from public, anon, authenticated;

create or replace function public.my_team()
returns jsonb language plpgsql stable security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  tid bigint;
begin
  if me is null then raise exception 'not_signed_in'; end if;
  select team_id into tid from public.team_members where user_id = me;
  if tid is null then return null; end if;
  return public.team_view(tid, me);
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
  if exists (select 1 from public.team_members where user_id = me) then raise exception 'already_in_team'; end if;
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
  return public.team_view(tid, me);
end;
$$;

create or replace function public.join_team(p_code text)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  t public.teams;
  cur bigint;
begin
  perform public.study_room_guard(me);
  select * into t from public.teams where code = upper(trim(coalesce(p_code, ''))) and closed_at is null;
  if t.id is null then raise exception 'team_not_found'; end if;
  select team_id into cur from public.team_members where user_id = me;
  if cur = t.id then return public.team_view(t.id, me); end if;
  if cur is not null then raise exception 'already_in_team'; end if;
  perform 1 from public.teams where id = t.id for update;
  if (select count(*) from public.team_members where team_id = t.id) >= 10 then raise exception 'team_full'; end if;
  insert into public.team_members (user_id, team_id) values (me, t.id);
  return public.team_view(t.id, me);
end;
$$;

-- Takes [p_user] out of their team: a new leader if needed, closed when empty.
create or replace function public.team_remove(p_user uuid)
returns void language plpgsql security definer set search_path = public as $$
declare
  tid bigint;
  heir uuid;
begin
  delete from public.team_members where user_id = p_user returning team_id into tid;
  if tid is null then return; end if;
  select user_id into heir from public.team_members where team_id = tid order by joined_at, user_id limit 1;
  if heir is null then
    update public.teams set closed_at = now(), leader = null where id = tid and closed_at is null;
  else
    update public.teams set leader = heir where id = tid and (leader is null or leader = p_user);
  end if;
end;
$$;
revoke all on function public.team_remove(uuid) from public, anon, authenticated;

create or replace function public.leave_team()
returns void language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
begin
  if me is null then raise exception 'not_signed_in'; end if;
  perform public.team_remove(me);
end;
$$;

create or replace function public.kick_team_member(p_user uuid)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  tid bigint;
begin
  perform public.study_room_guard(me);
  select m.team_id into tid from public.team_members m
    join public.teams t on t.id = m.team_id
   where m.user_id = me and t.leader = me;
  if tid is null then raise exception 'not_leader'; end if;
  if p_user = me then raise exception 'cannot_kick_self'; end if;
  if not exists (select 1 from public.team_members where user_id = p_user and team_id = tid) then
    return public.team_view(tid, me);
  end if;
  perform public.team_remove(p_user);
  return public.team_view(tid, me);
end;
$$;

-- The team's 讀書室: join the open one, or open one named after the team.
create or replace function public.open_team_study_room()
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  t public.teams;
  rc text;
  room jsonb;
begin
  perform public.study_room_guard(me);
  select tm.* into t from public.teams tm join public.team_members m on m.team_id = tm.id where m.user_id = me;
  if t.id is null then raise exception 'not_in_team'; end if;
  perform public.study_rooms_tidy();
  select s.code into rc from public.study_rooms s
   where s.team_id = t.id and s.closed_at is null
     and exists (select 1 from public.study_room_members m where m.room_id = s.id)
   order by s.created_at desc limit 1;
  if rc is not null then return public.join_study_room(rc); end if;
  room := public.create_study_room(t.name);
  update public.study_rooms set team_id = t.id where code = room->>'code';
  return room;
end;
$$;

create or replace function public.start_team_raid(p_kind text)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  tid bigint;
  s record;
  n int;
begin
  perform public.study_room_guard(me);
  select team_id into tid from public.team_members where user_id = me;
  if tid is null then raise exception 'not_in_team'; end if;
  select * into s from public.raid_spec(p_kind);
  if s.per_member is null then raise exception 'bad_raid'; end if;
  perform 1 from public.teams where id = tid for update;
  if exists (select 1 from public.team_raids where team_id = tid and won_at is null and ends_at > now()) then
    raise exception 'raid_running';
  end if;
  if s.paid = 'ticket' and public.raid_tickets(me) < 1 then raise exception 'no_raid_ticket'; end if;
  select count(*) into n from public.team_members where team_id = tid;
  insert into public.team_raids (team_id, kind, hp, started_by, paid, ends_at)
  values (tid, p_kind, s.per_member * greatest(n, 2), me, s.paid, now() + make_interval(hours => s.hours));
  return public.team_view(tid, me);
end;
$$;

create or replace function public.report_raid_focus(p_key text, p_started_ms bigint, p_minutes int)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  tid bigint;
  r public.team_raids;
  st timestamptz;
  en timestamptz;
  credit int;
  today int;
begin
  perform public.study_room_guard(me);
  if p_key is null or char_length(p_key) not between 1 and 64 then raise exception 'bad_session'; end if;
  select team_id into tid from public.team_members where user_id = me;
  if tid is null then return null; end if;
  select * into r from public.team_raids where team_id = tid and won_at is null and ends_at > now()
   order by started_at desc limit 1 for update;
  if r.id is null then return null; end if;
  if exists (select 1 from public.team_raid_hits where user_id = me and session_key = p_key) then
    return jsonb_build_object('credited', 0, 'hp', r.hp, 'done', least(r.done, r.hp), 'won', false);
  end if;
  st := to_timestamp(coalesce(p_started_ms, 0) / 1000.0);
  en := st + make_interval(mins => least(greatest(coalesce(p_minutes, 0), 0), 240));
  -- A session that finished (give or take a little clock drift) in the last day; only the part
  -- after the raid started counts.
  if en > now() + interval '5 minutes' or en < now() - interval '1 day' then
    credit := 0;
  else
    credit := greatest(0, floor(extract(epoch from en - greatest(st, r.started_at)) / 60)::int);
    credit := least(credit, greatest(coalesce(p_minutes, 0), 0), 240);
  end if;
  select coalesce(sum(minutes), 0) into today from public.team_raid_hits where user_id = me and at > now() - interval '1 day';
  credit := greatest(0, least(credit, public.raid_day_cap() - today));
  insert into public.team_raid_hits (user_id, session_key, raid_id, minutes) values (me, p_key, r.id, credit);
  update public.team_raids set done = done + credit,
         won_at = case when done + credit >= hp then now() else null end
   where id = r.id returning * into r;
  return jsonb_build_object('credited', credit, 'hp', r.hp, 'done', least(r.done, r.hp), 'won', r.won_at is not null);
end;
$$;

create or replace function public.claim_raid_reward(p_raid bigint)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  r public.team_raids;
  mins int;
begin
  perform public.study_room_guard(me);
  select * into r from public.team_raids where id = p_raid;
  if r.id is null or (r.won_at is null and r.ends_at > now()) then raise exception 'not_claimable'; end if;
  select coalesce(sum(minutes), 0) into mins from public.team_raid_hits where raid_id = r.id and user_id = me;
  if mins <= 0 then raise exception 'not_claimable'; end if;
  insert into public.team_raid_claims (raid_id, user_id) values (r.id, me) on conflict do nothing;
  if not found then raise exception 'already_claimed'; end if;
  return jsonb_build_object('id', r.id, 'kind', r.kind, 'won', r.won_at is not null, 'minutes', mins);
end;
$$;

revoke all on function public.my_team() from public, anon;
revoke all on function public.create_team(text) from public, anon;
revoke all on function public.join_team(text) from public, anon;
revoke all on function public.leave_team() from public, anon;
revoke all on function public.kick_team_member(uuid) from public, anon;
revoke all on function public.open_team_study_room() from public, anon;
revoke all on function public.start_team_raid(text) from public, anon;
revoke all on function public.report_raid_focus(text, bigint, int) from public, anon;
revoke all on function public.claim_raid_reward(bigint) from public, anon;
grant execute on function public.my_team() to authenticated;
grant execute on function public.create_team(text) to authenticated;
grant execute on function public.join_team(text) to authenticated;
grant execute on function public.leave_team() to authenticated;
grant execute on function public.kick_team_member(uuid) to authenticated;
grant execute on function public.open_team_study_room() to authenticated;
grant execute on function public.start_team_raid(text) to authenticated;
grant execute on function public.report_raid_focus(text, bigint, int) to authenticated;
grant execute on function public.claim_raid_reward(bigint) to authenticated;
