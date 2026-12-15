-- 孤島求生 · 榮譽身份組的徽章（1.0.0）
-- Supabase → SQL Editor → Run（在 roles.sql 之後）；可以重複執行。
--
-- 榮譽（profiles.role = 'glory'）的玩家可以在 App「設定 → 帳號」打開「顯示榮譽徽章」，
-- 打開後好友、排行榜、團隊和讀書室裡，名字旁邊會有徽章。預設關閉。
--
--   my_show_glory()                App：我的徽章有沒有打開
--   set_show_glory(on)             App：打開／關閉（不是榮譽的帳號永遠是 false）
--   glory_badges(usernames[])      App：這些玩家 ID 裡，有打開徽章的榮譽玩家
--   admin_glory_players()          後台：所有榮譽玩家（在回報、建議、檢舉列表上標出來）

alter table public.profiles add column if not exists show_glory boolean not null default false;

create or replace function public.my_show_glory()
returns boolean language sql stable security definer set search_path = public as $$
  select coalesce((select p.role = 'glory' and p.show_glory from public.profiles p where p.id = auth.uid()), false);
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
   where p.role = 'glory' and p.show_glory and p.username is not null
     and lower(p.username::text) = any (select lower(u) from unnest(p_usernames[1:600]) u);
$$;

create or replace function public.admin_glory_players()
returns table (user_id uuid, username text)
language plpgsql stable security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  return query select p.id, p.username::text from public.profiles p where p.role = 'glory';
end;
$$;

revoke all on function public.my_show_glory() from public, anon;
revoke all on function public.set_show_glory(boolean) from public, anon;
revoke all on function public.glory_badges(text[]) from public;
revoke all on function public.admin_glory_players() from public, anon;
grant execute on function public.my_show_glory() to authenticated;
grant execute on function public.set_show_glory(boolean) to authenticated;
grant execute on function public.glory_badges(text[]) to anon, authenticated;
grant execute on function public.admin_glory_players() to authenticated;
