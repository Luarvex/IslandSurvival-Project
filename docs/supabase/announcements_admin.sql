-- 孤島求生：公告收回、編輯、確認率（競賽版 0.71.7）。在 Supabase SQL Editor 執行一次
-- （要先執行過 roles.sql 和 announcements_schedule.sql）；可重複執行。
--
--   收回：announcements.retracted_at。收回的公告玩家讀不到，App 也會把它從玩家的信箱移除
--        （retracted_announcements()）。管理員看得到，可以恢復（把 retracted_at 設回 null）。
--   編輯：管理員改 title / body（排程中的也能改 publish_at），updated_at 自動記下時間；
--        玩家下次打開 App 時，信箱裡的內容會換成新的。
--   確認率：玩家按「確認」時呼叫 confirm_announcement()，一個帳號（沒登入的話一支手機）記一次。
--        admin_announcement_stats() 給管理員：確認人數、其中登入的帳號數、發布後有上線的登入帳號數。

do $$ begin
  if not exists (select 1 from information_schema.columns
                  where table_schema = 'public' and table_name = 'announcements' and column_name = 'publish_at') then
    raise exception '請先執行 announcements_schedule.sql';
  end if;
end $$;

alter table public.announcements add column if not exists retracted_at timestamptz;
alter table public.announcements add column if not exists updated_at timestamptz;

-- An edit of the title or the text is stamped (the app updates the 信箱 copies by it).
create or replace function public.announcements_touch() returns trigger language plpgsql as $$
begin
  if new.title is distinct from old.title or new.body is distinct from old.body then
    new.updated_at := now();
  end if;
  return new;
end;
$$;
drop trigger if exists announcements_touch on public.announcements;
create trigger announcements_touch before update on public.announcements
  for each row execute function public.announcements_touch();

-- Players read what is out and not taken back; admins read everything.
drop policy if exists "announcements: published, for everyone" on public.announcements;
create policy "announcements: published, for everyone" on public.announcements for select to anon, authenticated
  using (publish_at <= now() and retracted_at is null);

-- Ids taken back in the last 180 days: the app removes them from the 信箱.
create or replace function public.retracted_announcements()
returns setof bigint language sql stable security definer set search_path = public as $$
  select id from public.announcements
   where retracted_at is not null and retracted_at > now() - interval '180 days';
$$;

-- Who confirmed what: one row per announcement and account (or phone, when not signed in).
create table if not exists public.announcement_reads (
  announcement_id bigint not null references public.announcements (id) on delete cascade,
  reader          text   not null check (char_length(reader) between 1 and 80),
  user_id         uuid   references auth.users (id) on delete cascade,
  confirmed_at    timestamptz not null default now(),
  primary key (announcement_id, reader)
);
alter table public.announcement_reads enable row level security;
-- 2026-11-12: a deleted account's confirmations go with it (the privacy policy says so). The first
-- version kept the row with user_id cleared but the id still in "reader".
alter table public.announcement_reads drop constraint if exists announcement_reads_user_id_fkey;
alter table public.announcement_reads add constraint announcement_reads_user_id_fkey
  foreign key (user_id) references auth.users (id) on delete cascade;
delete from public.announcement_reads where user_id is null and reader like 'user:%';
revoke all on public.announcement_reads from anon, authenticated;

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
                  where a.id = p_id and a.publish_at <= now() and a.retracted_at is null) then
    return;
  end if;
  insert into public.announcement_reads (announcement_id, reader, user_id)
  values (p_id, who, me)
  on conflict (announcement_id, reader) do nothing;
end;
$$;

-- Admins: per announcement, how many confirmed (all / signed in), and how many signed-in
-- players have been on since it went out (their cloud save was updated after it, or they confirmed). Admin
-- accounts aren't counted.
create or replace function public.admin_announcement_stats()
returns table (id bigint, confirmed bigint, confirmed_signed_in bigint, active_since bigint)
language plpgsql stable security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  return query
    select a.id,
           (select count(*) from public.announcement_reads r
             where r.announcement_id = a.id
               and (r.user_id is null or not exists (select 1 from public.profiles p where p.id = r.user_id and p.role = 'admin'))),
           (select count(*) from public.announcement_reads r
             join public.profiles p on p.id = r.user_id
            where r.announcement_id = a.id and p.role <> 'admin'),
           (select count(*) from public.profiles p
             where p.role <> 'admin'
               and (exists (select 1 from public.saves s where s.user_id = p.id and s.updated_at >= a.publish_at)
                    or exists (select 1 from public.announcement_reads r where r.announcement_id = a.id and r.user_id = p.id)))
      from public.announcements a;
end;
$$;

revoke all on function public.retracted_announcements() from public;
revoke all on function public.confirm_announcement(bigint, text) from public;
revoke all on function public.admin_announcement_stats() from public, anon;
grant execute on function public.retracted_announcements() to anon, authenticated;
grant execute on function public.confirm_announcement(bigint, text) to anon, authenticated;
grant execute on function public.admin_announcement_stats() to authenticated;
