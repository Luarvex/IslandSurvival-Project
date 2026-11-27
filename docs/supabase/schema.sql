-- 孤島求生 Island Survival · Supabase schema
-- Run the whole file once in Supabase → SQL Editor → New query → Run.
-- Safe to run again: everything uses IF NOT EXISTS / OR REPLACE / DROP ... IF EXISTS.
--
-- Sign-in methods (Google, Facebook, phone, username + password) are switched on in the
-- dashboard, not here; see docs/supabase/README.md. Every sign-in method ends up as a row in
-- auth.users, and the trigger below gives each one a profile.

create extension if not exists citext;

-- ---------------------------------------------------------------------------------------
-- updated_at helper
-- ---------------------------------------------------------------------------------------
create or replace function public.touch_updated_at()
returns trigger
language plpgsql
as $$
begin
  new.updated_at = now();
  return new;
end;
$$;

-- ---------------------------------------------------------------------------------------
-- profiles: one per account
-- ---------------------------------------------------------------------------------------
create table if not exists public.profiles (
  id            uuid primary key references auth.users (id) on delete cascade,
  -- Login name for 帳號密碼 sign-in, fixed once set. 3–20 of a–z, 0–9, _ and dots (a dot
  -- never first, last or doubled). account.sql updates existing databases to this rule.
  username      citext unique
                check (username is null or (char_length(username) between 3 and 20 and username ~ '^[a-z0-9_]+(\.[a-z0-9_]+)*$')),
  display_name  text check (display_name is null or char_length(display_name) <= 30),
  island_name   text check (island_name is null or char_length(island_name) <= 12),
  avatar_url    text,
  created_at    timestamptz not null default now(),
  updated_at    timestamptz not null default now()
);

drop trigger if exists profiles_touch on public.profiles;
create trigger profiles_touch
  before update on public.profiles
  for each row execute function public.touch_updated_at();

-- A new account (any provider) gets its profile. A username chosen at sign-up is passed in
-- the user metadata: supabase.auth.signUp({ email, password, options: { data: { username } } }).
create or replace function public.handle_new_user()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
declare
  wanted text := lower(nullif(new.raw_user_meta_data ->> 'username', ''));
begin
  insert into public.profiles (id, username, display_name, avatar_url)
  values (
    new.id,
    case when char_length(wanted) between 3 and 20 and wanted ~ '^[a-z0-9_]+(\.[a-z0-9_]+)*$'
              and not exists (select 1 from public.profiles where username = wanted)
         then wanted end,
    left(coalesce(new.raw_user_meta_data ->> 'display_name', new.raw_user_meta_data ->> 'full_name', new.raw_user_meta_data ->> 'name'), 30),
    new.raw_user_meta_data ->> 'avatar_url'
  )
  on conflict (id) do nothing;
  return new;
end;
$$;

drop trigger if exists on_auth_user_created on auth.users;
create trigger on_auth_user_created
  after insert on auth.users
  for each row execute function public.handle_new_user();

-- Is a username still free? (Callable before signing up, so it runs as definer.)
create or replace function public.username_available(name text)
returns boolean
language sql
stable
security definer
set search_path = public
as $$
  select char_length(name) between 3 and 20 and lower(name) ~ '^[a-z0-9_]+(\.[a-z0-9_]+)*$'
     and not exists (select 1 from public.profiles where username = lower(name));
$$;

grant execute on function public.username_available(text) to anon, authenticated;

-- ---------------------------------------------------------------------------------------
-- saves: the island in the cloud, one row per account
-- ---------------------------------------------------------------------------------------
-- data holds exactly what 設定 → 匯出存檔 writes (Backup.export in the app: tables + prefs),
-- so a cloud save and a save file are interchangeable. revision guards against two phones
-- overwriting each other: save_game() only writes when the caller saw the latest revision.
create table if not exists public.saves (
  user_id      uuid primary key references auth.users (id) on delete cascade,
  data         jsonb not null,
  format       int  not null default 1,
  db_version   int  not null,
  app_version  text not null,
  device_id    text,
  -- A few numbers copied out of data, for later features (friends, leaderboards).
  level        int  not null default 1,
  focus_minutes bigint not null default 0,
  island_name  text,
  revision     bigint not null default 1,
  updated_at   timestamptz not null default now()
);

