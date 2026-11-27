-- 孤島求生 · 問題回報、建議回饋，與管理員在 App 裡看回饋和閃退紀錄（0.60.13）
-- Run after schema.sql, roles.sql and crash_reports.sql (Supabase → SQL Editor). Safe to run again.
--
--   send_feedback(...)               any player, signed in or not, sends a 問題回報 ('bug') or a
--                                    建議回饋 ('idea'); a bug report may carry the last crash
--   admin_feedback(kind, with_done)  admins read them (newest first)
--   admin_set_feedback_done(id, b)   admins mark one 已處理 (or back)
--   admin_crashes()                  admins read the anonymous crash reports, the same crash
--                                    grouped together (crash_reports.sql)

create table if not exists public.feedback (
  id          bigint generated always as identity primary key,
  kind        text not null check (kind in ('bug', 'idea')),
  body        text not null check (char_length(body) between 1 and 2000),
  -- The account, when the player was signed in (goes with the account when it is deleted).
  user_id     uuid references auth.users (id) on delete cascade,
  install_id  text not null check (char_length(install_id) between 1 and 64),
  app_version text not null check (char_length(app_version) <= 40),
  android     int  not null,
  device      text not null check (char_length(device) <= 120),
  crash       text check (crash is null or char_length(crash) <= 16000),
  done        boolean not null default false,
  created_at  timestamptz not null default now()
);

-- An older table made some other way (2026-11-12: the live one lacked android and done, so the
-- admin page failed with "column f.android does not exist"). "create table if not exists" skips
-- a table that is already there, so these add whatever is missing; nothing that exists changes.
alter table public.feedback add column if not exists kind        text not null default 'bug';
alter table public.feedback add column if not exists body        text not null default '';
alter table public.feedback add column if not exists user_id     uuid references auth.users (id) on delete cascade;
alter table public.feedback add column if not exists install_id  text not null default '?';
alter table public.feedback add column if not exists app_version text not null default '?';
alter table public.feedback add column if not exists android     int  not null default 0;
alter table public.feedback add column if not exists device      text not null default '?';
alter table public.feedback add column if not exists crash       text;
alter table public.feedback add column if not exists done        boolean not null default false;
alter table public.feedback add column if not exists created_at  timestamptz not null default now();
create index if not exists feedback_recent on public.feedback (kind, created_at desc);
create index if not exists feedback_install_day on public.feedback (install_id, created_at);
alter table public.feedback enable row level security;
-- No policies: only the functions below read or write it.

-- At most 10 a day from one install and 500 an hour in all (the public key can't flood it).
create or replace function public.send_feedback(
  p_kind text, p_body text, p_install_id text, p_app_version text, p_android int, p_device text, p_crash text default null
)
returns void language plpgsql security definer set search_path = public as $$
declare body text := trim(coalesce(p_body, ''));
begin
  if p_kind not in ('bug', 'idea') then raise exception 'bad_feedback'; end if;
  if char_length(body) = 0 then raise exception 'empty_feedback'; end if;
  if p_install_id is null or char_length(p_install_id) not between 1 and 64 then raise exception 'bad_feedback'; end if;
  -- The install id comes from the caller, so the limits that hold are the ones for everybody:
  -- 100 an hour and 5,000 kept, so nobody can fill the database.
  -- 0.85.9: 停權中的帳號（不管哪一種）不能送；登入的帳號一天最多 3 則（一直刷回饋換謝禮的情況）。
  if auth.uid() is not null and public.banned_kind(auth.uid()) is not null then raise exception 'account_banned'; end if;
  if auth.uid() is not null
     and (select count(*) from public.feedback where user_id = auth.uid() and created_at > now() - interval '1 day') >= 3 then
    raise exception 'too_many_feedback';
  end if;
  if (select count(*) from public.feedback where install_id = p_install_id and created_at > now() - interval '1 day') >= 10
     or (select count(*) from public.feedback where created_at > now() - interval '1 hour') >= 100
     or (select count(*) from public.feedback) >= 5000 then
    raise exception 'too_many_feedback';
  end if;
  insert into public.feedback (kind, body, user_id, install_id, app_version, android, device, crash)
  values (p_kind, left(body, 2000), auth.uid(), p_install_id, left(coalesce(p_app_version, '?'), 40),
          coalesce(p_android, 0), left(coalesce(p_device, '?'), 120), nullif(left(p_crash, 8000), ''));
end;
$$;

-- Kept one year (privacy policy).
create or replace function public.feedback_trim() returns trigger language plpgsql security definer set search_path = public as $$
begin
  delete from public.feedback where created_at < now() - interval '365 days';
  return null;
end;
$$;
drop trigger if exists feedback_trim on public.feedback;
create trigger feedback_trim after insert on public.feedback
  for each statement execute function public.feedback_trim();

create or replace function public.admin_feedback(p_kind text, p_with_done boolean default false)
returns table (
  id bigint, kind text, body text, username text, name text,
  app_version text, android int, device text, crash text, done boolean, created_at timestamptz
)
language plpgsql stable security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  return query
    select f.id, f.kind, f.body, p.username::text,
           case when f.user_id is null then null else public.player_name(f.user_id) end,
           f.app_version, f.android, f.device, f.crash, f.done, f.created_at
      from public.feedback f
      left join public.profiles p on p.id = f.user_id
     where f.kind = p_kind and (p_with_done or not f.done)
     order by f.created_at desc
     limit 200;
end;
$$;

create or replace function public.admin_set_feedback_done(p_id bigint, p_done boolean)
returns void language plpgsql security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  update public.feedback set done = p_done where id = p_id;
  if not found then raise exception 'feedback_not_found'; end if;
end;
$$;

-- What a crash is, to count repeats: the exception line and the app's own frame nearest the
-- top (the report text is CrashLog.write's: time, thread and phone, a blank line, the trace).
create or replace function public.crash_signature(p_report text)
returns text language sql immutable set search_path = public as $$
  select left(
    coalesce(substring(p_report from E'\n\n([^\n]+)'), left(p_report, 200))
      || coalesce(' @ ' || substring(p_report from E'\n\\s*at (com\\.islandsurvival[^\n(]+)'), ''),
    300);
$$;

-- The last 90 days of crashes (crash_reports keeps no more), the same crash grouped: how often,
-- on how many installs, which versions and phones, and the newest report in full.
create or replace function public.admin_crashes()
returns table (
  signature text, reports bigint, installs bigint, versions text[], devices text[],
  first_at timestamptz, last_at timestamptz, sample text
)
language plpgsql stable security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  return query
    with c as (select r.*, public.crash_signature(r.report) as sig from public.crash_reports r)
    select c.sig, count(*), count(distinct c.install_id),
           (array_agg(distinct c.app_version))[1:10], (array_agg(distinct c.device))[1:10],
           min(c.created_at), max(c.created_at),
           (array_agg(c.report order by c.created_at desc))[1]
      from c
     group by c.sig
     order by max(c.created_at) desc
     limit 50;
end;
$$;

revoke all on function public.send_feedback(text, text, text, text, int, text, text) from public;
revoke all on function public.admin_feedback(text, boolean) from public, anon;
revoke all on function public.admin_set_feedback_done(bigint, boolean) from public, anon;
revoke all on function public.admin_crashes() from public, anon;
grant execute on function public.send_feedback(text, text, text, text, int, text, text) to anon, authenticated;
grant execute on function public.admin_feedback(text, boolean) to authenticated;
grant execute on function public.admin_set_feedback_done(bigint, boolean) to authenticated;
grant execute on function public.admin_crashes() to authenticated;
