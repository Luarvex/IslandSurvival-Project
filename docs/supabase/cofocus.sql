-- =====================================================================================
-- 孤島求生 · 一起專注（競賽版 0.81.7）
-- Run after schema.sql, friends.sql, social.sql, neighbors.sql and bonds.sql
-- (Supabase → SQL Editor). Safe to run again.
-- =====================================================================================
-- Two friends whose focus sessions overlapped by 20 minutes or more "focused together". Each of
-- them gets a reward once per friend and day (Taipei date), at most 3 friends a day, and the
-- friendship gets +10 友誼值 once a day per pair (bond kind 'together').
--
--   share_focus_sessions(sessions)   the app uploads its completed sessions of the last days:
--                                    [{"s": start (epoch ms), "m": focused minutes}, ...]
--   my_cofocus()                     overlaps with friends in the last 2 days, and whether taken
--   claim_cofocus(friend, day)       takes that day's reward with that friend: the minutes
--                                    together, or 0 (none, already taken, or 3 taken that day)
--
-- Nothing has to be live: whoever syncs second sees it at once, the other on their next sync.

-- ---- The sessions -----------------------------------------------------------------------

create table if not exists public.focus_sessions (
  user_id    uuid not null references auth.users (id) on delete cascade,
  started_at timestamptz not null,
  ended_at   timestamptz not null,
  primary key (user_id, started_at),
  check (ended_at > started_at and ended_at - started_at <= interval '4 hours')
);
create index if not exists focus_sessions_end on public.focus_sessions (ended_at);
alter table public.focus_sessions enable row level security;
revoke all on public.focus_sessions from anon, authenticated;
-- No policies: only the functions below read or write it.

create table if not exists public.cofocus_claims (
  user_id  uuid not null references auth.users (id) on delete cascade,
  friend   uuid not null references auth.users (id) on delete cascade,
  day      date not null,
  minutes  int  not null check (minutes between 1 and 240),
  at       timestamptz not null default now(),
  primary key (user_id, friend, day)
);
alter table public.cofocus_claims enable row level security;
revoke all on public.cofocus_claims from anon, authenticated;

-- 友誼值 for focusing together: once a day per pair.
alter table public.bond_events drop constraint if exists bond_events_kind_check;
alter table public.bond_events add constraint bond_events_kind_check
  check (kind in ('gift', 'help', 'board', 'visit', 'cofocus', 'together'));
create unique index if not exists bond_events_once_together
  on public.bond_events (pair_a, pair_b, kind, day) where kind = 'together';

-- ---- Uploading --------------------------------------------------------------------------

create or replace function public.share_focus_sessions(p_sessions jsonb)
returns int language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  x jsonb;
  s timestamptz;
  m int;
  n int := 0;
begin
  if me is null then raise exception 'not_signed_in'; end if;
  if p_sessions is null or jsonb_typeof(p_sessions) <> 'array' or jsonb_array_length(p_sessions) > 30 then
    raise exception 'bad_sessions';
  end if;
  for x in select * from jsonb_array_elements(p_sessions) loop
    continue when jsonb_typeof(x->'s') <> 'number' or jsonb_typeof(x->'m') <> 'number';
    s := to_timestamp((x->>'s')::numeric / 1000);
    m := (x->>'m')::numeric::int;
    -- Only recent, finished, plausible sessions.
    continue when m < 1 or m > 240;
    continue when s < now() - interval '3 days' or s + make_interval(mins => m) > now() + interval '10 minutes';
    insert into public.focus_sessions (user_id, started_at, ended_at)
    values (me, s, s + make_interval(mins => m))
    on conflict (user_id, started_at) do update set ended_at = excluded.ended_at;
    n := n + 1;
  end loop;
  delete from public.focus_sessions where user_id = me and ended_at < now() - interval '7 days';
  return n;
end;
$$;

-- ---- Finding the overlaps -----------------------------------------------------------------

-- The longest overlap (minutes) of [me]'s and [friend]'s sessions on each Taipei day, from
-- [since] on (the day is that of the later start). 20 minutes and more only.
create or replace function public.cofocus_overlaps(p_me uuid, p_friend uuid, p_since date)
returns table (day date, minutes int, started timestamptz)
language sql stable security definer set search_path = public as $$
  select distinct on (d) d, mins, st
    from (
      select (greatest(a.started_at, b.started_at) at time zone 'Asia/Taipei')::date as d,
             (extract(epoch from least(a.ended_at, b.ended_at) - greatest(a.started_at, b.started_at)) / 60)::int as mins,
             greatest(a.started_at, b.started_at) as st
        from public.focus_sessions a
        join public.focus_sessions b
          on b.user_id = p_friend
         and b.started_at < a.ended_at and a.started_at < b.ended_at
       where a.user_id = p_me
         and a.ended_at >= (p_since::timestamp at time zone 'Asia/Taipei')
    ) o
   where mins >= 20 and d >= p_since
   order by d, mins desc;
$$;

create or replace function public.my_cofocus()
returns table (friend uuid, day date, minutes int, started timestamptz, claimed boolean)
language plpgsql stable security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  since date := (now() at time zone 'Asia/Taipei')::date - 1;
begin
  if me is null then raise exception 'not_signed_in'; end if;
  return query
    select f.other, o.day, o.minutes, o.started,
           exists (select 1 from public.cofocus_claims c where c.user_id = me and c.friend = f.other and c.day = o.day)
      from (
        select case when fr.requester = me then fr.addressee else fr.requester end as other
          from public.friendships fr
         where me in (fr.requester, fr.addressee) and fr.status = 'accepted'
      ) f
      cross join lateral public.cofocus_overlaps(me, f.other, since) o
     order by o.day desc, o.minutes desc;
end;
$$;

-- ---- Taking the reward --------------------------------------------------------------------

create or replace function public.claim_cofocus(p_friend uuid, p_day date)
returns int language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  today_tw date := (now() at time zone 'Asia/Taipei')::date;
  mins int;
begin
  if me is null then raise exception 'not_signed_in'; end if;
  if p_day is null or p_day < today_tw - 1 or p_day > today_tw then return 0; end if;
  if not public.are_friends(me, p_friend) then return 0; end if;
  select o.minutes into mins from public.cofocus_overlaps(me, p_friend, p_day) o where o.day = p_day;
  if mins is null then return 0; end if;
  -- At most 3 friends a day.
  if (select count(*) from public.cofocus_claims c where c.user_id = me and c.day = p_day) >= 3 then return 0; end if;
  begin
    insert into public.cofocus_claims (user_id, friend, day, minutes) values (me, p_friend, p_day, least(mins, 240));
  exception when unique_violation then
    return 0;
  end;
  perform public.bond_add(me, p_friend, 'together', 10, p_day);
  return least(mins, 240);
end;
$$;

revoke all on function public.share_focus_sessions(jsonb) from public, anon;
revoke all on function public.cofocus_overlaps(uuid, uuid, date) from public, anon, authenticated;
revoke all on function public.my_cofocus() from public, anon;
revoke all on function public.claim_cofocus(uuid, date) from public, anon;
grant execute on function public.share_focus_sessions(jsonb) to authenticated;
grant execute on function public.my_cofocus() to authenticated;
grant execute on function public.claim_cofocus(uuid, date) to authenticated;
