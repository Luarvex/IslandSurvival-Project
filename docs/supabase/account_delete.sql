-- 孤島求生 · 刪除帳號（Google Play 規定：能註冊帳號的 App，App 內要能刪除帳號）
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
