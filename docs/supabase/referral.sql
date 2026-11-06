-- 孤島求生 · 推薦碼與玩家 ID（0.49.0 起只用 Google 登入）
-- Run once in Supabase → SQL Editor → New query → Run (after schema.sql, roles.sql, account.sql,
-- friends.sql). Safe to run again, also over the 0.48.0 version of this file.
--
-- 玩家 ID: Google accounts have no username, so each player sets one once (friends search for it);
-- it can't be changed afterwards.
--
-- 推薦碼: each account can set its own code. A new account can enter someone's code once, only
-- when it is created (the app sends it right after the first Google sign-in; the server takes it
-- within an hour of the account's creation). Each Google account counts once. The one who shared
-- the code earns 100 diamonds when 2 accounts have signed up with it, then 75 for each one after,
-- with no upper limit. The server counts and remembers what has been handed out, so the app only
-- ever claims the difference.

-- ---------------------------------------------------------------------------------------
-- 玩家 ID
-- ---------------------------------------------------------------------------------------
create or replace function public.set_username(p_name text)
returns void
language plpgsql
security definer
set search_path = public
as $$
declare
  uid uuid := auth.uid();
  name text := lower(trim(coalesce(p_name, '')));
begin
  if uid is null then raise exception 'not_signed_in'; end if;
  if exists (select 1 from public.profiles where id = uid and username is not null) then
    raise exception 'username_set';
  end if;
  if not (char_length(name) between 3 and 20 and name ~ '^[a-z0-9_]+(\.[a-z0-9_]+)*$') then
    raise exception 'invalid_username';
  end if;
  if exists (select 1 from public.profiles where username = name) then raise exception 'username_taken'; end if;
  update public.profiles set username = name where id = uid;
end;
$$;
grant execute on function public.set_username(text) to authenticated;

-- Your own 玩家 ID and role in one read.
create or replace function public.my_profile()
returns json
language sql
stable
security definer
set search_path = public
as $$
  select json_build_object('username', username, 'role', role) from public.profiles where id = auth.uid();
$$;
grant execute on function public.my_profile() to authenticated;

-- ---------------------------------------------------------------------------------------
-- 推薦碼
-- ---------------------------------------------------------------------------------------
alter table public.profiles add column if not exists referral_code citext unique
  check (referral_code is null or referral_code ~ '^[a-z0-9_]{4,16}$');
alter table public.profiles add column if not exists referral_claimed int not null default 0;
-- Players can't edit these directly (the column grants in roles.sql/account.sql leave them out).

create table if not exists public.referrals (
  referee     uuid primary key references auth.users (id) on delete cascade,
  referrer    uuid not null references auth.users (id) on delete cascade,
  created_at  timestamptz not null default now(),
  check (referee <> referrer)
);
create index if not exists referrals_referrer on public.referrals (referrer);
alter table public.referrals enable row level security;
revoke all on public.referrals from anon, authenticated;

-- What the 0.48.0 version added and this one no longer uses.
alter table public.referrals drop column if exists device_hash;
drop function if exists public.set_referral_code(text, text);
drop function if exists public.redeem_referral(text, text);
drop function if exists public.referral_status(text);
drop function if exists public.claim_referral_rewards(text);
drop function if exists public.referral_qualified(uuid);
drop function if exists public.note_device(uuid, text);
drop table if exists public.user_devices;

-- Diamonds earned for [n] sign-ups: 100 at the second, then 75 each, no limit.
create or replace function public.referral_reward(n int)
returns int
language sql
immutable
as $$
  select case when n >= 2 then 100 + (n - 2) * 75 else 0 end;
$$;

create or replace function public.set_referral_code(p_code text)
returns void
language plpgsql
security definer
set search_path = public
as $$
declare
  uid uuid := auth.uid();
  code text := lower(trim(coalesce(p_code, '')));
begin
  if uid is null then raise exception 'not_signed_in'; end if;
  if code !~ '^[a-z0-9_]{4,16}$' then raise exception 'invalid_code'; end if;
  if exists (select 1 from public.profiles where referral_code = code and id <> uid) then
    raise exception 'code_taken';
  end if;
  update public.profiles set referral_code = code where id = uid;
end;
$$;
grant execute on function public.set_referral_code(text) to authenticated;

-- A new account enters the code it was invited with: once, right when it is created.
create or replace function public.redeem_referral(p_code text)
returns void
language plpgsql
security definer
set search_path = public
as $$
declare
  uid uuid := auth.uid();
  inviter uuid;
  joined timestamptz;
begin
  if uid is null then raise exception 'not_signed_in'; end if;
  if exists (select 1 from public.referrals where referee = uid) then raise exception 'already_redeemed'; end if;
  select id into inviter from public.profiles where referral_code = lower(trim(coalesce(p_code, '')));
  if inviter is null then raise exception 'no_such_code'; end if;
  if inviter = uid then raise exception 'own_code'; end if;
  select created_at into joined from auth.users where id = uid;
  if joined is not null and joined < now() - interval '1 hour' then raise exception 'too_late'; end if;
  insert into public.referrals (referee, referrer) values (uid, inviter);
end;
$$;
grant execute on function public.redeem_referral(text) to authenticated;

create or replace function public.referral_status()
returns json
language sql
stable
security definer
set search_path = public
as $$
  select json_build_object(
    'code', p.referral_code,
    'count', (select count(*) from public.referrals r where r.referrer = p.id),
    'earned', public.referral_reward((select count(*)::int from public.referrals r where r.referrer = p.id)),
    'claimed', p.referral_claimed,
    'redeemed', exists (select 1 from public.referrals r where r.referee = p.id)
  )
  from public.profiles p
  where p.id = auth.uid();
$$;
grant execute on function public.referral_status() to authenticated;

create or replace function public.claim_referral_rewards()
returns int
language plpgsql
security definer
set search_path = public
as $$
declare
  uid uuid := auth.uid();
  earned int;
  claimed int;
begin
  if uid is null then raise exception 'not_signed_in'; end if;
  select referral_claimed into claimed from public.profiles where id = uid for update;
  earned := public.referral_reward((select count(*)::int from public.referrals where referrer = uid));
  if earned <= coalesce(claimed, 0) then return 0; end if;
  update public.profiles set referral_claimed = earned where id = uid;
  return earned - coalesce(claimed, 0);
end;
$$;
grant execute on function public.claim_referral_rewards() to authenticated;
