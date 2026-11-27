-- 孤島求生：「標記已處理」和「送謝禮」分開（競賽版 0.85.1）
-- 在 Supabase SQL Editor 執行一次（要先執行過 feedback_replies.sql）；可重複執行。
--
-- 以前：第一次標記「已處理」就自動送 100 金幣＋10 鑽石，信箱還會多一封感謝信。
-- 現在：
--   admin_set_feedback_done(id, true/false)  只改「已處理」，不送任何東西。
--   admin_send_feedback_thanks(id)            另外按「送謝禮」才送（每則只送一次），
--                                             不會寄感謝信；要說明的話請用「回覆」。
--   my_feedback_messages                      只回傳回覆，所以連舊版 App 也不會再出現感謝信
--                                             （謝禮照樣在玩家下次打開 App 時入帳）。
-- 管理後台網站可以指定金額（預設 100 金幣＋10 鑽石）。

create or replace function public.admin_set_feedback_done(p_id bigint, p_done boolean)
returns void language plpgsql security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  update public.feedback set done = p_done where id = p_id;
  if not found then raise exception 'feedback_not_found'; end if;
end;
$$;

create or replace function public.admin_send_feedback_thanks(p_id bigint, p_coins int default 100, p_diamonds int default 10)
returns bigint language plpgsql security definer set search_path = public as $$
declare
  f public.feedback%rowtype;
  new_id bigint;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  if p_coins is null or p_diamonds is null or p_coins not between 0 and 10000 or p_diamonds not between 0 and 1000
     or p_coins + p_diamonds = 0 then
    raise exception 'bad_amount';
  end if;
  select * into f from public.feedback where id = p_id for update;
  if f.id is null then raise exception 'feedback_not_found'; end if;
  if f.rewarded_at is not null
     or exists (select 1 from public.feedback_messages m where m.feedback_id = f.id and m.kind = 'thanks') then
    raise exception 'already_rewarded';
  end if;
  insert into public.feedback_messages (feedback_id, user_id, install_id, kind, body, coins, diamonds)
  values (f.id, f.user_id, case when f.user_id is null then f.install_id end, 'thanks', '回饋謝禮', p_coins, p_diamonds)
  returning id into new_id;
  update public.feedback set rewarded_at = now() where id = f.id;
  return new_id;
end;
$$;

-- Replies only: thank-you gifts are paid by claim_feedback_rewards without a letter.
create or replace function public.my_feedback_messages(p_install_id text)
returns table (id bigint, kind text, body text, coins int, diamonds int, created_at timestamptz,
               retracted boolean, feedback_kind text, feedback_body text)
language sql stable security definer set search_path = public as $$
  select m.id, m.kind, m.body, m.coins, m.diamonds, m.created_at, m.retracted_at is not null,
         f.kind, f.body
    from public.feedback_messages m
    left join public.feedback f on f.id = m.feedback_id
   where m.kind = 'reply'
     and ((auth.uid() is not null and m.user_id = auth.uid())
          or (m.user_id is null and p_install_id is not null and m.install_id = p_install_id))
     and m.created_at > now() - interval '180 days'
   order by m.created_at desc
   limit 50;
$$;

revoke all on function public.admin_set_feedback_done(bigint, boolean) from public, anon;
revoke all on function public.admin_send_feedback_thanks(bigint, int, int) from public, anon;
revoke all on function public.my_feedback_messages(text) from public;
grant execute on function public.admin_set_feedback_done(bigint, boolean) to authenticated;
grant execute on function public.admin_send_feedback_thanks(bigint, int, int) to authenticated;
grant execute on function public.my_feedback_messages(text) to anon, authenticated;
