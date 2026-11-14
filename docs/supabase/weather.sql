-- 孤島求生：天氣快取（競賽版 0.83.1）
-- 在 Supabase SQL Editor 執行一次；可重複執行。給 Edge Function `weather`（functions/weather/index.ts）用。
--
-- 只有一列（id = 1）：22 個縣市整理好的天氣，最多 10 分鐘更新一次，所以不管多少玩家，
-- 中央氣象署那邊一天只會被查大約 300 次。玩家讀不到這張表（沒有任何 policy），
-- 只有 Edge Function 用 service role 讀寫；App 透過 /functions/v1/weather 拿資料。

create table if not exists public.weather_cache (
  id         int primary key check (id = 1),
  data       jsonb not null,
  updated_at timestamptz not null default now()
);
alter table public.weather_cache enable row level security;
revoke all on public.weather_cache from anon, authenticated;
