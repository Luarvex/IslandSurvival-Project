-- =====================================================================================
-- 孤島求生 · 摯友、幫摯友蓋建築、島嶼留言板（競賽版 0.80.0）
-- Run after schema.sql, roles.sql, friends.sql and moderation.sql (Supabase → SQL Editor).
-- Safe to run again.
-- =====================================================================================
--   request_best_friend(friend)       ask a friend to be 摯友 (they must accept)
--   respond_best_friend(from, accept)
--   remove_best_friend(friend)
--   list_best_friends()               your 摯友 and requests, both ways
--   help_build(owner, building, x, y) place a building from your bag on a 摯友's island;
--                                     their app takes it in (claim_contributions, friends.sql)
--   help_build_left(owner)            how many more you can place there today (bonds.sql replaces
--                                     it with one that grows with the 友誼等級: run bonds.sql again
--                                     after this file)
--   post_island_message(owner, body)  write on the board of your own or a friend's island
--   island_messages(owner)            the newest 50 messages on that board
--   delete_island_message(id)         the author or the island's owner removes one
-- Everything goes through security-definer functions; the tables are not writable from the app.

-- ---------------------------------------------------------------------------------------
-- 摯友: a closer tie between two friends. At most 3 per player (pending ones count).
-- ---------------------------------------------------------------------------------------
create table if not exists public.best_friends (
  id          bigint generated always as identity primary key,
  requester   uuid not null references auth.users (id) on delete cascade,
  addressee   uuid not null references auth.users (id) on delete cascade,
  status      text not null default 'pending' check (status in ('pending', 'accepted')),
  created_at  timestamptz not null default now(),
  accepted_at timestamptz,
  check (requester <> addressee)
);
create unique index if not exists best_friends_pair
  on public.best_friends (least(requester, addressee), greatest(requester, addressee));
alter table public.best_friends enable row level security;
drop policy if exists "best friends: mine" on public.best_friends;
create policy "best friends: mine" on public.best_friends for select to authenticated
  using (auth.uid() in (requester, addressee));

create or replace function public.are_best_friends(a uuid, b uuid)
returns boolean language sql stable security definer set search_path = public as $$
  select exists (
    select 1 from public.best_friends
     where status = 'accepted'
       and least(requester, addressee) = least(a, b)
       and greatest(requester, addressee) = greatest(a, b)
  );
$$;
revoke all on function public.are_best_friends(uuid, uuid) from public;

-- Returns 'requested', 'accepted' (they had already asked you) or 'already'.
create or replace function public.request_best_friend(p_friend uuid)
returns text language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  row public.best_friends;
begin
  if me is null then raise exception 'not_signed_in'; end if;
  if not public.are_friends(me, p_friend) then raise exception 'not_friends'; end if;
  if public.is_blocked(me, p_friend) then raise exception 'blocked'; end if;
  select * into row from public.best_friends
   where least(requester, addressee) = least(me, p_friend) and greatest(requester, addressee) = greatest(me, p_friend);
  if row.id is null then
    if (select count(*) from public.best_friends where me in (requester, addressee)) >= 3 then
      raise exception 'too_many_best_friends';
    end if;
    if (select count(*) from public.best_friends where p_friend in (requester, addressee)) >= 3 then
      raise exception 'their_best_friends_full';
    end if;
    insert into public.best_friends (requester, addressee) values (me, p_friend);
    return 'requested';
  elsif row.status = 'accepted' then
    return 'already';
  elsif row.addressee = me then
    update public.best_friends set status = 'accepted', accepted_at = now() where id = row.id;
    return 'accepted';
  else
    return 'already';
  end if;
end;
$$;

create or replace function public.respond_best_friend(p_from uuid, p_accept boolean)
returns void language plpgsql security definer set search_path = public as $$
declare me uuid := auth.uid();
begin
  if me is null then raise exception 'not_signed_in'; end if;
  if p_accept then
    update public.best_friends set status = 'accepted', accepted_at = now()
     where requester = p_from and addressee = me and status = 'pending';
    if not found then raise exception 'request_not_found'; end if;
  else
    delete from public.best_friends where requester = p_from and addressee = me and status = 'pending';
  end if;
end;
$$;

create or replace function public.remove_best_friend(p_friend uuid)
returns void language plpgsql security definer set search_path = public as $$
declare me uuid := auth.uid();
begin
  if me is null then raise exception 'not_signed_in'; end if;
  delete from public.best_friends
   where least(requester, addressee) = least(me, p_friend) and greatest(requester, addressee) = greatest(me, p_friend);
end;
$$;

create or replace function public.list_best_friends()
returns table (user_id uuid, status text, incoming boolean)
language plpgsql stable security definer set search_path = public as $$
declare me uuid := auth.uid();
begin
  if me is null then raise exception 'not_signed_in'; end if;
  return query
    select case when b.requester = me then b.addressee else b.requester end,
           b.status, (b.addressee = me and b.status = 'pending')
      from public.best_friends b
     where me in (b.requester, b.addressee);
end;
$$;

-- Unfriending or blocking someone also ends being 摯友.
create or replace function public.friendships_end_best()
returns trigger language plpgsql security definer set search_path = public as $$
begin
  delete from public.best_friends
   where least(requester, addressee) = least(old.requester, old.addressee)
     and greatest(requester, addressee) = greatest(old.requester, old.addressee);
  return old;
end;
$$;
drop trigger if exists friendships_end_best on public.friendships;
create trigger friendships_end_best after delete on public.friendships
  for each row execute function public.friendships_end_best();

