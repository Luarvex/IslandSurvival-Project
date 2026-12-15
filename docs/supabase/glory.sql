-- 孤島求生 · 榮譽身份組的徽章、紀念碑、到期日，和會員勳章（1.0.0）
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
--   my_profile()                   App：多回傳 role_until、glory_since、member_months、hide_medal；自己的榮譽到期時順便改回一般
--
-- 榮譽紀念碑：當上榮譽那天（profiles.glory_since）起，每 30 天送一座，越久等級越高（App 依天數發）。
--
-- 會員勳章：買過島主月卡（Play 訂閱）、而且目前還在訂閱的玩家，名字旁邊有勳章；訂閱越久等級越高
-- （扣款次數：1 個月銅、3 個月銀、6 個月金、12 個月白金、24 個月鑽石）。可以自己隱藏。
--   name_badges(usernames[])       App：這些玩家 ID 的榮譽徽章和會員勳章等級
--   set_hide_member_medal(hide)    App：隱藏／顯示自己的會員勳章

alter table public.profiles add column if not exists show_glory boolean not null default false;
alter table public.profiles add column if not exists role_until timestamptz;
alter table public.profiles add column if not exists glory_since timestamptz;
alter table public.profiles add column if not exists hide_member_medal boolean not null default false;
-- 已經是榮譽的帳號：從現在開始算。
update public.profiles set glory_since = now() where role = 'glory' and glory_since is null;

-- 身份組改成別的：到期日清掉（之後再設成榮譽，要重新設定到期日）。
create or replace function public.profiles_role_until()
returns trigger language plpgsql as $$
begin
  if new.role is distinct from 'glory' then
    new.role_until := null;
    new.glory_since := null;
  elsif old.role is distinct from 'glory' or new.glory_since is null then
    new.glory_since := now();
  end if;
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

-- 島主月卡（Play 訂閱）扣過幾次款（退款的不算）。
create or replace function public.member_months(u uuid)
returns int language sql stable security definer set search_path = public as $$
  select count(*)::int from public.purchases p
   where p.user_id = u and p.product_id like 'island_membership%' and p.status = 'granted';
$$;

-- 會員勳章等級（0 = 沒有）：目前還在訂閱（35 天內有扣款），依扣款次數。
create or replace function public.member_medal(u uuid)
returns int language sql stable security definer set search_path = public as $$
  select case
    when not exists (select 1 from public.purchases p where p.user_id = u and p.product_id like 'island_membership%'
                       and p.status = 'granted' and p.created_at > now() - interval '35 days') then 0
    else (select case when m >= 24 then 5 when m >= 12 then 4 when m >= 6 then 3 when m >= 3 then 2 else 1 end
            from (select public.member_months(u) m) x)
  end;
$$;
revoke all on function public.member_months(uuid) from public, anon, authenticated;
revoke all on function public.member_medal(uuid) from public, anon, authenticated;

create or replace function public.my_profile()
returns json language plpgsql volatile security definer set search_path = public as $$
declare
  me uuid := auth.uid();
begin
  update public.profiles set role = 'default'
   where id = me and role = 'glory' and role_until is not null and role_until <= now();
  return (select json_build_object('username', username, 'role', role, 'role_until', role_until, 'glory_since', glory_since,
                                   'member_months', public.member_months(me), 'hide_medal', hide_member_medal)
            from public.profiles where id = me);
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

-- 名字旁邊的標記：有打開徽章的榮譽玩家、沒有隱藏的會員勳章。
create or replace function public.name_badges(p_usernames text[])
returns table (username text, glory boolean, medal int)
language sql stable security definer set search_path = public as $$
  select x.username, x.glory, x.medal from (
    select p.username::text as username,
           public.glory_active(p) and p.show_glory as glory,
           case when p.hide_member_medal then 0 else public.member_medal(p.id) end as medal
      from public.profiles p
     where p.username is not null
       and lower(p.username::text) = any (select lower(u) from unnest(p_usernames[1:600]) u)
  ) x where x.glory or x.medal > 0;
$$;

create or replace function public.set_hide_member_medal(p_hide boolean)
returns boolean language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  out_hide boolean;
begin
  if me is null then raise exception 'not_signed_in'; end if;
  update public.profiles set hide_member_medal = coalesce(p_hide, false) where id = me returning hide_member_medal into out_hide;
  return coalesce(out_hide, false);
end;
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
revoke all on function public.name_badges(text[]) from public;
revoke all on function public.set_hide_member_medal(boolean) from public, anon;
grant execute on function public.name_badges(text[]) to anon, authenticated;
grant execute on function public.set_hide_member_medal(boolean) to authenticated;
