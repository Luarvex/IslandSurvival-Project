-- 孤島求生 · 安全修正（2026-11-12）。在 Supabase SQL Editor 貼上整份按 Run；可重複執行。
-- 需先跑過 schema.sql、account.sql、gift_codes.sql。原因見 docs/HANDOFF.md 4.12。

-- 1. 存檔只能透過 save_game 寫入（它會檢查等級、標記可疑存檔）。以前玩家可以直接改
--    saves 那一列，把自己設成 Lv100、flagged = false，登上排行榜、解除送禮限制。
--    delete_account、reset_my_data 是 security definer，不受影響；save_game 要改成 definer（下面）。
revoke insert, update, delete on public.saves        from anon, authenticated;
revoke insert, update, delete on public.save_history from anon, authenticated;
grant select on public.saves, public.save_history to authenticated;
-- save_game 原本是 security invoker，收回寫入權限後它自己也寫不進去（雲端存檔全部失敗）。
-- 一定要跟上面的 revoke 一起跑。它只動 auth.uid() 自己的那一列。
alter function public.save_game(jsonb, bigint, int, text, text, int, bigint, text) security definer;

-- 2. 原始碼裡的測試兌換碼（test_codes.sql）在正式資料庫一律停用。
update public.gift_codes set active = false where code in ('test1', 'test2', 'test3');

-- 3. 忘記密碼：答錯鎖定逐級加長（15 分 → 1 小時 → 1 天 → 7 天）。
--    和 account.sql 裡的版本相同。
alter table public.account_recovery add column if not exists total_failed int not null default 0;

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
