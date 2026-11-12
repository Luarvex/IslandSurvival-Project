-- 孤島求生 · 檢舉、封鎖與名稱過濾（Google Play「使用者產生內容」政策）
-- Run after schema.sql, roles.sql and friends.sql (Supabase → SQL Editor). Safe to run again.
--
-- Names other players see (暱稱, 島名, 玩家 ID) are the app's only user-generated content.
-- Play asks for three things, all here:
--   name_ok(text)                     a word filter: a bad 暱稱 or 島名 is dropped on save
--   report_player(username, reason)   any signed-in player reports a name; admins review
--   block_player(username)            ends the friendship; neither side can ask again
--   unblock_player(username), blocked_players()
--   admin_reports(), admin_resolve_report(username, clear_name, clear_island)
-- A name an admin cleared stays banned for that player (moderated_names), so the app can't
-- upload it again.

-- ---------------------------------------------------------------------------------------
-- Word filter. Matching ignores case, spaces and common separators. Keep the list to words
-- that are never innocent inside a longer name (幹 alone would catch 幹部, 能幹).
-- ---------------------------------------------------------------------------------------
create table if not exists public.banned_words (word text primary key);
alter table public.banned_words enable row level security;  -- no policies: functions only

insert into public.banned_words (word) values
  ('幹你'), ('幹妳'), ('幹林'), ('幹拎'), ('操你'), ('操妳'), ('肏'), ('屌你'),
  ('雞掰'), ('機掰'), ('雞巴'), ('機巴'), ('靠北'), ('靠杯'), ('靠腰'), ('三小'),
  ('你娘'), ('妳娘'), ('他媽的'), ('你媽的'), ('婊子'), ('賤人'), ('傻逼'), ('煞筆'),
  ('智障'), ('去死'), ('自殺'), ('強姦'), ('強暴'), ('做愛'), ('性交'), ('色情'),
  ('援交'), ('陰莖'), ('陰道'), ('屁眼'), ('毒品'), ('納粹'), ('希特勒'),
  ('fuck'), ('fuk'), ('shit'), ('bitch'), ('cunt'), ('dick'), ('pussy'), ('porn'),
  ('nigger'), ('nigga'), ('faggot'), ('rape'), ('nazi'), ('hitler'), ('whore'), ('slut')
on conflict do nothing;

create or replace function public.name_ok(p text)
returns boolean language sql stable security definer set search_path = public as $$
  select p is null or not exists (
    select 1 from public.banned_words w
     where position(w.word in regexp_replace(lower(p), '[\s._\-·・*]+', '', 'g')) > 0
  );
$$;
revoke all on function public.name_ok(text) from public;
grant execute on function public.name_ok(text) to anon, authenticated;

-- Names an admin removed, per player: 'name' (暱稱) or 'island' (島名).
create table if not exists public.moderated_names (
  user_id uuid not null references auth.users (id) on delete cascade,
  kind    text not null check (kind in ('name', 'island')),
  value   text not null,
  at      timestamptz not null default now(),
  primary key (user_id, kind, value)
);
alter table public.moderated_names enable row level security;

-- A bad or banned name is dropped (null) rather than failing the save: others see the
-- fallback (玩家 ID, no 島名), and the player's island keeps working.
create or replace function public.saves_filter_name()
returns trigger language plpgsql security definer set search_path = public as $$
begin
  if new.island_name is not null and (
       not public.name_ok(new.island_name)
       or exists (select 1 from public.moderated_names m
                   where m.user_id = new.user_id and m.kind = 'island' and m.value = new.island_name)
     ) then
    new.island_name := null;
  end if;
  return new;
end;
$$;
drop trigger if exists saves_filter_name on public.saves;
create trigger saves_filter_name before insert or update of island_name on public.saves
  for each row execute function public.saves_filter_name();

create or replace function public.profiles_filter_name()
returns trigger language plpgsql security definer set search_path = public as $$
begin
  if new.display_name is not null and (
       not public.name_ok(new.display_name)
       or exists (select 1 from public.moderated_names m
                   where m.user_id = new.id and m.kind = 'name' and m.value = new.display_name)
     ) then
    new.display_name := null;
  end if;
  if new.island_name is not null and (
       not public.name_ok(new.island_name)
       or exists (select 1 from public.moderated_names m
                   where m.user_id = new.id and m.kind = 'island' and m.value = new.island_name)
     ) then
    new.island_name := null;
  end if;
  return new;