-- 0.54.0: saves whose numbers can't be right are flagged (left off the leaderboard, no free gifts).
alter table public.saves add column if not exists flagged boolean not null default false;

-- The highest level a save could honestly have with [p_minutes] of focus: level XP is
-- 60·L^1.35 per level, and focus pays at most about 15 XP a minute with every bonus, plus up
-- to 200,000 XP from passes, quests and achievements. Generous on purpose: only clearly
-- impossible saves are caught.
create or replace function public.level_cap(p_minutes bigint)
returns int language plpgsql immutable as $$
declare
  budget double precision := greatest(p_minutes, 0) * 15.0 + 200000;
  lvl int := 1;
begin
  while lvl < 100 and budget >= round(60 * power(lvl, 1.35)) loop
    budget := budget - round(60 * power(lvl, 1.35));
    lvl := lvl + 1;
  end loop;
  return lvl;
end;
$$;

-- Older versions, so a bad sync can be rolled back (the last 3 per account are kept).
create table if not exists public.save_history (
  id           bigint generated always as identity primary key,
  user_id      uuid not null references auth.users (id) on delete cascade,
  revision     bigint not null,
  data         jsonb not null,
  app_version  text not null,
  created_at   timestamptz not null default now()
);
create index if not exists save_history_user on public.save_history (user_id, created_at desc);

-- Writes a save. p_expected_revision = the revision this phone last downloaded (0 for the
-- first upload). Returns the new revision; raises 'save_conflict' when another device saved
-- in between, so the app can ask which island to keep.
create or replace function public.save_game(
  p_data jsonb,
  p_expected_revision bigint,
  p_db_version int,
  p_app_version text,
  p_device_id text default null,
  p_level int default 1,
  p_focus_minutes bigint default 0,
  p_island_name text default null
)
returns bigint
language plpgsql
security definer -- players can't write saves directly (see the revokes below); it only ever touches auth.uid()'s rows
set search_path = public
as $$
declare
  uid uuid := auth.uid();
  current_rev bigint;
  prev_minutes bigint;
  prev_at timestamptz;
  suspicious boolean;
  new_rev bigint;
begin
  if uid is null then
    raise exception 'not_signed_in';
  end if;
  -- 2 MB: a Lv100 town with 961 tiles and 833 buildings is about 0.4 MB.
  if p_data is null or octet_length(p_data::text) > 2 * 1024 * 1024 then
    raise exception 'save_too_large';
  end if;
  p_app_version := left(coalesce(p_app_version, '?'), 40);
  p_device_id := left(p_device_id, 64);
  p_island_name := left(p_island_name, 12);

  select revision, focus_minutes, updated_at into current_rev, prev_minutes, prev_at
    from public.saves where user_id = uid for update;

  -- Numbers that can't be right: a level out of range or too high for the focus behind it, a
  -- first save with more than 30 days of non-stop focus, or more focus added since the last
  -- save than time has passed (with 10 hours of slack).
  suspicious := p_level not between 1 and 100 or p_focus_minutes < 0
    or p_level > public.level_cap(p_focus_minutes)
    or (current_rev is null and p_focus_minutes > 30 * 24 * 60)
    or (current_rev is not null and p_focus_minutes - prev_minutes > extract(epoch from now() - prev_at) / 60 + 600)
    -- An island far bigger than any honest one (the land leaderboard counts owned tiles).
    or jsonb_array_length(case when jsonb_typeof(p_data->'tables'->'tile') = 'array'
                               then p_data->'tables'->'tile' else '[]'::jsonb end) > 5000;

  if current_rev is null then
    if p_expected_revision <> 0 then
      raise exception 'save_conflict';
    end if;
    insert into public.saves (user_id, data, db_version, app_version, device_id, level, focus_minutes, island_name, revision, flagged)
    values (uid, p_data, p_db_version, p_app_version, p_device_id, p_level, p_focus_minutes, p_island_name, 1, suspicious);
    new_rev := 1;
  else
    if current_rev <> p_expected_revision then
      raise exception 'save_conflict';
    end if;
    insert into public.save_history (user_id, revision, data, app_version)
      select user_id, revision, data, app_version from public.saves where user_id = uid;
    new_rev := current_rev + 1;
    update public.saves
       set data = p_data, db_version = p_db_version, app_version = p_app_version,
           device_id = p_device_id, level = p_level, focus_minutes = p_focus_minutes,
           island_name = p_island_name, revision = new_rev, updated_at = now(),
           flagged = flagged or suspicious
     where user_id = uid;
    delete from public.save_history
     where user_id = uid
       and id not in (select id from public.save_history where user_id = uid order by created_at desc limit 3);
  end if;

  update public.profiles set island_name = p_island_name where id = uid;
  return new_rev;
