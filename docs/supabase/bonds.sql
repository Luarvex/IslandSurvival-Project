-- =====================================================================================
-- 孤島求生 · 友誼等級（競賽版 0.80.10）
-- Run after schema.sql, friends.sql, social.sql and neighbors.sql (Supabase → SQL Editor).
-- Safe to run again. Run it again after re-running neighbors.sql (it replaces help_build_left).
-- =====================================================================================
--   my_bonds()                        your friends' 友誼值, level, today's points and the level
--                                     gifts you took; it also counts 一起專注 for the past week
--   bond_visit(friend)                visiting their island (+2 the first time a day)
--   claim_bond_reward(friend, level)  take a level's gift once (true when taken now)
--
-- Two friends share one 友誼值, raised by what they do for each other (at most 30 a day per
-- pair, Taipei date):
--   gift     a free gift sent to them                              +10
--   help     a building placed on their island (摯友)              +4 each
--   board    a message on their island's board                     +3, once a day each
--   visit    looking at their island                               +2, once a day each
--   cofocus  both focused 25+ minutes on the same day               +6, once a day per pair
-- Levels (the app has the same table, domain/Bonds.kt): 0, 20, 60, 120, 200, 300, 420, 560,
-- 720, 900 → Lv1..Lv10. Lv3 and Lv6 let 摯友 help build 1 and 2 more times a day.
-- Unfriending clears the 友誼值 (it lives on the friendship row); level gifts already taken
-- stay taken.

alter table public.friendships add column if not exists bond_points int not null default 0;

create table if not exists public.bond_events (
  id         bigint generated always as identity primary key,
  pair_a     uuid not null references auth.users (id) on delete cascade,  -- least of the two
  pair_b     uuid not null references auth.users (id) on delete cascade,  -- greatest of the two
  actor      uuid not null references auth.users (id) on delete cascade,
  kind       text not null check (kind in ('gift', 'help', 'board', 'visit', 'cofocus')),
  day        date not null,
  points     int  not null check (points between 1 and 30),
  created_at timestamptz not null default now(),
  check (pair_a < pair_b)
);
create index if not exists bond_events_pair_day on public.bond_events (pair_a, pair_b, day);
create unique index if not exists bond_events_once_each
  on public.bond_events (pair_a, pair_b, actor, kind, day) where kind in ('board', 'visit');
create unique index if not exists bond_events_once_pair
  on public.bond_events (pair_a, pair_b, kind, day) where kind = 'cofocus';
alter table public.bond_events enable row level security;  -- no policies: functions only

create table if not exists public.bond_rewards (
  user_id    uuid not null references auth.users (id) on delete cascade,
  friend     uuid not null references auth.users (id) on delete cascade,
  level      int  not null check (level between 2 and 10),
  claimed_at timestamptz not null default now(),
  primary key (user_id, friend, level)
);
alter table public.bond_rewards enable row level security;  -- no policies: functions only

create or replace function public.bond_level(p int)
returns int language sql immutable as $$
  select case
    when p >= 900 then 10 when p >= 720 then 9 when p >= 560 then 8 when p >= 420 then 7
    when p >= 300 then 6  when p >= 200 then 5 when p >= 120 then 4 when p >= 60 then 3
    when p >= 20 then 2   else 1 end;
$$;

create or replace function public.bond_points_of(a uuid, b uuid)
returns int language sql stable security definer set search_path = public as $$
  select coalesce((select f.bond_points from public.friendships f
                    where least(f.requester, f.addressee) = least(a, b)
                      and greatest(f.requester, f.addressee) = greatest(a, b)
                      and f.status = 'accepted'), 0);
$$;

-- Adds up to [p_points] for something [p_actor] did for [p_other] on [p_day] (today when null),
-- within the pair's 30 a day. Returns the points given (0 when capped, repeated or not friends).
create or replace function public.bond_add(p_actor uuid, p_other uuid, p_kind text, p_points int, p_day date default null)
returns int language plpgsql security definer set search_path = public as $$
declare
  a uuid := least(p_actor, p_other);
  b uuid := greatest(p_actor, p_other);
  d date := coalesce(p_day, (now() at time zone 'Asia/Taipei')::date);
  used int;
  give int;