end;
$$;
drop trigger if exists profiles_filter_name on public.profiles;
create trigger profiles_filter_name before insert or update of display_name, island_name on public.profiles
  for each row execute function public.profiles_filter_name();

-- 玩家 ID: a new one must pass the filter too (set_username in referral.sql checks the format).
create or replace function public.profiles_filter_username()
returns trigger language plpgsql security definer set search_path = public as $$
begin
  if tg_op = 'INSERT' then
    if new.username is not null and not public.name_ok(new.username::text) then new.username := null; end if;
  elsif new.username is not null and new.username is distinct from old.username
     and not public.name_ok(new.username::text) then
    raise exception 'invalid_username';
  end if;
  return new;
end;
$$;
drop trigger if exists profiles_filter_username on public.profiles;
create trigger profiles_filter_username before insert or update of username on public.profiles
  for each row execute function public.profiles_filter_username();

-- ---------------------------------------------------------------------------------------
-- Reports
-- ---------------------------------------------------------------------------------------
create table if not exists public.player_reports (
  id          bigint generated always as identity primary key,
  reporter    uuid not null references auth.users (id) on delete cascade,
  target      uuid not null references auth.users (id) on delete cascade,
  reason      text not null check (reason in ('name', 'island', 'other')),
  -- What the target was called when reported (the name may change before an admin looks).
  seen_name   text,
  seen_island text,
  created_at  timestamptz not null default now(),
  resolved_at timestamptz
);
alter table public.player_reports enable row level security;
-- One open report per reporter, target and reason.
create unique index if not exists player_reports_open
  on public.player_reports (reporter, target, reason) where resolved_at is null;
create index if not exists player_reports_target on public.player_reports (target) where resolved_at is null;

create or replace function public.report_player(p_username text, p_reason text)
returns void language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  them uuid;
begin
  if me is null then raise exception 'not_signed_in'; end if;
  if p_reason not in ('name', 'island', 'other') then raise exception 'bad_reason'; end if;
  select id into them from public.profiles where username = lower(trim(p_username));
  if them is null then raise exception 'user_not_found'; end if;
  if them = me then raise exception 'cannot_report_self'; end if;
  if (select count(*) from public.player_reports
       where reporter = me and created_at > now() - interval '1 day') >= 20 then
    raise exception 'too_many_reports';
  end if;
  insert into public.player_reports (reporter, target, reason, seen_name, seen_island)
  select me, them, p_reason, public.player_name(them), coalesce(s.island_name, p.island_name)
    from public.profiles p left join public.saves s on s.user_id = p.id
   where p.id = them
  on conflict do nothing;
end;
$$;

