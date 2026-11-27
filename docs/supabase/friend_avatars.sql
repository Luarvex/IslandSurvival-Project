-- 孤島求生：好友的島主外觀（競賽版 0.80.17）
-- 在 Supabase SQL Editor 執行一次（要先執行過 friends.sql）；可重複執行。
--
-- 好友列表、隔壁的摯友島改用對方的島主外觀當頭像（以前是名字的第一個字）。外觀存在對方的
-- 雲端存檔裡（設定 → 我的島 → 島主外觀），只有已經是好友的人讀得到。

create or replace function public.friend_avatars()
returns table (user_id uuid, avatar text)
language plpgsql stable security definer set search_path = public as $$
declare me uuid := auth.uid();
begin
  if me is null then raise exception 'not_signed_in'; end if;
  return query
    select other, left(s.data #>> '{prefs,ui,avatar,v}', 80)
      from (
        select case when f.requester = me then f.addressee else f.requester end as other
          from public.friendships f
         where me in (f.requester, f.addressee) and f.status = 'accepted'
      ) x
      join public.saves s on s.user_id = x.other
     where s.data #>> '{prefs,ui,avatar,v}' is not null;
end;
$$;

revoke all on function public.friend_avatars() from public, anon;
grant execute on function public.friend_avatars() to authenticated;