-- ---------------------------------------------------------------------------------------
-- Helping a 摯友 build: up to 3 buildings a day on each 摯友's island (Taiwan date), and no
-- more than 30 waiting for them. The helper's app takes the building out of its own bag
-- first and puts it back if this fails. build_contributions is in friends.sql.
-- ---------------------------------------------------------------------------------------
create or replace function public.help_build_left(p_owner uuid)
returns int language plpgsql stable security definer set search_path = public as $$
declare me uuid := auth.uid();
begin
  if me is null then raise exception 'not_signed_in'; end if;
  return greatest(0, 3 - (
    select count(*) from public.build_contributions
     where owner = p_owner and builder = me
       and (created_at at time zone 'Asia/Taipei')::date = (now() at time zone 'Asia/Taipei')::date
  ))::int;
end;
$$;

create or replace function public.help_build(p_owner uuid, p_building text, p_x int, p_y int)
returns bigint language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  new_id bigint;
begin
  if me is null then raise exception 'not_signed_in'; end if;
  if not public.are_best_friends(me, p_owner) then raise exception 'not_best_friends'; end if;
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

-- ---------------------------------------------------------------------------------------
-- Island message board: the owner and their friends write on it and read it. Up to 80
-- characters, no links, and no words from banned_words (moderation.sql); 20 messages a day
-- per writer.
-- ---------------------------------------------------------------------------------------
create table if not exists public.island_messages (
  id         bigint generated always as identity primary key,
  owner      uuid not null references auth.users (id) on delete cascade,
  author     uuid not null references auth.users (id) on delete cascade,
  body       text not null check (char_length(body) between 1 and 80),
  created_at timestamptz not null default now()
);
create index if not exists island_messages_owner on public.island_messages (owner, created_at desc);
create index if not exists island_messages_author_day on public.island_messages (author, created_at);
alter table public.island_messages enable row level security;  -- no policies: functions only

-- Contact details in a message: links, e-mail addresses, phone numbers (8+ digits), LINE IDs.
-- The app checks the same (BoardRules in domain/Neighbors.kt).
create or replace function public.message_has_contact(p text)
returns boolean language sql immutable as $$
  select p ~* '(https?://|www\.|\.com|\.tw|\.net|\.org|line\.me|t\.me|@[a-z0-9-]+\.)'
      or p ~ '([0-9][[:space:]-]?){8,}'
      or p ~* '(line[[:space:]]*(id)?[[:space:]]*[:：]|加[[:space:]]*line|賴[[:space:]]*[:：])';
$$;
drop function if exists public.message_ok(text);

create or replace function public.post_island_message(p_owner uuid, p_body text)
returns bigint language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  clean text := btrim(regexp_replace(coalesce(p_body, ''), '\s+', ' ', 'g'));
  new_id bigint;
begin
  if me is null then raise exception 'not_signed_in'; end if;
  if me <> p_owner and not public.are_friends(me, p_owner) then raise exception 'not_friends'; end if;
  if me <> p_owner and public.is_blocked(me, p_owner) then raise exception 'blocked'; end if;
  if char_length(clean) = 0 then raise exception 'empty_message'; end if;
  if char_length(clean) > 80 then raise exception 'message_too_long'; end if;
  if not public.name_ok(clean) then raise exception 'bad_words'; end if;
  if public.message_has_contact(clean) then raise exception 'has_link'; end if;
  if (select count(*) from public.island_messages
       where author = me and created_at > now() - interval '1 day') >= 20 then
    raise exception 'message_limit';
  end if;
  insert into public.island_messages (owner, author, body) values (p_owner, me, clean) returning id into new_id;
  return new_id;
end;
$$;

create or replace function public.island_messages(p_owner uuid)
returns table (id bigint, author_name text, author_username text, body text, created_at timestamptz, mine boolean)
language plpgsql stable security definer set search_path = public as $$
declare me uuid := auth.uid();
begin
  if me is null then raise exception 'not_signed_in'; end if;
  if me <> p_owner and not public.are_friends(me, p_owner) then raise exception 'not_friends'; end if;
  return query
    select m.id, public.player_name(m.author), p.username::text, m.body, m.created_at, m.author = me
      from public.island_messages m
      left join public.profiles p on p.id = m.author
     where m.owner = p_owner
       and not public.is_blocked(me, m.author)
     order by m.created_at desc
     limit 50;
end;
$$;

create or replace function public.delete_island_message(p_id bigint)
returns void language plpgsql security definer set search_path = public as $$
declare me uuid := auth.uid();
begin
  if me is null then raise exception 'not_signed_in'; end if;
  delete from public.island_messages where id = p_id and me in (owner, author);
  if not found then raise exception 'message_not_found'; end if;
end;
$$;

revoke all on function public.request_best_friend(uuid)          from public, anon;
revoke all on function public.respond_best_friend(uuid, boolean) from public, anon;
revoke all on function public.remove_best_friend(uuid)           from public, anon;
revoke all on function public.list_best_friends()                from public, anon;
revoke all on function public.help_build_left(uuid)              from public, anon;
revoke all on function public.help_build(uuid, text, int, int)   from public, anon;
revoke all on function public.post_island_message(uuid, text)    from public, anon;
revoke all on function public.island_messages(uuid)              from public, anon;
revoke all on function public.delete_island_message(bigint)      from public, anon;
grant execute on function public.request_best_friend(uuid)          to authenticated;
grant execute on function public.respond_best_friend(uuid, boolean) to authenticated;
grant execute on function public.remove_best_friend(uuid)           to authenticated;
grant execute on function public.list_best_friends()                to authenticated;
grant execute on function public.help_build_left(uuid)              to authenticated;
grant execute on function public.help_build(uuid, text, int, int)   to authenticated;
grant execute on function public.post_island_message(uuid, text)    to authenticated;
grant execute on function public.island_messages(uuid)              to authenticated;
grant execute on function public.delete_island_message(bigint)      to authenticated;
