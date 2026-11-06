-- 孤島求生 · 推薦碼
-- Run once in Supabase → SQL Editor → New query → Run (after schema.sql, roles.sql, account.sql).
-- Safe to run again.
--
-- Each account can set its own code. A new account can enter someone's code once, only while
-- registering (the app sends it right after sign-up; the server takes it within an hour).
-- The one who shared the code earns 100 diamonds at 2 qualified sign-ups, then 75 for each one
-- after that, up to 20. The server counts and remembers what has been handed out, so the app only
-- ever claims the difference.
--
-- Against farming: a sign-up only qualifies once its island reaches Lv5 (its cloud save says
-- so), each phone counts once per code, and a phone the code's owner has used never counts
-- (inviting yourself from a second account). Phones are known by a hash the app sends, never
-- the raw id.

alter table public.profiles add column if not exists referral_code citext unique
  check (referral_code is null or referral_code ~ '^[a-z0-9_]{4,16}$');
alter table public.profiles add column if not exists referral_claimed int not null default 0;
-- Players can't edit these two directly (the column grants in roles.sql/account.sql leave them
-- out); only the functions below change them.

create table if not exists public.referrals (
  referee      uuid primary key references auth.users (id) on delete cascade,
  referrer     uuid not null references auth.users (id) on delete cascade,
  device_hash  text,
  created_at   timestamptz not null default now(),
  check (referee <> referrer)
);
alter table public.referrals add column if not exists device_hash text;
create index if not exists referrals_referrer on public.referrals (referrer);
alter table public.referrals enable row level security;
revoke all on public.referrals from anon, authenticated;

-- Phones each account has used (hashes), for telling a friend from a second account.
create table if not exists public.user_devices (
  user_id      uuid not null references auth.users (id) on delete cascade,
  device_hash  text not null check (char_length(device_hash) between 16 and 128),
  seen_at      timestamptz not null default now(),
  primary key (user_id, device_hash)
);
alter table public.user_devices enable row level security;
revoke all on public.user_devices from anon, authenticated;

-- Older versions of the functions (other arguments) go first.
drop function if exists public.set_referral_code(text);
drop function if exists public.redeem_referral(text);
drop function if exists public.referral_status();
drop function if exists public.claim_referral_rewards();

create or replace function public.note_device(p_user uuid, p_device text)
returns void
language sql
security definer
set search_path = public
as $$
  insert into public.user_devices (user_id, device_hash)
  select p_user, p_device
   where p_user is not null and char_length(coalesce(p_device, '')) between 16 and 128
  on conflict (user_id, device_hash) do update set seen_at = now();
$$;
revoke all on function public.note_device(uuid, text) from public, anon, authenticated;

-- Diamonds earned for [n] qualified sign-ups: 100 at the second, then 75 each, counting at most 20.
create or replace function public.referral_reward(n int)
returns int
language sql
immutable
as $$
  select case when least(n, 20) >= 2 then 100 + (least(n, 20) - 2) * 75 else 0 end;
$$;

-- Qualified sign-ups for [p_user]'s code: Lv5 or more, one per phone, never the owner's phones.
create or replace function public.referral_qualified(p_user uuid)
returns int
language sql
stable
security definer
set search_path = public
as $$
  select count(distinct r.device_hash)::int
    from public.referrals r
    join public.saves s on s.user_id = r.referee
   where r.referrer = p_user
     and r.device_hash is not null
     and s.level >= 5
     and r.device_hash not in (select d.device_hash from public.user_devices d where d.user_id = p_user);
$$;
revoke all on function public.referral_qualified(uuid) from public, anon, authenticated;

-- Set or change your own code.
create or replace function public.set_referral_code(p_code text, p_device text default null)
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
  perform public.note_device(uid, p_device);
  update public.profiles set referral_code = code where id = uid;
end;
$$;
grant execute on function public.set_referral_code(text, text) to authenticated;

-- A new account enters the code it was invited with: once, right after signing up (within an hour).
create or replace function public.redeem_referral(p_code text, p_device text)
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
  if char_length(coalesce(p_device, '')) not between 16 and 128 then raise exception 'no_device'; end if;
  if exists (select 1 from public.referrals where referee = uid) then raise exception 'already_redeemed'; end if;
  select id into inviter from public.profiles where referral_code = lower(trim(coalesce(p_code, '')));
  if inviter is null then raise exception 'no_such_code'; end if;
  if inviter = uid then raise exception 'own_code'; end if;
  if exists (select 1 from public.user_devices where user_id = inviter and device_hash = p_device) then
    raise exception 'own_device';
  end if;
  if exists (select 1 from public.referrals where referrer = inviter and device_hash = p_device) then
    raise exception 'device_used';
  end if;
  select created_at into joined from auth.users where id = uid;
  if joined is not null and joined < now() - interval '1 hour' then raise exception 'too_late'; end if;
  perform public.note_device(uid, p_device);
  insert into public.referrals (referee, referrer, device_hash) values (uid, inviter, p_device);
end;
$$;
grant execute on function public.redeem_referral(text, text) to authenticated;

-- Your code, sign-ups with it (all, and qualified), what that has earned and what was handed out.
create or replace function public.referral_status(p_device text default null)
returns json
language plpgsql
security definer
set search_path = public
as $$
declare
  uid uuid := auth.uid();
  result json;
begin
  if uid is null then return null; end if;
  perform public.note_device(uid, p_device);
  select json_build_object(
    'code', p.referral_code,
    'count', (select count(*) from public.referrals r where r.referrer = p.id),
    'qualified', public.referral_qualified(p.id),
    'earned', public.referral_reward(public.referral_qualified(p.id)),
    'claimed', p.referral_claimed,
    'redeemed', exists (select 1 from public.referrals r where r.referee = p.id)
  ) into result
  from public.profiles p
  where p.id = uid;
  return result;
end;
$$;
grant execute on function public.referral_status(text) to authenticated;

-- Hands out what was earned and not yet handed out; returns those diamonds (0 when none).
create or replace function public.claim_referral_rewards(p_device text default null)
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
  perform public.note_device(uid, p_device);
  select referral_claimed into claimed from public.profiles where id = uid for update;
  earned := public.referral_reward(public.referral_qualified(uid));
  if earned <= coalesce(claimed, 0) then return 0; end if;
  update public.profiles set referral_claimed = earned where id = uid;
  return earned - coalesce(claimed, 0);
end;
$$;
grant execute on function public.claim_referral_rewards(text) to authenticated;
