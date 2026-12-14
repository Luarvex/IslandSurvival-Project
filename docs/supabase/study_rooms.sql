-- =====================================================================================
-- 孤島求生 · 讀書室（1.0.0）
-- Run after schema.sql, moderation.sql and ops.sql (Supabase → SQL Editor). Safe to run again.
-- =====================================================================================
-- A room of up to 8 players who see each other focus in real time. Anyone signed in opens one
-- and gets a 6-letter code (and an invite link); others join with the code. Friends are not
-- needed. Each player is in at most one room; a room closes when its last player leaves.
--
--   create_study_room(name)        opens a room and joins it; returns the room
--   join_study_room(code)          joins (leaving any other room); returns the room
--   leave_study_room()             leaves; the room closes when it empties
--   study_room_beat(state, started_ms, until_ms, today_minutes)
--                                  the app's heartbeat (every 30 s while it is open): what this
--                                  player is doing now; returns the room, or null if not in one
--   kick_study_member(user)        the room's owner removes someone
--
-- The room (jsonb): { code, name, mine (I opened it), members: [ { id, name, username, me,
--   state ('idle' | 'focus' | 'paused'), started, until (epoch ms or null), today (minutes),
--   seen (seconds since the last heartbeat) } ] }. Players who blocked each other don't see
--   each other. Players gone a day are taken out.

create table if not exists public.study_rooms (
  id         bigserial primary key,
  code       text not null unique check (code ~ '^[A-HJ-NP-Z2-9]{6}$'),
  name       text not null check (char_length(name) between 1 and 20),
  owner      uuid not null references auth.users (id) on delete cascade,
  created_at timestamptz not null default now(),
  closed_at  timestamptz
);
create index if not exists study_rooms_owner on public.study_rooms (owner, created_at);
alter table public.study_rooms enable row level security;
revoke all on public.study_rooms from anon, authenticated;

create table if not exists public.study_room_members (
  user_id       uuid primary key references auth.users (id) on delete cascade,
  room_id       bigint not null references public.study_rooms (id) on delete cascade,
  joined_at     timestamptz not null default now(),
  seen_at       timestamptz not null default now(),
  state         text not null default 'idle' check (state in ('idle', 'focus', 'paused')),
  focus_started timestamptz,
  focus_until   timestamptz,
  today_minutes int not null default 0 check (today_minutes between 0 and 1440)
);
create index if not exists study_room_members_room on public.study_room_members (room_id);
alter table public.study_room_members enable row level security;
revoke all on public.study_room_members from anon, authenticated;
-- No policies: only the functions below read or write them.

