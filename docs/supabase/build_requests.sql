-- =====================================================================================
-- 孤島求生 · 幫忙蓋要先經過島主同意（競賽版 0.81.9）
-- Run after friends.sql, neighbors.sql, bonds.sql and friends_visit.sql
-- (Supabase → SQL Editor). Safe to run again.
-- =====================================================================================
-- A friend can help build on your island only once you agree:
--   request_build(owner)        a friend asks to help build on owner's island
--   allow_build(guest)          the owner agrees (or lets a friend in without being asked)
--   revoke_build(other)         either of the two ends it (the owner declines or takes it
--                               back; the guest withdraws the request or gives it up)
--   my_build_permissions()      every ask and permission the caller is part of, both ways
-- help_build() (friends_visit.sql) now also needs the owner's yes.
-- (A new table: friends.sql clears the old build_invites each time it is run.)

create table if not exists public.build_permissions (
  owner       uuid not null references auth.users (id) on delete cascade,
  guest       uuid not null references auth.users (id) on delete cascade,
  status      text not null default 'pending' check (status in ('pending', 'accepted')),
  created_at  timestamptz not null default now(),
  accepted_at timestamptz,
  primary key (owner, guest),
  check (owner <> guest)
);
create index if not exists build_permissions_guest on public.build_permissions (guest);
alter table public.build_permissions enable row level security;
revoke all on public.build_permissions from anon, authenticated;
-- No policies: only the functions below read or write it.

create or replace function public.can_help_build(p_owner uuid, p_guest uuid)
returns boolean language sql stable security definer set search_path = public as $$
  select public.are_friends(p_owner, p_guest) and exists (
    select 1 from public.build_permissions b where b.owner = p_owner and b.guest = p_guest and b.status = 'accepted'
  );
$$;

create or replace function public.request_build(p_owner uuid)
returns text language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  st text;
begin
  if me is null then raise exception 'not_signed_in'; end if;
  if me = p_owner or not public.are_friends(me, p_owner) then raise exception 'not_friends'; end if;
  if public.is_blocked(me, p_owner) then raise exception 'blocked'; end if;
  insert into public.build_permissions (owner, guest) values (p_owner, me)
  on conflict (owner, guest) do nothing;
  select status into st from public.build_permissions where owner = p_owner and guest = me;
  return st;
end;
$$;

create or replace function public.allow_build(p_guest uuid)
returns void language plpgsql security definer set search_path = public as $$
declare me uuid := auth.uid();
begin
  if me is null then raise exception 'not_signed_in'; end if;
  if me = p_guest or not public.are_friends(me, p_guest) then raise exception 'not_friends'; end if;
  insert into public.build_permissions (owner, guest, status, accepted_at) values (me, p_guest, 'accepted', now())
  on conflict (owner, guest) do update set status = 'accepted', accepted_at = coalesce(public.build_permissions.accepted_at, now());
end;
$$;

create or replace function public.revoke_build(p_other uuid)
returns void language plpgsql security definer set search_path = public as $$
declare me uuid := auth.uid();
begin
  if me is null then raise exception 'not_signed_in'; end if;
  delete from public.build_permissions
   where (owner = me and guest = p_other) or (owner = p_other and guest = me);
end;
$$;

-- other: the friend; mine: the caller owns the island (they ask me) or not (I ask them).
create or replace function public.my_build_permissions()
returns table (other uuid, mine boolean, status text)
language plpgsql stable security definer set search_path = public as $$
declare me uuid := auth.uid();
begin
  if me is null then raise exception 'not_signed_in'; end if;
  return query
    select case when b.owner = me then b.guest else b.owner end, b.owner = me, b.status
      from public.build_permissions b
     where me in (b.owner, b.guest)
       and public.are_friends(b.owner, b.guest);
end;
$$;

-- help_build: friends, and the owner said yes.
create or replace function public.help_build(p_owner uuid, p_building text, p_x int, p_y int)
returns bigint language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  new_id bigint;
begin
  if me is null then raise exception 'not_signed_in'; end if;
  if me = p_owner or not public.are_friends(me, p_owner) then raise exception 'not_friends'; end if;
  if not public.can_help_build(p_owner, me) then raise exception 'build_not_allowed'; end if;
  if public.is_blocked(me, p_owner) then raise exception 'blocked'; end if;
  if p_building !~ '^[A-Z0-9_]{1,40}$' then raise exception 'bad_building'; end if;
  if p_x not between -500 and 500 or p_y not between -500 and 500 then raise exception 'bad_tile'; end if;
  if public.help_build_left(p_owner) <= 0 then raise exception 'help_limit'; end if;
  if (select count(*) from public.build_contributions where owner = p_owner and applied_at is null) >= 30 then
    raise exception 'too_many_waiting';
  end if;
  insert into public.build_contributions (owner, builder, building, x, y)
  values (p_owner, me, p_building, p_x, p_y) returning id into new_id;
  return new_id;
end;
$$;

revoke all on function public.can_help_build(uuid, uuid) from public, anon, authenticated;
revoke all on function public.request_build(uuid) from public, anon;
revoke all on function public.allow_build(uuid) from public, anon;
revoke all on function public.revoke_build(uuid) from public, anon;
revoke all on function public.my_build_permissions() from public, anon;
revoke all on function public.help_build(uuid, text, int, int) from public, anon;
grant execute on function public.request_build(uuid) to authenticated;
grant execute on function public.allow_build(uuid) to authenticated;
grant execute on function public.revoke_build(uuid) to authenticated;
grant execute on function public.my_build_permissions() to authenticated;
grant execute on function public.help_build(uuid, text, int, int) to authenticated;
