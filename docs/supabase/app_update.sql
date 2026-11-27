-- 強制更新的設定（Google Play 應用程式內更新）。在 Supabase SQL Editor 執行一次；可重複執行。
--
-- App 每次打開都會讀 app_update_policy()（不用登入）。版本號（versionCode）低於
-- min_version_code 的 App 會被擋住，直到更新完成：從 Google Play 安裝的直接跳出 Play 的更新畫面，
-- 其他的（GitHub 測試版）顯示「前往 Google Play」。
--
-- 要求所有人更新到 versionCode 95 以上：
--   update public.app_settings set value = '95' where key = 'min_version_code';
-- 順便換掉更新畫面上的說明（空字串 = 用 App 內建的說明）：
--   update public.app_settings set value = '修正了存檔的問題，請更新後再繼續。' where key = 'update_message';
-- 取消強制更新：
--   update public.app_settings set value = '0' where key = 'min_version_code';
--
-- 注意：正式版（main）和競賽版共用這個後端；設定前確認兩邊的 versionCode。

create table if not exists public.app_settings (key text primary key, value text not null);
alter table public.app_settings enable row level security;
insert into public.app_settings (key, value) values ('min_version_code', '0') on conflict (key) do nothing;
insert into public.app_settings (key, value) values ('update_message', '') on conflict (key) do nothing;

create or replace function public.app_update_policy()
returns jsonb language sql stable security definer set search_path = public as $$
  select jsonb_build_object(
    'min_version_code', coalesce((select nullif(value, '')::int from public.app_settings where key = 'min_version_code'), 0),
    'message', (select nullif(value, '') from public.app_settings where key = 'update_message')
  );
$$;

revoke all on function public.app_update_policy() from public;
grant execute on function public.app_update_policy() to anon, authenticated;
