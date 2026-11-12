-- 孤島求生：公告排程發布（競賽版 0.71.6）。在 Supabase SQL Editor 執行一次（需先執行過 roles.sql）；可重複執行。
--
-- announcements 多一欄 publish_at（發布時間，預設 = 現在）。玩家（含未登入）只讀得到 publish_at
-- 已經到了的公告，排程中的公告只有管理員看得到；時間是伺服器判斷，改手機時間也看不到。
-- 已經發布過的公告，publish_at 補成它的建立時間。
--
-- 管理員在 App「設定 → 管理員 → 發布公告」選「指定時間」就是排程。也可以直接用 SQL：
--   insert into public.announcements (title, body, publish_at)
--   values ('週末活動', '這週末雙倍金幣！', '2026-11-20 20:00+08');
-- 改時間：update public.announcements set publish_at = '2026-11-21 20:00+08' where id = 12;
-- 排程中的公告：select id, title, publish_at from public.announcements where publish_at > now() order by publish_at;

alter table public.announcements add column if not exists publish_at timestamptz;
update public.announcements set publish_at = created_at where publish_at is null;
alter table public.announcements alter column publish_at set default now();
alter table public.announcements alter column publish_at set not null;
create index if not exists announcements_publish on public.announcements (publish_at desc);

-- Players read only what is out; admins also see what is scheduled.
drop policy if exists "announcements: everyone reads" on public.announcements;
drop policy if exists "announcements: published, for everyone" on public.announcements;
drop policy if exists "announcements: admins read all" on public.announcements;
create policy "announcements: published, for everyone" on public.announcements for select to anon, authenticated
  using (publish_at <= now());
create policy "announcements: admins read all" on public.announcements for select to authenticated
  using (public.is_admin());
