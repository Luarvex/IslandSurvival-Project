-- 競賽版：公告改用 Markdown（管理員上傳 .md 檔），內容上限從 1000 字放寬到 10000 字。
-- 在 Supabase SQL Editor 執行一次（需先執行過 roles.sql）；可重複執行。
alter table public.announcements drop constraint if exists announcements_body_check;
alter table public.announcements add constraint announcements_body_check check (char_length(body) between 1 and 10000);