begin
  if p_actor is null or p_other is null or p_actor = p_other then return 0; end if;
  if not public.are_friends(p_actor, p_other) then return 0; end if;
  select coalesce(sum(e.points), 0) into used from public.bond_events e where e.pair_a = a and e.pair_b = b and e.day = d;
  give := least(p_points, 30 - used);
  if give <= 0 then return 0; end if;
  begin
    insert into public.bond_events (pair_a, pair_b, actor, kind, day, points) values (a, b, p_actor, p_kind, d, give);
  exception when unique_violation then
    return 0;
  end;
  update public.friendships f set bond_points = f.bond_points + give
   where least(f.requester, f.addressee) = a and greatest(f.requester, f.addressee) = b and f.status = 'accepted';
  return give;
end;
$$;

-- What friends already do raises it by itself: free gifts, helping build, board messages.
create or replace function public.bond_on_gift()
returns trigger language plpgsql security definer set search_path = public as $$
begin
  if new.kind in ('coins', 'diamonds', 'pack') then perform public.bond_add(new.sender, new.recipient, 'gift', 10); end if;
  return new;
end;
$$;
drop trigger if exists bond_on_gift on public.gifts;
create trigger bond_on_gift after insert on public.gifts for each row execute function public.bond_on_gift();

create or replace function public.bond_on_help()
returns trigger language plpgsql security definer set search_path = public as $$
begin
  perform public.bond_add(new.builder, new.owner, 'help', 4);
  return new;
end;
$$;
drop trigger if exists bond_on_help on public.build_contributions;
create trigger bond_on_help after insert on public.build_contributions for each row execute function public.bond_on_help();

create or replace function public.bond_on_message()
returns trigger language plpgsql security definer set search_path = public as $$
begin
  if new.author <> new.owner then perform public.bond_add(new.author, new.owner, 'board', 3); end if;
  return new;
end;
$$;
drop trigger if exists bond_on_message on public.island_messages;
create trigger bond_on_message after insert on public.island_messages for each row execute function public.bond_on_message();

-- Looking at a friend's island (a visit, or their island next door).
create or replace function public.bond_visit(p_friend uuid)
returns int language plpgsql security definer set search_path = public as $$
declare me uuid := auth.uid();
begin
  if me is null then raise exception 'not_signed_in'; end if;
  if not public.are_friends(me, p_friend) then raise exception 'not_friends'; end if;
  return public.bond_add(me, p_friend, 'visit', 2);
end;
$$;

-- The day's focus minutes in a focus_stats summary ({"days":[{"d":"2026-11-06","m":45}, ...]}),
-- for the last 7 days, 25 minutes and more.
create or replace function public.bond_focus_days(p_summary jsonb)
returns setof date language sql immutable as $$
  select (x->>'d')::date
    from jsonb_array_elements(case when jsonb_typeof(p_summary->'days') = 'array' then p_summary->'days' else '[]'::jsonb end) x
   where (x->>'d') ~ '^\d{4}-\d{2}-\d{2}$'
     and (x->>'m') ~ '^\d{1,4}$'
     and (x->>'m')::int >= 25;
$$;

create or replace function public.my_bonds()
returns table (friend uuid, points int, level int, today int, claimed int[])
language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  today_tw date := (now() at time zone 'Asia/Taipei')::date;
  mine jsonb;
  theirs jsonb;
  f record;
  d date;
