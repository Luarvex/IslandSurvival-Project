-- 孤島求生：管理員送免費禮物不受「存檔標記」限制（競賽版）
-- 在 Supabase SQL Editor 執行一次（要先執行過 friends.sql、roles.sql）；可重複執行。
--
-- 管理員常用測試工具直接調等級，存檔一定會被 save_game 標記（flagged），以前就因此送不了
-- 免費禮物（gift_blocked）。現在 role = 'admin' 的帳號跳過這項檢查；每天 1 次的上限照舊。
--
-- 排行榜不受影響：leaderboard() 本來就排除 role = 'admin' 的帳號，而且管理員的存檔
-- 仍然保持標記，就算之後把身份組改回 default，也一樣不會上榜。
--
-- 這裡只換掉 send_gift 一個函式（以 gift_no_minimum.sql 為底）。之後如果重跑 friends.sql
-- 或 gift_no_minimum.sql，要再跑一次這份。

create or replace function public.send_gift(p_to uuid, p_kind text, p_amount int, p_items jsonb, p_token text)
returns bigint language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  new_id bigint;
  total int;
  today date := (now() at time zone 'Asia/Taipei')::date;
begin
  if me is null then raise exception 'not_signed_in'; end if;
  if not public.are_friends(me, p_to) then raise exception 'not_friends'; end if;
  if p_kind in ('coins', 'diamonds', 'pack') then
    if p_kind = 'coins' and p_amount not between 1 and 1000 then raise exception 'bad_amount'; end if;
    if p_kind = 'diamonds' and p_amount not between 1 and 100 then raise exception 'bad_amount'; end if;
    if p_kind = 'pack' then
      if p_items is null or jsonb_typeof(p_items) <> 'array' or jsonb_array_length(p_items) not between 1 and 5 then
        raise exception 'bad_amount';
      end if;
      if exists (
        select 1 from jsonb_array_elements(p_items) e
         where coalesce(e->>'item', '') !~ '^[A-Z0-9_]{1,40}$'
            or jsonb_typeof(e->'n') <> 'number' or (e->>'n')::int not between 1 and 5
      ) then raise exception 'bad_amount'; end if;
      select sum((e->>'n')::int) into total from jsonb_array_elements(p_items) e;
      if total <> 5 then raise exception 'bad_amount'; end if;
      p_amount := 5;
    else
      p_items := null;
    end if;
    p_token := null;
    -- Flagged saves (schema.sql) can't send free gifts, except admins' (gift_admin.sql): their
    -- saves are flagged by the level test tool, and they stay off the leaderboard by role anyway.
    if exists (select 1 from public.saves s where s.user_id = me and s.flagged)
       and not exists (select 1 from public.profiles pr where pr.id = me and pr.role = 'admin') then
      raise exception 'gift_blocked';
    end if;
    -- One free gift a day; the lock keeps two at once from both getting through.
    perform pg_advisory_xact_lock(hashtext('gift:' || me::text));
    if exists (
      select 1 from public.gifts
       where sender = me and kind in ('coins', 'diamonds', 'pack', 'item')
         and (created_at at time zone 'Asia/Taipei')::date = today
    ) then raise exception 'gift_limit'; end if;
  elsif p_kind in ('membership', 'pass') then
    if p_token is null or length(p_token) not between 1 and 200 then raise exception 'bad_amount'; end if;
    if exists (select 1 from public.gifts where token = p_token) then raise exception 'gift_sent'; end if;
    if coalesce((select value from public.app_settings where key = 'verify_purchases'), 'off') = 'on'
       and not exists (
         select 1 from public.purchases
          where purchase_token = p_token and user_id = me and status = 'granted'
            and (product_id = 'gift_' || p_kind or product_id like 'gift_' || p_kind || '_off%')
       ) then
      raise exception 'purchase_unverified';
    end if;
    p_amount := 1;
    p_items := null;
  else
    raise exception 'bad_kind';
  end if;
  insert into public.gifts (sender, recipient, kind, amount, items, token)
  values (me, p_to, p_kind, p_amount, p_items, p_token)
  returning id into new_id;
  return new_id;
end;
$$;

grant execute on function public.send_gift(uuid, text, int, jsonb, text) to authenticated;
