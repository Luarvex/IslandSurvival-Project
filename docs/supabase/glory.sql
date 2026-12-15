-- 孤島求生 · 榮譽身份組的徽章（1.0.0）
-- Supabase → SQL Editor → Run（在 roles.sql 之後）；可以重複執行。
--
-- 榮譽（profiles.role = 'glory'）的玩家可以在 App「設定 → 帳號」打開「顯示榮譽徽章」，
-- 打開後好友、排行榜、團隊和讀書室裡，名字旁邊會有徽章。預設關閉。
--
--   my_show_glory()                App：我的徽章有沒有打開
--   set_show_glory(on)             App：打開／關閉（不是榮譽的帳號永遠是 false）
--   glory_badges(usernames[])      App：這些玩家 ID 裡，有打開徽章的榮譽玩家
--   admin_glory_players()          後台：所有榮譽玩家（在回報、建議、檢舉列表上標出來），順便把到期的改回一般
--
-- 榮譽到期日（profiles.role_until）：後台設定，到期後自動變回一般（玩家打開 App、或管理員登入後台
-- 時檢查）。空白 = 不會到期。身份組改成別的時，到期日自動清掉。
--   admin_role_info(ref)           後台：身份組和到期日
--   admin_set_role_until(ref, at)  後台：設定榮譽到期日（null = 不到期）
--   my_profile()                   App：多回傳 role_until；自己的榮譽到期時順便改回一般

alter table public.profiles add column if not exists show_glory boolean not null default false;
alter table public.profiles add column if not exists role_until timestamptz;

-- 身份組改成別的：到期日清掉（之後再設成榮譽，要重新設定到期日）。
create or replace function public.profiles_role_until()
returns trigger language plpgsql as $$
begin
  if new.role is distinct from 'glory' then new.role_until := null; end if;
  return new;
end;
$$;
drop trigger if exists profiles_role_until on public.profiles;
create trigger profiles_role_until before update of role on public.profiles
  for each row execute function public.profiles_role_until();

-- 到期的榮譽改回一般；回傳改了幾個。
create or replace function public.expire_roles()
returns int language plpgsql security definer set search_path = public as $$
declare n int;
begin
  update public.profiles set role = 'default' where role = 'glory' and role_until is not null and role_until <= now();
  get diagnostics n = row_count;
  return n;
end;
$$;
revoke all on function public.expire_roles() from public, anon, authenticated;

-- 「這個帳號現在是有效的榮譽」（到期日還沒到）。
create or replace function public.glory_active(p public.profiles)
returns boolean language sql stable as $$
  select p.role = 'glory' and (p.role_until is null or p.role_until > now());
$$;

create or replace function public.my_profile()
returns json language plpgsql volatile security definer set search_path = public as $$
declare
  me uuid := auth.uid();
begin
  update public.profiles set role = 'default'
   where id = me and role = 'glory' and role_until is not null and role_until <= now();
  return (select json_build_object('username', username, 'role', role, 'role_until', role_until) from public.profiles where id = me);
end;
$$;
grant execute on function public.my_profile() to authenticated;

create or replace function public.my_show_glory()
returns boolean language sql stable security definer set search_path = public as $$
  select coalesce((select public.glory_active(p) and p.show_glory from public.profiles p where p.id = auth.uid()), false);
$$;

create or replace function public.set_show_glory(p_on boolean)
returns boolean language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
begin
  if me is null then raise exception 'not_signed_in'; end if;
  update public.profiles set show_glory = coalesce(p_on, false) where id = me and role = 'glory';
  return public.my_show_glory();
end;
$$;

create or replace function public.glory_badges(p_usernames text[])
returns setof text language sql stable security definer set search_path = public as $$
  select p.username::text from public.profiles p
   where public.glory_active(p) and p.show_glory and p.username is not null
     and lower(p.username::text) = any (select lower(u) from unnest(p_usernames[1:600]) u);
$$;

drop function if exists public.admin_glory_players();
create or replace function public.admin_glory_players()
returns table (user_id uuid, username text, role_until timestamptz)
language plpgsql volatile security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  perform public.expire_roles();
  return query select p.id, p.username::text, p.role_until from public.profiles p where p.role = 'glory';
end;
$$;

create or replace function public.admin_role_info(p_username text)
returns jsonb language plpgsql volatile security definer set search_path = public as $$
declare them uuid;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  perform public.expire_roles();
  them := public.admin_user_ref(p_username);
  if them is null then raise exception 'user_not_found'; end if;
  return (select jsonb_build_object('role', role, 'role_until', role_until) from public.profiles where id = them);
end;
$$;

create or replace function public.admin_set_role_until(p_username text, p_until timestamptz)
returns timestamptz language plpgsql security definer set search_path = public as $$
declare
  them uuid;
  who text;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  them := public.admin_user_ref(p_username);
  if them is null then raise exception 'user_not_found'; end if;
  if p_until is not null and p_until <= now() then raise exception 'bad_time'; end if;
  update public.profiles set role_until = p_until where id = them and role = 'glory' returning coalesce(username::text, id::text) into who;
  if who is null then raise exception 'not_glory'; end if;
  insert into public.admin_log (admin, action, target, detail)
  values (auth.uid(), '設定榮譽到期日', who, jsonb_build_object('until', p_until));
  return p_until;
end;
$$;

revoke all on function public.my_show_glory() from public, anon;
revoke all on function public.set_show_glory(boolean) from public, anon;
revoke all on function public.glory_badges(text[]) from public;
revoke all on function public.admin_glory_players() from public, anon;
revoke all on function public.admin_role_info(text) from public, anon;
revoke all on function public.admin_set_role_until(text, timestamptz) from public, anon;
grant execute on function public.admin_role_info(text) to authenticated;
grant execute on function public.admin_set_role_until(text, timestamptz) to authenticated;
grant execute on function public.my_show_glory() to authenticated;
grant execute on function public.set_show_glory(boolean) to authenticated;
grant execute on function public.glory_badges(text[]) to anon, authenticated;
grant execute on function public.admin_glory_players() to authenticated;
