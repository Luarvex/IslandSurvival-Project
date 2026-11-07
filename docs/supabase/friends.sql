-- =====================================================================================
-- 孤島求生：好友（加好友、參觀島嶼、贈送物資、邀請共建）
-- Run after schema.sql, in Supabase → SQL Editor. Safe to run again.
-- =====================================================================================
-- Everything goes through security-definer functions; the tables themselves are readable
-- only by the people in them and never writable directly from the app.

-- ---------------------------------------------------------------------------------------
-- friendships: one row per pair. pending until the addressee accepts.
-- ---------------------------------------------------------------------------------------
create table if not exists public.friendships (
  id          bigint generated always as identity primary key,
  requester   uuid not null references auth.users (id) on delete cascade,
  addressee   uuid not null references auth.users (id) on delete cascade,
  status      text not null default 'pending' check (status in ('pending', 'accepted')),
  created_at  timestamptz not null default now(),
  accepted_at timestamptz,
  check (requester <> addressee)
);
create unique index if not exists friendships_pair
  on public.friendships (least(requester, addressee), greatest(requester, addressee));
create index if not exists friendships_addressee on public.friendships (addressee);

-- build_invites: owner lets guest place buildings on the owner's island.
create table if not exists public.build_invites (
  owner      uuid not null references auth.users (id) on delete cascade,
  guest      uuid not null references auth.users (id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (owner, guest)
);

-- gifts, claimed by the recipient's app (which then adds them to the save):
--   free, one a day per sender: coins, diamonds, or a pack (5 random things from the sender's bag)
--   paid, no daily limit:       membership (島主月卡 30 天) or pass (豪華通行證), with the purchase token
-- ('item' is the old one-item gift; kept so earlier rows still read.)
create table if not exists public.gifts (
  id         bigint generated always as identity primary key,
  sender     uuid not null references auth.users (id) on delete cascade,
  recipient  uuid not null references auth.users (id) on delete cascade,
  kind       text not null,
  item       text check (item is null or item ~ '^[A-Z0-9_]{1,40}$'),
  amount     int  not null check (amount between 1 and 1000),
  created_at timestamptz not null default now(),
  claimed_at timestamptz
);
-- 0.54.0: saves whose numbers can't be right are flagged (left off the leaderboard, no free gifts).
alter table public.saves add column if not exists flagged boolean not null default false;
-- 0.55.0: once real Google Play Billing is on, paid gifts need a purchase the server verified
-- (verify-purchase Edge Function → public.purchases). Switch on with:
--   update public.app_settings set value = 'on' where key = 'verify_purchases';
create table if not exists public.app_settings (key text primary key, value text not null);
alter table public.app_settings enable row level security;
insert into public.app_settings (key, value) values ('verify_purchases', 'off') on conflict (key) do nothing;

-- 0.52.0: more kinds, the pack's contents and the purchase token (safe to run again).
alter table public.gifts add column if not exists items jsonb;
alter table public.gifts add column if not exists token text;
alter table public.gifts drop constraint if exists gifts_kind_check;
alter table public.gifts add constraint gifts_kind_check
  check (kind in ('coins', 'diamonds', 'pack', 'membership', 'pass', 'item'));
create index if not exists gifts_recipient on public.gifts (recipient) where claimed_at is null;
create index if not exists gifts_sender_day on public.gifts (sender, created_at);
create unique index if not exists gifts_token on public.gifts (token) where token is not null;

-- build_contributions: a building a guest placed on the owner's island; the owner's app
-- applies it (or puts it in the bag when the tile is taken) and marks it applied.
create table if not exists public.build_contributions (
  id         bigint generated always as identity primary key,
  owner      uuid not null references auth.users (id) on delete cascade,
  builder    uuid not null references auth.users (id) on delete cascade,
  building   text not null check (building ~ '^[A-Z0-9_]{1,40}$'),
  x          int  not null check (x between -500 and 500),
  y          int  not null check (y between -500 and 500),
  created_at timestamptz not null default now(),
  applied_at timestamptz
);
create index if not exists contributions_owner on public.build_contributions (owner) where applied_at is null;

alter table public.friendships         enable row level security;
alter table public.build_invites       enable row level security;
alter table public.gifts               enable row level security;
alter table public.build_contributions enable row level security;

drop policy if exists "friendships: mine" on public.friendships;
create policy "friendships: mine" on public.friendships for select to authenticated
  using (auth.uid() in (requester, addressee));
drop policy if exists "invites: mine" on public.build_invites;
create policy "invites: mine" on public.build_invites for select to authenticated
  using (auth.uid() in (owner, guest));
drop policy if exists "gifts: mine" on public.gifts;
create policy "gifts: mine" on public.gifts for select to authenticated
  using (auth.uid() in (sender, recipient));
drop policy if exists "contributions: mine" on public.build_contributions;
create policy "contributions: mine" on public.build_contributions for select to authenticated
  using (auth.uid() in (owner, builder));

-- ---------------------------------------------------------------------------------------
-- Helpers
-- ---------------------------------------------------------------------------------------
create or replace function public.are_friends(a uuid, b uuid)
returns boolean language sql stable security definer set search_path = public as $$
  select exists (
    select 1 from public.friendships
     where status = 'accepted'
       and least(requester, addressee) = least(a, b)
       and greatest(requester, addressee) = greatest(a, b)
  );
$$;
revoke all on function public.are_friends(uuid, uuid) from public;

create or replace function public.player_name(p uuid)
returns text language sql stable security definer set search_path = public as $$
  select coalesce(nullif(display_name, ''), username::text, '島主') from public.profiles where id = p;
$$;
revoke all on function public.player_name(uuid) from public;

-- ---------------------------------------------------------------------------------------
-- Friend requests
-- ---------------------------------------------------------------------------------------
-- Returns 'requested', 'accepted' (they had already asked you) or 'already'.
create or replace function public.send_friend_request(p_username text)
returns text language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  them uuid;
  row public.friendships;
begin
  if me is null then raise exception 'not_signed_in'; end if;
  select id into them from public.profiles where username = lower(trim(p_username));
  if them is null then raise exception 'user_not_found'; end if;
  if them = me then raise exception 'cannot_add_self'; end if;
  select * into row from public.friendships
   where least(requester, addressee) = least(me, them) and greatest(requester, addressee) = greatest(me, them);
  if row.id is null then
    if (select count(*) from public.friendships where me in (requester, addressee)) >= 200 then
      raise exception 'too_many_friends';
    end if;
    insert into public.friendships (requester, addressee) values (me, them);
    return 'requested';
  elsif row.status = 'accepted' then
    return 'already';
  elsif row.addressee = me then
    update public.friendships set status = 'accepted', accepted_at = now() where id = row.id;
    return 'accepted';
  else
    return 'already';
  end if;
end;
$$;

-- Accept or decline a request someone sent you.
create or replace function public.respond_friend_request(p_from uuid, p_accept boolean)
returns void language plpgsql security definer set search_path = public as $$
declare me uuid := auth.uid();
begin
  if me is null then raise exception 'not_signed_in'; end if;
  if p_accept then
    update public.friendships set status = 'accepted', accepted_at = now()
     where requester = p_from and addressee = me and status = 'pending';
    if not found then raise exception 'request_not_found'; end if;
  else
    delete from public.friendships where requester = p_from and addressee = me and status = 'pending';
  end if;
end;
$$;

-- Unfriend (or withdraw a request); also ends build invites both ways.
create or replace function public.remove_friend(p_friend uuid)
returns void language plpgsql security definer set search_path = public as $$
declare me uuid := auth.uid();
begin
  if me is null then raise exception 'not_signed_in'; end if;
  delete from public.friendships
   where least(requester, addressee) = least(me, p_friend) and greatest(requester, addressee) = greatest(me, p_friend);
  delete from public.build_invites where (owner = me and guest = p_friend) or (owner = p_friend and guest = me);
end;
$$;

-- Friends and requests, with what each side may do.
create or replace function public.list_friends()
returns table (
  user_id uuid, username text, name text, island_name text, level int,
  status text, incoming boolean, i_can_build boolean, they_can_build boolean, save_updated_at timestamptz
)
language plpgsql stable security definer set search_path = public as $$
declare me uuid := auth.uid();
begin
  if me is null then raise exception 'not_signed_in'; end if;
  return query
    select other.id, other.username::text, public.player_name(other.id), coalesce(s.island_name, other.island_name),
           coalesce(s.level, 1), f.status, (f.addressee = me and f.status = 'pending'),
           exists (select 1 from public.build_invites bi where bi.owner = other.id and bi.guest = me),
           exists (select 1 from public.build_invites bi where bi.owner = me and bi.guest = other.id),
           s.updated_at
      from public.friendships f
      join public.profiles other on other.id = case when f.requester = me then f.addressee else f.requester end
      left join public.saves s on s.user_id = other.id
     where me in (f.requester, f.addressee)
     order by f.status desc, public.player_name(other.id);
end;
$$;

-- ---------------------------------------------------------------------------------------
-- Visiting: a friend's island as of their last cloud save (land and buildings only)
-- ---------------------------------------------------------------------------------------
create or replace function public.visit_island(p_friend uuid)
returns jsonb language plpgsql stable security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  result jsonb;
begin
  if me is null then raise exception 'not_signed_in'; end if;
  if not public.are_friends(me, p_friend) then raise exception 'not_friends'; end if;
  select jsonb_build_object(
           'name', public.player_name(p_friend),
           'island_name', s.island_name,
           'level', s.level,
           'updated_at', s.updated_at,
           'tile', coalesce(s.data -> 'tables' -> 'tile', '[]'::jsonb),
           'building', coalesce(s.data -> 'tables' -> 'building', '[]'::jsonb),
           'can_build', exists (select 1 from public.build_invites bi where bi.owner = p_friend and bi.guest = me)
         )
    into result
    from public.saves s where s.user_id = p_friend;
  if result is null then raise exception 'no_cloud_save'; end if;
  return result;
end;
$$;

-- ---------------------------------------------------------------------------------------
-- Gifts: one free gift a day per sender (Taiwan date): coins ≤ 1,000, diamonds ≤ 100, or a
-- pack of exactly 5 things; only from accounts 3+ days old with an island of Lv5+. Paid gifts (membership, pass) have no limit; each purchase token
-- can be sent once.
-- ---------------------------------------------------------------------------------------
drop function if exists public.send_gift(uuid, text, text, int);
create or replace function public.send_gift(p_to uuid, p_kind text, p_amount int, p_items jsonb, p_token text)
returns bigint language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  new_id bigint;
  total int;
  today date := (now() at time zone 'Asia/Taipei')::date;
begin
  if me is null then raise exception 'not_signed_in'; end if;
  if not public.are_friends(me, p_to) then raise exception 'not_friends'; end if;
  if p_kind in ('coins', 'diamonds', 'pack') then
    if p_kind = 'coins' and p_amount not between 1 and 1000 then raise exception 'bad_amount'; end if;
    if p_kind = 'diamonds' and p_amount not between 1 and 100 then raise exception 'bad_amount'; end if;
    if p_kind = 'pack' then
      if p_items is null or jsonb_typeof(p_items) <> 'array' or jsonb_array_length(p_items) not between 1 and 5 then
        raise exception 'bad_amount';
      end if;
      if exists (
        select 1 from jsonb_array_elements(p_items) e
         where coalesce(e->>'item', '') !~ '^[A-Z0-9_]{1,40}$'
            or jsonb_typeof(e->'n') <> 'number' or (e->>'n')::int not between 1 and 5
      ) then raise exception 'bad_amount'; end if;
      select sum((e->>'n')::int) into total from jsonb_array_elements(p_items) e;
      if total <> 5 then raise exception 'bad_amount'; end if;
      p_amount := 5;
    else
      p_items := null;
    end if;
    p_token := null;
    -- Free gifts need an account at least 3 days old with an island of Lv5 or more, so new
    -- throwaway accounts can't farm them; flagged saves (schema.sql) can't send them at all.
    if exists (select 1 from public.saves s where s.user_id = me and s.flagged) then
      raise exception 'gift_blocked';
    end if;
    if coalesce((select pr.created_at from public.profiles pr where pr.id = me), now()) > now() - interval '3 days'
       or coalesce((select s.level from public.saves s where s.user_id = me), 1) < 5 then
      raise exception 'gift_too_new';
    end if;
    -- One free gift a day; the lock keeps two at once from both getting through.
    perform pg_advisory_xact_lock(hashtext('gift:' || me::text));
    if exists (
      select 1 from public.gifts
       where sender = me and kind in ('coins', 'diamonds', 'pack', 'item')
         and (created_at at time zone 'Asia/Taipei')::date = today
    ) then raise exception 'gift_limit'; end if;
  elsif p_kind in ('membership', 'pass') then
    if p_token is null or length(p_token) not between 1 and 200 then raise exception 'bad_amount'; end if;
    if exists (select 1 from public.gifts where token = p_token) then raise exception 'gift_sent'; end if;
    if coalesce((select value from public.app_settings where key = 'verify_purchases'), 'off') = 'on'
       and not exists (
         select 1 from public.purchases
          where purchase_token = p_token and user_id = me and status = 'granted'
            and (product_id = 'gift_' || p_kind or product_id like 'gift_' || p_kind || '_off%')
       ) then
      raise exception 'purchase_unverified';
    end if;
    p_amount := 1;
    p_items := null;
  else
    raise exception 'bad_kind';
  end if;
  insert into public.gifts (sender, recipient, kind, amount, items, token)
  values (me, p_to, p_kind, p_amount, p_items, p_token)
  returning id into new_id;
  return new_id;
end;
$$;

-- Whether the caller's free gift for today is still unsent (paid gifts don't count).
create or replace function public.free_gift_left()
returns boolean language sql stable security definer set search_path = public as $$
  select not exists (
    select 1 from public.gifts
     where sender = auth.uid() and kind in ('coins', 'diamonds', 'pack', 'item')
       and (created_at at time zone 'Asia/Taipei')::date = (now() at time zone 'Asia/Taipei')::date
  );
$$;

-- The caller's unclaimed gifts, marked claimed in the same step (so each is paid once).
drop function if exists public.claim_gifts();
create or replace function public.claim_gifts()
returns table (id bigint, sender_name text, kind text, item text, amount int, items jsonb)
language plpgsql security definer set search_path = public as $$
declare me uuid := auth.uid();
begin
  if me is null then raise exception 'not_signed_in'; end if;
  return query
    with taken as (
      update public.gifts g set claimed_at = now()
       where g.recipient = me and g.claimed_at is null
      returning g.id, g.sender, g.kind, g.item, g.amount, g.items
    )
    select t.id, public.player_name(t.sender), t.kind, t.item, t.amount, t.items from taken t order by t.id;
end;
$$;

-- ---------------------------------------------------------------------------------------
-- Building together: closed in 0.52.0 (friends can only look at each other's islands).
-- New invites and buildings are no longer taken; buildings placed before still reach their
-- owner through claim_contributions().
-- ---------------------------------------------------------------------------------------
drop function if exists public.set_build_invite(uuid, boolean);
drop function if exists public.contribute_building(uuid, text, int, int);
delete from public.build_invites;

-- What friends built on the caller's island since last time, marked applied in the same step.
create or replace function public.claim_contributions()
returns table (id bigint, builder_name text, building text, x int, y int)
language plpgsql security definer set search_path = public as $$
declare me uuid := auth.uid();
begin
  if me is null then raise exception 'not_signed_in'; end if;
  return query
    with taken as (
      update public.build_contributions c set applied_at = now()
       where c.owner = me and c.applied_at is null
      returning c.id, c.builder, c.building, c.x, c.y
    )
    select t.id, public.player_name(t.builder), t.building, t.x, t.y from taken t order by t.id;
end;
$$;

grant execute on function public.send_friend_request(text)              to authenticated;
grant execute on function public.respond_friend_request(uuid, boolean)  to authenticated;
grant execute on function public.remove_friend(uuid)                    to authenticated;
grant execute on function public.list_friends()                         to authenticated;
grant execute on function public.visit_island(uuid)                     to authenticated;
grant execute on function public.send_gift(uuid, text, int, jsonb, text) to authenticated;
grant execute on function public.free_gift_left()                       to authenticated;
grant execute on function public.claim_gifts()                          to authenticated;
grant execute on function public.claim_contributions()                  to authenticated;
