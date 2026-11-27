-- 孤島求生：公告下架時間（競賽版 0.83.5）。在 Supabase SQL Editor 執行一次
-- （要先執行過 announcements_schedule.sql 和 announcements_admin.sql）；可重複執行。
--
-- announcements 多一欄 expire_at（下架時間，null = 不下架）。時間到了：
--   - 玩家（含未登入）讀不到這則公告，不會再跳出；
--   - retracted_announcements() 也會列出它，玩家下次打開 App 時信箱裡的這則會被移除；
--   - 確認率不再計入新的確認。
-- 管理員還看得到（標示「已下架」），可以在 App 裡編輯，把下架時間改晚或改成「不下架」放回去。
-- 時間由伺服器判斷，改手機時間沒有用。
--
-- 管理員在 App「設定 → 管理員 → 發布公告」的「下架時間」選「指定時間」。也可以直接用 SQL：
--   update public.announcements set expire_at = '2026-11-30 23:59+08' where id = 12;
--   update public.announcements set expire_at = null where id = 12;   -- 不下架
-- 張貼中、會下架的公告：
--   select id, title, publish_at, expire_at from public.announcements
--    where expire_at > now() order by expire_at;

do $$ begin
  if not exists (select 1 from information_schema.columns
                  where table_schema = 'public' and table_name = 'announcements' and column_name = 'retracted_at') then
    raise exception '請先執行 announcements_schedule.sql 和 announcements_admin.sql';
  end if;
end $$;

alter table public.announcements add column if not exists expire_at timestamptz;
alter table public.announcements drop constraint if exists announcements_expire_after_publish;
alter table public.announcements add constraint announcements_expire_after_publish
  check (expire_at is null or expire_at > publish_at);

-- Players read what is out, not taken back and not yet taken down; admins read everything
-- (their policy from announcements_schedule.sql stays).
drop policy if exists "announcements: published, for everyone" on public.announcements;
create policy "announcements: published, for everyone" on public.announcements for select to anon, authenticated
  using (publish_at <= now() and retracted_at is null and (expire_at is null or expire_at > now()));

-- Ids the app removes from the 信箱: taken back, or past their 下架時間, in the last 180 days.
create or replace function public.retracted_announcements()
returns setof bigint language sql stable security definer set search_path = public as $$
  select id from public.announcements
   where (retracted_at is not null and retracted_at > now() - interval '180 days')
      or (expire_at is not null and expire_at <= now() and expire_at > now() - interval '180 days');
$$;

create or replace function public.confirm_announcement(p_id bigint, p_install_id text)
returns void language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  who text;
begin
  if me is not null then
    who := 'user:' || me::text;
  elsif p_install_id is not null and char_length(p_install_id) between 1 and 64 then
    who := 'install:' || p_install_id;
  else
    return;
  end if;
  -- Only announcements players can see count.
  if not exists (select 1 from public.announcements a
                  where a.id = p_id and a.publish_at <= now() and a.retracted_at is null
                    and (a.expire_at is null or a.expire_at > now())) then
    return;
  end if;
  insert into public.announcement_reads (announcement_id, reader, user_id)
  values (p_id, who, me)
  on conflict (announcement_id, reader) do nothing;
end;
$$;

revoke all on function public.retracted_announcements() from public;
revoke all on function public.confirm_announcement(bigint, text) from public;
grant execute on function public.retracted_announcements() to anon, authenticated;
grant execute on function public.confirm_announcement(bigint, text) to anon, authenticated;
