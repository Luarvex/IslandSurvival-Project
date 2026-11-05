-- 孤島求生 · 身份組（Admin／Glory／一般）與公告
-- Run once in Supabase → SQL Editor → New query → Run (after schema.sql). Safe to run again.

-- ---------------------------------------------------------------------------------------
-- Roles: profiles.role is 'admin', 'glory' or 'default'
-- ---------------------------------------------------------------------------------------
alter table public.profiles
  add column if not exists role text not null default 'default'
  check (role in ('admin', 'glory', 'default'));

-- Players may still edit their own profile, but never their role or username: only these columns.
revoke update on public.profiles from anon, authenticated;
grant update (display_name, island_name, avatar_url) on public.profiles to authenticated;

-- Is the caller an admin? (security definer so policies can call it without recursion.)
create or replace function public.is_admin()
returns boolean
language sql
stable
security definer
set search_path = public
as $$
  select exists (select 1 from public.profiles where id = auth.uid() and role = 'admin');
$$;

grant execute on function public.is_admin() to authenticated;

-- ---------------------------------------------------------------------------------------
-- Announcements: everyone reads, admins write
-- ---------------------------------------------------------------------------------------
create table if not exists public.announcements (
  id          bigint generated always as identity primary key,
  title       text not null check (char_length(title) between 1 and 40),
  body        text not null check (char_length(body) between 1 and 1000),
  author      uuid default auth.uid() references auth.users (id) on delete set null,
  created_at  timestamptz not null default now()
);
create index if not exists announcements_created on public.announcements (created_at desc);

alter table public.announcements enable row level security;

grant select on public.announcements to anon, authenticated;
grant insert, update, delete on public.announcements to authenticated;

drop policy if exists "announcements: everyone reads" on public.announcements;
drop policy if exists "announcements: admins post"    on public.announcements;
drop policy if exists "announcements: admins edit"    on public.announcements;
drop policy if exists "announcements: admins delete"  on public.announcements;
create policy "announcements: everyone reads" on public.announcements for select to anon, authenticated using (true);
create policy "announcements: admins post"    on public.announcements for insert to authenticated with check (public.is_admin());
create policy "announcements: admins edit"    on public.announcements for update to authenticated using (public.is_admin()) with check (public.is_admin());
create policy "announcements: admins delete"  on public.announcements for delete to authenticated using (public.is_admin());

-- ---------------------------------------------------------------------------------------
-- Giving someone a role (run by you in the SQL Editor; the app can't do this)
-- ---------------------------------------------------------------------------------------
-- By Google address:
--   update public.profiles set role = 'admin' where id = (select id from auth.users where email = 'someone@gmail.com');
-- By 帳號 (username + password accounts):
--   update public.profiles set role = 'glory' where username = 'alice_01';
-- Back to normal:
--   update public.profiles set role = 'default' where username = 'alice_01';
-- Who has a role:
--   select p.username, u.email, p.role from public.profiles p join auth.users u on u.id = p.id where p.role <> 'default';
