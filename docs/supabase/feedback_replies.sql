-- 孤島求生：管理員回覆回報／建議、撤回、處理謝禮（競賽版 0.80.3）
-- 在 Supabase SQL Editor 執行一次（要先執行過 roles.sql 和 feedback.sql）；可重複執行。
--
--   回覆：admin_reply_feedback(id, 內容)，回覆會出現在送出那則回饋的玩家的信箱
--        （登入的話跟著帳號，沒登入的話跟著那支手機）。
--   撤回：admin_retract_feedback_reply(回覆 id)：玩家下次打開 App，信箱裡的那封回覆會被移除。
--        admin_delete_feedback(id)：把整則回報／建議刪掉（已送出的回覆和謝禮不受影響）。
--   謝禮：admin_set_feedback_done(id, true) 第一次標記「已處理」時，送那位玩家 100 金幣＋10 鑽石，
--        同一則只送一次（改回未處理再標記也不會再送）。玩家下次打開 App 時入帳，信箱也會有一封感謝信。
--   玩家：my_feedback_messages(install_id) 讀自己的回覆和謝禮；claim_feedback_rewards(install_id)
--        領謝禮（只領一次）。

alter table public.feedback add column if not exists rewarded_at timestamptz;

create table if not exists public.feedback_messages (
  id          bigint generated always as identity primary key,
  feedback_id bigint references public.feedback (id) on delete set null,
  -- Who gets it: the account that sent the feedback, or (not signed in) the phone.
  user_id     uuid references auth.users (id) on delete cascade,
  install_id  text check (install_id is null or char_length(install_id) between 1 and 64),
  kind        text not null check (kind in ('reply', 'thanks')),
  body        text not null check (char_length(body) between 1 and 2000),
  coins       int  not null default 0 check (coins between 0 and 100000),
  diamonds    int  not null default 0 check (diamonds between 0 and 10000),
  created_at  timestamptz not null default now(),
  retracted_at timestamptz,
  claimed_at  timestamptz
);
create index if not exists feedback_messages_user on public.feedback_messages (user_id, created_at desc);
create index if not exists feedback_messages_install on public.feedback_messages (install_id, created_at desc);
create index if not exists feedback_messages_feedback on public.feedback_messages (feedback_id);
alter table public.feedback_messages enable row level security;
revoke all on public.feedback_messages from anon, authenticated;
-- No policies: only the functions below read or write it.

-- What the thank-you says (the app shows it in the 信箱).
create or replace function public.feedback_thanks_text(p_kind text) returns text language sql immutable as $$
  select case when p_kind = 'bug'
    then '謝謝你回報問題！我們已經處理了，送你 100 金幣和 10 鑽石當作謝禮。'
    else '謝謝你的建議！我們已經看過並處理了，送你 100 金幣和 10 鑽石當作謝禮。' end;
$$;

-- ---- Admins -----------------------------------------------------------------------------

create or replace function public.admin_reply_feedback(p_id bigint, p_body text)
returns bigint language plpgsql security definer set search_path = public as $$
declare
  f public.feedback%rowtype;
  body text := trim(coalesce(p_body, ''));
  new_id bigint;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  if char_length(body) = 0 then raise exception 'empty_reply'; end if;
  select * into f from public.feedback where id = p_id;
  if f.id is null then raise exception 'feedback_not_found'; end if;
  insert into public.feedback_messages (feedback_id, user_id, install_id, kind, body)
  values (f.id, f.user_id, case when f.user_id is null then f.install_id end, 'reply', left(body, 2000))
  returning id into new_id;
  return new_id;
end;
$$;

create or replace function public.admin_retract_feedback_reply(p_message_id bigint)
returns void language plpgsql security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  update public.feedback_messages set retracted_at = now()
   where id = p_message_id and kind = 'reply' and retracted_at is null;
end;
$$;

create or replace function public.admin_delete_feedback(p_id bigint)
returns void language plpgsql security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  delete from public.feedback where id = p_id;
end;
$$;

