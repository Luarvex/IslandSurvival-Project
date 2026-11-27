-- 孤島求生：每日幸運轉盤一個帳號一天一次（競賽版 0.80.15）
-- 在 Supabase SQL Editor 執行一次；可重複執行。
--
-- 以前「今天轉過了沒」只記在手機上，重設遊戲資料、換手機或從雲端載入舊存檔之後就能再轉。
-- 現在登入的玩家轉之前，App 會先向伺服器登記（daily_wheel_spins，一個帳號一天一筆），
-- 登記不到就不能轉。沒登入的訪客還是記在手機上。
--
--   daily_wheel_spun(day)        這個帳號那天轉過了沒（App 決定要不要跳出轉盤）
--   claim_daily_wheel(day, 獎品)  登記這一轉：true = 今天第一次，false = 已經轉過

create table if not exists public.daily_wheel_spins (
  user_id  uuid not null references auth.users (id) on delete cascade,
  day      date not null,
  prize    text not null check (char_length(prize) between 1 and 40),
  spun_at  timestamptz not null default now(),
  primary key (user_id, day)
);
alter table public.daily_wheel_spins enable row level security;
revoke all on public.daily_wheel_spins from anon, authenticated;
-- No policies: only the functions below touch it.

-- The day is the phone's (local) date; it must be within a day of the server's, so nobody
-- can claim days ahead.
create or replace function public.daily_wheel_day_ok(p_day date) returns boolean
language sql stable set search_path = public as $$
  select p_day between (now() at time zone 'utc')::date - 1 and (now() at time zone 'utc')::date + 1;
$$;

create or replace function public.daily_wheel_spun(p_day date)
returns boolean language plpgsql stable security definer set search_path = public as $$
declare me uuid := auth.uid();
begin
  if me is null then raise exception 'not_signed_in'; end if;
  return exists (select 1 from public.daily_wheel_spins where user_id = me and day = p_day);
end;
$$;

create or replace function public.claim_daily_wheel(p_day date, p_prize text)
returns boolean language plpgsql security definer set search_path = public as $$
declare me uuid := auth.uid();
begin
  if me is null then raise exception 'not_signed_in'; end if;
  if not public.daily_wheel_day_ok(p_day) then raise exception 'bad_day'; end if;
  insert into public.daily_wheel_spins (user_id, day, prize) values (me, p_day, left(coalesce(p_prize, '?'), 40))
  on conflict (user_id, day) do nothing;
  return found;
end;
$$;

-- Kept 90 days.
create or replace function public.daily_wheel_trim() returns trigger language plpgsql security definer set search_path = public as $$
begin
  delete from public.daily_wheel_spins where day < current_date - 90;
  return null;
end;
$$;
drop trigger if exists daily_wheel_trim on public.daily_wheel_spins;
create trigger daily_wheel_trim after insert on public.daily_wheel_spins
  for each statement execute function public.daily_wheel_trim();

revoke all on function public.daily_wheel_spun(date) from public, anon;
revoke all on function public.claim_daily_wheel(date, text) from public, anon;
grant execute on function public.daily_wheel_spun(date) to authenticated;
grant execute on function public.claim_daily_wheel(date, text) to authenticated;