begin
  if me is null then raise exception 'not_signed_in'; end if;
  -- 一起專注: days in the past week both of you focused 25+ minutes (from the summaries the
  -- apps upload, social.sql). Each day counts once per pair.
  select s.summary into mine from public.focus_stats s where s.user_id = me;
  if mine is not null then
    for f in
      select case when fr.requester = me then fr.addressee else fr.requester end as other
        from public.friendships fr where me in (fr.requester, fr.addressee) and fr.status = 'accepted'
    loop
      select s.summary into theirs from public.focus_stats s where s.user_id = f.other;
      continue when theirs is null;
      for d in
        select x from public.bond_focus_days(mine) x where x between today_tw - 6 and today_tw
        intersect
        select y from public.bond_focus_days(theirs) y
      loop
        perform public.bond_add(me, f.other, 'cofocus', 6, d);
      end loop;
    end loop;
  end if;
  return query
    with mine_f as (
      select case when fr.requester = me then fr.addressee else fr.requester end as other, fr.bond_points as pts
        from public.friendships fr where me in (fr.requester, fr.addressee) and fr.status = 'accepted'
    )
    select m.other, m.pts, public.bond_level(m.pts),
           coalesce((select sum(e.points) from public.bond_events e
                      where e.pair_a = least(me, m.other) and e.pair_b = greatest(me, m.other) and e.day = today_tw), 0)::int,
           coalesce((select array_agg(r.level order by r.level) from public.bond_rewards r
                      where r.user_id = me and r.friend = m.other), '{}'::int[])
      from mine_f m;
end;
$$;

-- A level's gift, once per friend and level. The app pays it after a true.
create or replace function public.claim_bond_reward(p_friend uuid, p_level int)
returns boolean language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  n int;
begin
  if me is null then raise exception 'not_signed_in'; end if;
  if p_level not between 2 and 10 then raise exception 'bad_level'; end if;
  if not public.are_friends(me, p_friend) then raise exception 'not_friends'; end if;
  if public.bond_level(public.bond_points_of(me, p_friend)) < p_level then raise exception 'bond_level_low'; end if;
  insert into public.bond_rewards (user_id, friend, level) values (me, p_friend, p_level) on conflict do nothing;
  get diagnostics n = row_count;
  return n > 0;
end;
$$;

-- 摯友 help a little more as the friendship grows: 3 a day, 4 from Lv3, 5 from Lv6.
-- Replaces neighbors.sql's help_build_left (help_build checks through it).
create or replace function public.help_build_limit(a uuid, b uuid)
returns int language sql stable security definer set search_path = public as $$
  select 3 + case when public.bond_level(public.bond_points_of(a, b)) >= 6 then 2
                  when public.bond_level(public.bond_points_of(a, b)) >= 3 then 1 else 0 end;
$$;

create or replace function public.help_build_left(p_owner uuid)
returns int language plpgsql stable security definer set search_path = public as $$
declare me uuid := auth.uid();
begin
  if me is null then raise exception 'not_signed_in'; end if;
  return greatest(0, public.help_build_limit(me, p_owner) - (
    select count(*) from public.build_contributions
     where owner = p_owner and builder = me
       and (created_at at time zone 'Asia/Taipei')::date = (now() at time zone 'Asia/Taipei')::date
  ))::int;
end;
$$;

revoke all on function public.bond_level(int)                          from public, anon;
revoke all on function public.bond_points_of(uuid, uuid)               from public, anon, authenticated;
revoke all on function public.bond_add(uuid, uuid, text, int, date)    from public, anon, authenticated;
revoke all on function public.bond_on_gift()                           from public, anon, authenticated;
revoke all on function public.bond_on_help()                           from public, anon, authenticated;
revoke all on function public.bond_on_message()                        from public, anon, authenticated;
revoke all on function public.bond_focus_days(jsonb)                   from public, anon, authenticated;
revoke all on function public.help_build_limit(uuid, uuid)             from public, anon, authenticated;
revoke all on function public.bond_visit(uuid)                         from public, anon;
revoke all on function public.my_bonds()                               from public, anon;
revoke all on function public.claim_bond_reward(uuid, int)             from public, anon;
revoke all on function public.help_build_left(uuid)                    from public, anon;
grant execute on function public.bond_level(int)              to authenticated;
grant execute on function public.bond_visit(uuid)             to authenticated;
grant execute on function public.my_bonds()                   to authenticated;
grant execute on function public.claim_bond_reward(uuid, int) to authenticated;
grant execute on function public.help_build_left(uuid)        to authenticated;
