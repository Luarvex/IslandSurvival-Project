-- 孤島求生 · 帳號：帳號可以有點、註冊後不能改帳號、安全提問（忘記密碼）
-- Run once in Supabase → SQL Editor → New query → Run (after schema.sql and roles.sql).
-- Safe to run again.

create schema if not exists extensions;
create extension if not exists pgcrypto with schema extensions;

-- ---------------------------------------------------------------------------------------
-- Usernames: 3–20 of a–z, 0–9, _ and dots; a dot never first, last or next to another
-- ---------------------------------------------------------------------------------------
alter table public.profiles drop constraint if exists profiles_username_check;
alter table public.profiles add constraint profiles_username_check check (
  username is null
  or (char_length(username) between 3 and 20 and username ~ '^[a-z0-9_]+(\.[a-z0-9_]+)*$')
);

create or replace function public.valid_username(name text)
returns boolean
language sql
immutable
as $$
  select name is not null
     and char_length(name) between 3 and 20
     and name ~ '^[a-z0-9_]+(\.[a-z0-9_]+)*$';
$$;

-- New accounts: the username and nickname come from the sign-up.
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
    case when public.valid_username(wanted)
              and not exists (select 1 from public.profiles where username = wanted)
         then wanted end,
    left(coalesce(new.raw_user_meta_data ->> 'display_name',
                  new.raw_user_meta_data ->> 'full_name',
                  new.raw_user_meta_data ->> 'name'), 30),
    new.raw_user_meta_data ->> 'avatar_url'
  )
  on conflict (id) do nothing;
  return new;
end;
$$;

create or replace function public.username_available(name text)
returns boolean
language sql
stable
security definer
set search_path = public
as $$
  select public.valid_username(lower(name))
     and not exists (select 1 from public.profiles where username = lower(name));
$$;

grant execute on function public.username_available(text) to anon, authenticated;

-- The username can't be changed after sign-up: players may only edit these columns.
revoke update on public.profiles from anon, authenticated;
grant update (display_name, island_name, avatar_url) on public.profiles to authenticated;

-- ---------------------------------------------------------------------------------------
-- Security question for 忘記密碼 (username accounts). Only a hash of the answer is kept.
-- ---------------------------------------------------------------------------------------
create table if not exists public.account_recovery (
  user_id       uuid primary key references auth.users (id) on delete cascade,
  question      text not null check (char_length(question) between 1 and 60),
  answer_hash   text not null,
  failed        int  not null default 0,
  locked_until  timestamptz,
  updated_at    timestamptz not null default now()
);
-- No policies: nobody reads or writes it directly, only through the functions below.
alter table public.account_recovery enable row level security;
revoke all on public.account_recovery from anon, authenticated;
-- Wrong answers in a row since the last right one (reset_password locks longer and longer).
alter table public.account_recovery add column if not exists total_failed int not null default 0;

create or replace function public.normalize_answer(a text)
returns text
language sql
immutable
as $$
  select regexp_replace(lower(trim(coalesce(a, ''))), '\s+', ' ', 'g');
$$;

-- Signed in: set or replace your own question and answer.
create or replace function public.set_recovery(p_question text, p_answer text)
returns void
language plpgsql
security definer
set search_path = public, extensions
as $$
declare
  uid uuid := auth.uid();
  ans text := public.normalize_answer(p_answer);
begin
  if uid is null then raise exception 'not_signed_in'; end if;
  if char_length(ans) < 2 then raise exception 'answer_too_short'; end if;
  insert into public.account_recovery (user_id, question, answer_hash)
  values (uid, left(p_question, 60), crypt(ans, gen_salt('bf')))
  on conflict (user_id) do update
    set question = excluded.question, answer_hash = excluded.answer_hash,
        failed = 0, total_failed = 0, locked_until = null, updated_at = now();
end;
$$;

grant execute on function public.set_recovery(text, text) to authenticated;

-- Before signing in: the question of an account (null when it has none).
create or replace function public.recovery_question(p_username text)
returns text
language sql
stable
security definer
set search_path = public
as $$
  select r.question
    from public.profiles p
    join public.account_recovery r on r.user_id = p.id
   where p.username = lower(trim(p_username));
$$;

grant execute on function public.recovery_question(text) to anon, authenticated;

-- 忘記密碼: the right answer sets a new password. Wrong answers lock it for longer and longer
-- (2026-11-12): every 5th wrong answer in a row locks it, for 15 minutes, then 1 hour, 1 day,
-- and 7 days from the 20th on. Only the right answer resets the count. Returns 'ok', or
-- 'wrong_answer' / 'recovery_locked' (returned, not raised, so the count is kept); other
-- problems raise.
drop function if exists public.reset_password(text, text, text);
create or replace function public.reset_password(p_username text, p_answer text, p_new_password text)
returns text
language plpgsql
security definer
set search_path = public, extensions
as $$
declare
  uid uuid;
  rec public.account_recovery%rowtype;
  total int;
  lock_for interval;
begin
  select id into uid from public.profiles where username = lower(trim(p_username));
  if uid is null then raise exception 'no_such_user'; end if;
  select * into rec from public.account_recovery where user_id = uid for update;
  if not found then raise exception 'no_recovery'; end if;
  if rec.locked_until is not null and rec.locked_until > now() then raise exception 'recovery_locked'; end if;
  if char_length(coalesce(p_new_password, '')) < 8
     or p_new_password !~ '[A-Za-z]' or p_new_password !~ '[0-9]' then
    raise exception 'weak_password';
  end if;
  if crypt(public.normalize_answer(p_answer), rec.answer_hash) <> rec.answer_hash then
    total := rec.total_failed + 1;
    lock_for := case
      when total % 5 <> 0 then null
      when total >= 20 then interval '7 days'
      when total >= 15 then interval '1 day'
      when total >= 10 then interval '1 hour'
      else interval '15 minutes'
    end;
    update public.account_recovery
       set total_failed = total,
           failed = total % 5,
           locked_until = case when lock_for is null then null else now() + lock_for end
     where user_id = uid;
    return case when lock_for is null then 'wrong_answer' else 'recovery_locked' end;
  end if;
  update auth.users set encrypted_password = crypt(p_new_password, gen_salt('bf')), updated_at = now() where id = uid;
  update public.account_recovery set failed = 0, total_failed = 0, locked_until = null where user_id = uid;
  -- Sign out the old sessions (newer Supabase versions keep them in auth.sessions).
  begin
    execute 'delete from auth.sessions where user_id = $1' using uid;
  exception when undefined_table then null;
  end;
  return 'ok';
end;
$$;

grant execute on function public.reset_password(text, text, text) to anon, authenticated;
