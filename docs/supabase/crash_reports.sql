-- 孤島求生: 閃退紀錄自動回報 (0.54.0)
-- Run after schema.sql. Safe to run again.
--
-- The app sends a crash the next time it starts (the player can turn this off in 設定 → 關於).
-- Reports are anonymous: app version, Android version, phone model, the error text and a
-- random install id (to count repeats); no account or game data. Admins read them in the app
-- (設定 → 管理員 → 回報與閃退紀錄, admin_crashes() in feedback.sql), or in the dashboard
-- (Table Editor → crash_reports) or with SQL:
--   select created_at, app_version, android, device, left(report, 300) from public.crash_reports order by created_at desc limit 50;

create table if not exists public.crash_reports (
  id          bigint generated always as identity primary key,
  install_id  text not null check (char_length(install_id) between 1 and 64),
  app_version text not null check (char_length(app_version) <= 40),
  android     int  not null,
  device      text not null check (char_length(device) <= 120),
  report      text not null check (char_length(report) <= 16000),
  created_at  timestamptz not null default now()
);

-- An older table made some other way: add whatever is missing (see feedback.sql).
alter table public.crash_reports add column if not exists install_id  text not null default '?';
alter table public.crash_reports add column if not exists app_version text not null default '?';
alter table public.crash_reports add column if not exists android     int  not null default 0;
alter table public.crash_reports add column if not exists device      text not null default '?';
alter table public.crash_reports add column if not exists report      text not null default '';
alter table public.crash_reports add column if not exists created_at  timestamptz not null default now();
create index if not exists crash_reports_install_day on public.crash_reports (install_id, created_at);
create index if not exists crash_reports_recent on public.crash_reports (created_at desc);
alter table public.crash_reports enable row level security;
-- No policies: nothing is readable or writable directly; only report_crash() below writes.

-- At most 10 reports a day per install, and 2,000 an hour in all (so the public key can't flood it).
create or replace function public.report_crash(p_install_id text, p_app_version text, p_android int, p_device text, p_report text)
returns void language plpgsql security definer set search_path = public as $$
begin
  if p_install_id is null or char_length(p_install_id) not between 1 and 64 then raise exception 'bad_report'; end if;
  if (select count(*) from public.crash_reports where install_id = p_install_id and created_at > now() - interval '1 day') >= 10 then
    return;
  end if;
  -- The install id comes from the caller, so the limits that hold are the ones for everybody:
  -- 200 an hour and 5,000 kept (about 40 MB at most), so nobody can fill the database.
  if (select count(*) from public.crash_reports where created_at > now() - interval '1 hour') >= 200
     or (select count(*) from public.crash_reports) >= 5000 then
    return;
  end if;
  insert into public.crash_reports (install_id, app_version, android, device, report)
  values (p_install_id, left(coalesce(p_app_version, '?'), 40), coalesce(p_android, 0), left(coalesce(p_device, '?'), 120), left(coalesce(p_report, ''), 8000));
end;
$$;

-- Reports older than 90 days are removed whenever a new one comes in (cheap housekeeping).
create or replace function public.crash_reports_trim() returns trigger language plpgsql security definer set search_path = public as $$
begin
  delete from public.crash_reports where created_at < now() - interval '90 days';
  return null;
end;
$$;
drop trigger if exists crash_reports_trim on public.crash_reports;
create trigger crash_reports_trim after insert on public.crash_reports
  for each statement execute function public.crash_reports_trim();

revoke all on function public.report_crash(text, text, int, text, text) from public;
grant execute on function public.report_crash(text, text, int, text, text) to anon, authenticated;
