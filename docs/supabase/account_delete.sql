-- 孤島求生 · 刪除帳號（Google Play 規定：能註冊帳號的 App，App 內要能刪除帳號）與重設遊戲資料
-- Run once in Supabase → SQL Editor → New query → Run (after the other files). Safe to run again.

-- Signed in: deletes the caller's own account. Everything tied to it goes with it through
-- "on delete cascade": profile, cloud save and its history, security question, friends,
-- friend requests, gifts, visits, purchases records. Announcements they wrote stay, unsigned.
create or replace function public.delete_account()
returns void
language plpgsql
security definer
set search_path = public
as $$
declare
  uid uuid := auth.uid();
begin
  if uid is null then raise exception 'not_signed_in'; end if;
  delete from auth.users where id = uid;
end;
$$;

revoke all on function public.delete_account() from public, anon;
grant execute on function public.delete_account() to authenticated;

-- 重設遊戲資料: the account stays (sign-in, 玩家 ID, friends, 推薦碼, role); its island goes, the
-- cloud save and its history, so the next upload starts a fresh island.
create or replace function public.reset_my_data()
returns void
language plpgsql
security definer
set search_path = public
as $$
declare
  uid uuid := auth.uid();
begin
  if uid is null then raise exception 'not_signed_in'; end if;
  delete from public.save_history where user_id = uid;
  delete from public.saves where user_id = uid;
  -- The focus summary friends see (social.sql; skipped when that hasn't been run).
  if to_regclass('public.focus_stats') is not null then
    execute 'delete from public.focus_stats where user_id = $1' using uid;
  end if;
  update public.profiles set island_name = null where id = uid;
end;
$$;

revoke all on function public.reset_my_data() from public, anon;
grant execute on function public.reset_my_data() to authenticated;