-- ---------------------------------------------------------------------------------------
-- Blocks
-- ---------------------------------------------------------------------------------------
create table if not exists public.player_blocks (
  blocker    uuid not null references auth.users (id) on delete cascade,
  blocked    uuid not null references auth.users (id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (blocker, blocked),
  check (blocker <> blocked)
);
alter table public.player_blocks enable row level security;

create or replace function public.is_blocked(a uuid, b uuid)
returns boolean language sql stable security definer set search_path = public as $$
  select exists (select 1 from public.player_blocks
                  where (blocker = a and blocked = b) or (blocker = b and blocked = a));
$$;
revoke all on function public.is_blocked(uuid, uuid) from public;

-- Blocked either way: no friend request and no accepting one (send_friend_request inserts,
-- respond_friend_request updates). Gifts, visits and build invites already need a friendship.
create or replace function public.friendships_not_blocked()
returns trigger language plpgsql security definer set search_path = public as $$
begin
  if public.is_blocked(new.requester, new.addressee) then raise exception 'blocked'; end if;
  return new;
end;
$$;
drop trigger if exists friendships_not_blocked on public.friendships;
create trigger friendships_not_blocked before insert or update on public.friendships
  for each row execute function public.friendships_not_blocked();

create or replace function public.block_player(p_username text)
returns void language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  them uuid;
begin
  if me is null then raise exception 'not_signed_in'; end if;
  select id into them from public.profiles where username = lower(trim(p_username));
  if them is null then raise exception 'user_not_found'; end if;
  if them = me then raise exception 'cannot_block_self'; end if;
  if (select count(*) from public.player_blocks where blocker = me) >= 500 then
    raise exception 'too_many_blocks';
  end if;
  insert into public.player_blocks (blocker, blocked) values (me, them) on conflict do nothing;
  delete from public.friendships
   where least(requester, addressee) = least(me, them) and greatest(requester, addressee) = greatest(me, them);
  delete from public.build_invites where (owner = me and guest = them) or (owner = them and guest = me);
end;
$$;

create or replace function public.unblock_player(p_username text)
returns void language plpgsql security definer set search_path = public as $$
declare me uuid := auth.uid();
begin
  if me is null then raise exception 'not_signed_in'; end if;
  delete from public.player_blocks b using public.profiles p
   where b.blocker = me and b.blocked = p.id and p.username = lower(trim(p_username));
end;
$$;

create or replace function public.blocked_players()
returns table (username text, name text, blocked_at timestamptz)
language plpgsql stable security definer set search_path = public as $$
declare me uuid := auth.uid();
begin
  if me is null then raise exception 'not_signed_in'; end if;
  return query
    select p.username::text, public.player_name(p.id), b.created_at
      from public.player_blocks b join public.profiles p on p.id = b.blocked
     where b.blocker = me
     order by b.created_at desc;
end;
$$;

-- ---------------------------------------------------------------------------------------
-- Admin review
-- ---------------------------------------------------------------------------------------
-- Open reports, one row per reported player (most reported first).
create or replace function public.admin_reports()
returns table (username text, name text, island_name text, reports bigint, reasons text[], last_at timestamptz)
language plpgsql stable security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  return query
    select p.username::text, public.player_name(p.id), coalesce(s.island_name, p.island_name),
           count(*), array_agg(distinct r.reason), max(r.created_at)
      from public.player_reports r
      join public.profiles p on p.id = r.target
      left join public.saves s on s.user_id = p.id
     where r.resolved_at is null
     group by p.id, p.username, s.island_name, p.island_name
     order by count(*) desc, max(r.created_at) desc
     limit 200;
end;
$$;

-- Close a player's open reports, clearing their 暱稱 and/or 島名 (and banning that name for them).
create or replace function public.admin_resolve_report(p_username text, p_clear_name boolean, p_clear_island boolean)
returns void language plpgsql security definer set search_path = public as $$
declare
  them uuid;
  old_name text;
  old_island text;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  select p.id, p.display_name, coalesce(s.island_name, p.island_name)
    into them, old_name, old_island
    from public.profiles p left join public.saves s on s.user_id = p.id
   where p.username = lower(trim(p_username));
  if them is null then raise exception 'user_not_found'; end if;
  if p_clear_name and old_name is not null then
    insert into public.moderated_names (user_id, kind, value) values (them, 'name', old_name) on conflict do nothing;
    update public.profiles set display_name = null where id = them;
  end if;
  if p_clear_island and old_island is not null then
    insert into public.moderated_names (user_id, kind, value) values (them, 'island', old_island) on conflict do nothing;
    update public.profiles set island_name = null where id = them;
    update public.saves set island_name = null where user_id = them;
  end if;
  update public.player_reports set resolved_at = now() where target = them and resolved_at is null;
end;
$$;

revoke all on function public.report_player(text, text) from public, anon;
revoke all on function public.block_player(text) from public, anon;
revoke all on function public.unblock_player(text) from public, anon;
revoke all on function public.blocked_players() from public, anon;
revoke all on function public.admin_reports() from public, anon;
revoke all on function public.admin_resolve_report(text, boolean, boolean) from public, anon;
grant execute on function public.report_player(text, text) to authenticated;
grant execute on function public.block_player(text) to authenticated;
grant execute on function public.unblock_player(text) to authenticated;
grant execute on function public.blocked_players() to authenticated;
grant execute on function public.admin_reports() to authenticated;
grant execute on function public.admin_resolve_report(text, boolean, boolean) to authenticated;
