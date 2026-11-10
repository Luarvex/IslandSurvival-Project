-- 競賽版：測試用的禮包碼（在 Supabase SQL Editor 執行；需先執行過 gift_codes.sql）。可重複執行。
--
--   test1  商店半價 24 小時（建築與道具，金幣價和鑽石價都算）
--   test2  鑽石 ×100
--   test3  現有金幣 ×1.5、開拓旗 ×5、小／中／大土地營養劑各 1
--
-- 禮包碼不分大小寫，每個帳號每個碼只能兌換一次（同一支手機上的存檔也只會領一次）。
-- 新的獎勵欄位（App 0.60.4 起認得，舊版會略過）：
--   "shopSaleHours": 商店半價的小時數
--   "coinMultiplier": 把玩家「現有」的金幣乘上這個倍數（1.5 = 多一半），最多 10 倍
-- 要再測一次：delete from public.gift_code_redemptions where code in ('test1', 'test2', 'test3');
-- 測完關掉：update public.gift_codes set active = false where code in ('test1', 'test2', 'test3');

insert into public.gift_codes (code, reward, max_uses, note) values
  ('test1', '{"shopSaleHours": 24}', null, '測試：商店半價 24 小時'),
  ('test2', '{"diamonds": 100}', null, '測試：鑽石 100'),
  ('test3', '{"coinMultiplier": 1.5, "flags": 5, "items": {"FERTILIZER_SMALL": 1, "FERTILIZER_MEDIUM": 1, "FERTILIZER_LARGE": 1}}', null, '測試：現有金幣 ×1.5、開拓旗 5、土地營養劑各一')
on conflict (code) do update set reward = excluded.reward, note = excluded.note, active = true;
