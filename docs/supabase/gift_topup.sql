-- 孤島求生 1.0.0：儲值禮物（幫好友買鑽石或金幣儲值）
-- 在 Supabase SQL Editor 執行一次（要先執行過 friends.sql、roles.sql、gift_admin.sql）；可重複執行。
--
-- 送禮頁的「付費禮物」多了儲值禮物：任何一個鑽石／金幣儲值方案都可以買來送給好友，
-- 價格和自己買一樣（同一個 Google Play 商品），好友收到該方案的全部數量（含加贈）。
-- 禮物的 kind 是 'paid_pack'，items 是 [{"pack": "diamonds_80"}] 這樣的方案代號；
-- 收到的數量由對方 App 依方案代號決定，不由送禮的人填。
--
-- 開啟購買驗證（app_settings.verify_purchases = 'on'）時，要有這個帳號、這個購買憑證、
-- 這個方案（或它的折扣商品 _off75／_off80）已經驗證過的購買紀錄才送得出去。
--
-- 這裡換掉 send_gift（以 gift_admin.sql 為底，管理員送免費禮物的例外照舊），並放寬 gifts 的 kind。
-- 1.0.0 也可以送副本（kind 'raid'，items 是 [{"raid": "kraken"}]）：從自己背包拿一份給好友，
-- 一天最多送 5 份，存檔被標記的帳號不能送。
--
-- 之後如果重跑 friends.sql、gift_no_minimum.sql 或 gift_admin.sql，要再跑一次這份。

alter table public.gifts drop constraint if exists gifts_kind_check;
alter table public.gifts add constraint gifts_kind_check
  check (kind in ('coins', 'diamonds', 'pack', 'membership', 'pass', 'item', 'paid_pack', 'raid'));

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
  elsif p_kind = 'paid_pack' then
    -- 1.0.0 儲值禮物: a diamond or coin top-up bought for the friend, with the same Google Play
    -- product as buying it for yourself. p_items = [{"pack": "<top-up id>"}]; the recipient's app
    -- gives what that pack holds, so the amount never comes from the sender.
    if p_token is null or length(p_token) not between 1 and 200 then raise exception 'bad_amount'; end if;
    if p_items is null or jsonb_typeof(p_items) <> 'array' or jsonb_array_length(p_items) <> 1
       or coalesce(p_items->0->>'pack', '') not in (
         'diamonds_80', 'diamonds_330', 'diamonds_680', 'diamonds_1280', 'diamonds_3280', 'diamonds_6480',
         'coins_360', 'coins_720', 'coins_1440', 'coins_2880', 'coins_5400')
    then raise exception 'bad_amount'; end if;
    if exists (select 1 from public.gifts where token = p_token) then raise exception 'gift_sent'; end if;
    if coalesce((select value from public.app_settings where key = 'verify_purchases'), 'off') = 'on'
       and not exists (
         select 1 from public.purchases
          where purchase_token = p_token and user_id = me and status = 'granted'
            and (product_id = p_items->0->>'pack' or product_id like (p_items->0->>'pack') || '_off%')
       ) then
      raise exception 'purchase_unverified';
    end if;
    p_amount := 1;
    p_items := jsonb_build_array(jsonb_build_object('pack', p_items->0->>'pack'));
  elsif p_kind = 'raid' then
    -- A raid from the bag (the app takes it out before sending).
    if p_items is null or jsonb_typeof(p_items) <> 'array' or jsonb_array_length(p_items) <> 1
       or coalesce(p_items->0->>'raid', '') !~ '^[a-z_]{1,40}$' then
      raise exception 'bad_amount';
    end if;
    if exists (select 1 from public.saves s where s.user_id = me and s.flagged)
       and not exists (select 1 from public.profiles pr where pr.id = me and pr.role = 'admin') then
      raise exception 'gift_blocked';
    end if;
    perform pg_advisory_xact_lock(hashtext('gift:' || me::text));
    if (select count(*) from public.gifts
         where sender = me and kind = 'raid' and (created_at at time zone 'Asia/Taipei')::date = today) >= 5 then
      raise exception 'raid_gift_limit';
    end if;
    p_amount := 1;
    p_token := null;
    p_items := jsonb_build_array(jsonb_build_object('raid', p_items->0->>'raid'));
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