-- The room as [p_me] sees it.
create or replace function public.study_room_view(p_room bigint, p_me uuid)
returns jsonb language sql stable security definer set search_path = public as $$
  select jsonb_build_object(
    'code', r.code,
    'name', r.name,
    'mine', r.owner = p_me,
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

-- Takes out players gone a day and closes the rooms left empty.
create or replace function public.study_rooms_tidy()
returns void language plpgsql security definer set search_path = public as $$
begin
  delete from public.study_room_members where seen_at < now() - interval '1 day';
  update public.study_rooms r set closed_at = now()
   where r.closed_at is null
     and not exists (select 1 from public.study_room_members m where m.room_id = r.id);
end;
$$;
revoke all on function public.study_rooms_tidy() from public, anon, authenticated;

create or replace function public.study_room_guard(p_me uuid)
returns void language plpgsql stable security definer set search_path = public as $$
begin
  if p_me is null then raise exception 'not_signed_in'; end if;
  if public.banned_kind(p_me) is not null then raise exception 'account_banned'; end if;
end;
$$;
revoke all on function public.study_room_guard(uuid) from public, anon, authenticated;

create or replace function public.leave_study_room()
returns void language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  rid bigint;
begin
  if me is null then raise exception 'not_signed_in'; end if;
  delete from public.study_room_members where user_id = me returning room_id into rid;
  if rid is not null and not exists (select 1 from public.study_room_members where room_id = rid) then
    update public.study_rooms set closed_at = now() where id = rid and closed_at is null;
  end if;
end;
$$;

create or replace function public.create_study_room(p_name text)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  nm text := left(trim(coalesce(p_name, '')), 20);
  c text;
  rid bigint;
  alphabet constant text := 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
begin
  perform public.study_room_guard(me);
  if nm = '' then nm := '讀書室'; end if;
  -- The same word filter as 暱稱 and 島名 (moderation.sql); the admin site can close a room too.
  if not public.name_ok(nm) then raise exception 'bad_room_name'; end if;
  -- At most 10 new rooms a day each.
  if (select count(*) from public.study_rooms where owner = me and created_at > now() - interval '1 day') >= 10 then
    raise exception 'too_many_rooms';
  end if;
  perform public.study_rooms_tidy();
  perform public.leave_study_room();
  loop
    c := '';
    for i in 1..6 loop
      c := c || substr(alphabet, 1 + floor(random() * length(alphabet))::int, 1);
    end loop;
    begin
      insert into public.study_rooms (code, name, owner) values (c, nm, me) returning id into rid;
      exit;
    exception when unique_violation then
      -- try another code
    end;
  end loop;
  insert into public.study_room_members (user_id, room_id) values (me, rid);
  return public.study_room_view(rid, me);
end;
$$;

create or replace function public.join_study_room(p_code text)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  r public.study_rooms;
  cur bigint;
begin
  perform public.study_room_guard(me);
  perform public.study_rooms_tidy();
  select * into r from public.study_rooms
   where code = upper(trim(coalesce(p_code, ''))) and closed_at is null;
  if r.id is null then raise exception 'room_not_found'; end if;
  select room_id into cur from public.study_room_members where user_id = me;
  if cur = r.id then return public.study_room_view(r.id, me); end if;
  if (select count(*) from public.study_room_members where room_id = r.id) >= 8 then raise exception 'room_full'; end if;
  perform public.leave_study_room();
  insert into public.study_room_members (user_id, room_id) values (me, r.id);
  return public.study_room_view(r.id, me);
end;
$$;

create or replace function public.study_room_beat(p_state text, p_started_ms bigint, p_until_ms bigint, p_today int)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  rid bigint;
  st timestamptz;
  un timestamptz;
  s text := case when p_state in ('focus', 'paused') then p_state else 'idle' end;
begin
  if me is null then raise exception 'not_signed_in'; end if;
  select room_id into rid from public.study_room_members where user_id = me;
  if rid is null then return null; end if;
  if public.banned_kind(me) is not null then
    perform public.leave_study_room();
    return null;
  end if;
  if s <> 'idle' and p_started_ms is not null and p_until_ms is not null then
    st := to_timestamp(p_started_ms / 1000.0);
    un := to_timestamp(p_until_ms / 1000.0);
    -- Plausible sessions only (at most 4 hours, started in the last 4 hours).
    if un <= st or un - st > interval '4 hours' or st < now() - interval '4 hours' or st > now() + interval '5 minutes' then
      s := 'idle'; st := null; un := null;
    end if;
  else
    s := 'idle';
  end if;
  update public.study_room_members
     set seen_at = now(), state = s, focus_started = st, focus_until = un,
         today_minutes = least(greatest(coalesce(p_today, 0), 0), 1440)
   where user_id = me;
  return public.study_room_view(rid, me);
end;
$$;

create or replace function public.kick_study_member(p_user uuid)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  rid bigint;
begin
  perform public.study_room_guard(me);
  select m.room_id into rid from public.study_room_members m
    join public.study_rooms r on r.id = m.room_id
   where m.user_id = me and r.owner = me;
  if rid is null then raise exception 'not_owner'; end if;
  if p_user = me then raise exception 'cannot_kick_self'; end if;
  delete from public.study_room_members where user_id = p_user and room_id = rid;
  return public.study_room_view(rid, me);
end;
$$;

revoke all on function public.create_study_room(text) from public, anon;
revoke all on function public.join_study_room(text) from public, anon;
revoke all on function public.leave_study_room() from public, anon;
revoke all on function public.study_room_beat(text, bigint, bigint, int) from public, anon;
revoke all on function public.kick_study_member(uuid) from public, anon;
grant execute on function public.create_study_room(text) to authenticated;
grant execute on function public.join_study_room(text) to authenticated;
grant execute on function public.leave_study_room() to authenticated;
grant execute on function public.study_room_beat(text, bigint, bigint, int) to authenticated;
grant execute on function public.kick_study_member(uuid) to authenticated;