end;
$$;

grant execute on function public.save_game(jsonb, bigint, int, text, text, int, bigint, text) to authenticated;

-- ---------------------------------------------------------------------------------------
-- purchases: real-money purchases, written only by the server after it verifies the receipt
-- ---------------------------------------------------------------------------------------
-- The app never inserts here: an Edge Function (service role) checks the Google Play token,
-- inserts the row once (purchase_token is unique) and returns what to grant. The first-purchase
-- discounts (75 折, then 8 折) count rows with status = 'granted'.
create table if not exists public.purchases (
  id             bigint generated always as identity primary key,
  user_id        uuid not null references auth.users (id) on delete cascade,
  product_id     text not null,
  price_twd      int  not null check (price_twd >= 0),
  store          text not null default 'google_play',
  purchase_token text not null unique,
  status         text not null default 'granted' check (status in ('granted', 'refunded', 'pending')),
  created_at     timestamptz not null default now()
);
create index if not exists purchases_user on public.purchases (user_id, created_at);

-- ---------------------------------------------------------------------------------------
-- Row level security: everyone sees and changes only their own rows
-- ---------------------------------------------------------------------------------------
alter table public.profiles     enable row level security;
alter table public.saves        enable row level security;
alter table public.save_history enable row level security;
alter table public.purchases    enable row level security;

drop policy if exists "own profile: read"   on public.profiles;
drop policy if exists "own profile: update" on public.profiles;
create policy "own profile: read"   on public.profiles for select to authenticated using (id = auth.uid());
create policy "own profile: update" on public.profiles for update to authenticated using (id = auth.uid()) with check (id = auth.uid());

drop policy if exists "own save: read"   on public.saves;
drop policy if exists "own save: insert" on public.saves;
drop policy if exists "own save: update" on public.saves;
drop policy if exists "own save: delete" on public.saves;
create policy "own save: read"   on public.saves for select to authenticated using (user_id = auth.uid());
create policy "own save: insert" on public.saves for insert to authenticated with check (user_id = auth.uid());
create policy "own save: update" on public.saves for update to authenticated using (user_id = auth.uid()) with check (user_id = auth.uid());
create policy "own save: delete" on public.saves for delete to authenticated using (user_id = auth.uid());

drop policy if exists "own history: read"   on public.save_history;
drop policy if exists "own history: insert" on public.save_history;
drop policy if exists "own history: delete" on public.save_history;
create policy "own history: read"   on public.save_history for select to authenticated using (user_id = auth.uid());
create policy "own history: insert" on public.save_history for insert to authenticated with check (user_id = auth.uid());
create policy "own history: delete" on public.save_history for delete to authenticated using (user_id = auth.uid());

-- Saves are written only through save_game (which checks the numbers and flags cheats): no
-- direct writes, whatever the policies above allow.
revoke insert, update, delete on public.saves        from anon, authenticated;
revoke insert, update, delete on public.save_history from anon, authenticated;

-- Purchases: read your own; no insert/update/delete policy, so only the service role writes.
drop policy if exists "own purchases: read" on public.purchases;
create policy "own purchases: read" on public.purchases for select to authenticated using (user_id = auth.uid());

-- The first-purchase discount for the signed-in player: 75, 80 or 100 (percent of the price).
create or replace function public.purchase_discount_percent()
returns int
language sql
stable
security invoker
set search_path = public
as $$
  select case (select count(*) from public.purchases where user_id = auth.uid() and status = 'granted')
           when 0 then 75
           when 1 then 80
           else 100
         end;
$$;

grant execute on function public.purchase_discount_percent() to authenticated;