-- The replies and thank-yous of one tab's feedback (the app shows them under each card).
create or replace function public.admin_feedback_messages(p_kind text)
returns table (id bigint, feedback_id bigint, kind text, body text, coins int, diamonds int,
               created_at timestamptz, retracted_at timestamptz, claimed_at timestamptz)
language plpgsql stable security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  return query
    select m.id, m.feedback_id, m.kind, m.body, m.coins, m.diamonds, m.created_at, m.retracted_at, m.claimed_at
      from public.feedback_messages m
      join public.feedback f on f.id = m.feedback_id
     where f.kind = p_kind
     order by m.created_at;
end;
$$;

-- 已處理 (as in feedback.sql), and the first time: the thank-you gift.
create or replace function public.admin_set_feedback_done(p_id bigint, p_done boolean)
returns void language plpgsql security definer set search_path = public as $$
declare f public.feedback%rowtype;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  update public.feedback set done = p_done where id = p_id returning * into f;
  if f.id is null then raise exception 'feedback_not_found'; end if;
  if p_done and f.rewarded_at is null then
    insert into public.feedback_messages (feedback_id, user_id, install_id, kind, body, coins, diamonds)
    values (f.id, f.user_id, case when f.user_id is null then f.install_id end, 'thanks',
            public.feedback_thanks_text(f.kind), 100, 10);
    update public.feedback set rewarded_at = now() where id = f.id;
  end if;
end;
$$;

-- ---- Players ----------------------------------------------------------------------------

-- Messages for the caller: by account when signed in, or by phone for feedback sent without
-- signing in (an account's messages never go to a phone). The last 180 days; retracted ones
-- too, so the app can take them out of the 信箱.
create or replace function public.my_feedback_messages(p_install_id text)
returns table (id bigint, kind text, body text, coins int, diamonds int, created_at timestamptz,
               retracted boolean, feedback_kind text, feedback_body text)
language sql stable security definer set search_path = public as $$
  select m.id, m.kind, m.body, m.coins, m.diamonds, m.created_at, m.retracted_at is not null,
         f.kind, f.body
    from public.feedback_messages m
    left join public.feedback f on f.id = m.feedback_id
   where ((auth.uid() is not null and m.user_id = auth.uid())
          or (m.user_id is null and p_install_id is not null and m.install_id = p_install_id))
     and m.created_at > now() - interval '180 days'
   order by m.created_at desc
   limit 50;
$$;

-- Takes the caller's unclaimed thank-you gifts (each only once, on whichever phone asks first).
create or replace function public.claim_feedback_rewards(p_install_id text)
returns table (id bigint, coins int, diamonds int)
language sql security definer set search_path = public as $$
  update public.feedback_messages m set claimed_at = now()
   where m.kind = 'thanks' and m.claimed_at is null and m.retracted_at is null
     and ((auth.uid() is not null and m.user_id = auth.uid())
          or (m.user_id is null and p_install_id is not null and m.install_id = p_install_id))
  returning m.id, m.coins, m.diamonds;
$$;

revoke all on function public.admin_reply_feedback(bigint, text) from public, anon;
revoke all on function public.admin_retract_feedback_reply(bigint) from public, anon;
revoke all on function public.admin_delete_feedback(bigint) from public, anon;
revoke all on function public.admin_feedback_messages(text) from public, anon;
revoke all on function public.admin_set_feedback_done(bigint, boolean) from public, anon;
revoke all on function public.my_feedback_messages(text) from public;
revoke all on function public.claim_feedback_rewards(text) from public;
grant execute on function public.admin_reply_feedback(bigint, text) to authenticated;
grant execute on function public.admin_retract_feedback_reply(bigint) to authenticated;
grant execute on function public.admin_delete_feedback(bigint) to authenticated;
grant execute on function public.admin_feedback_messages(text) to authenticated;
grant execute on function public.admin_set_feedback_done(bigint, boolean) to authenticated;
grant execute on function public.my_feedback_messages(text) to anon, authenticated;
grant execute on function public.claim_feedback_rewards(text) to anon, authenticated;
