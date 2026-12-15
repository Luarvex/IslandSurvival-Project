-- 1.0.1：團隊解散（最後一人離開，或後台解散）時，團隊讀書室一起關掉，裡面的人請出去。
-- 之前團隊沒了，讀書室還開著、人還在裡面。要先跑過 multi_team.sql。重複執行沒關係。

create or replace function public.close_team_rooms(p_team bigint)
returns void language plpgsql security definer set search_path = public as $$
begin
  delete from public.study_room_members sm using public.study_rooms s
   where sm.room_id = s.id and s.team_id = p_team;
  update public.study_rooms set closed_at = now() where team_id = p_team and closed_at is null;
end;
$$;
revoke all on function public.close_team_rooms(bigint) from public, anon, authenticated;

create or replace function public.team_remove(p_user uuid, p_team bigint)
returns void language plpgsql security definer set search_path = public as $$
declare
  tid bigint;
  heir uuid;
begin
  delete from public.team_members where user_id = p_user and team_id = p_team returning team_id into tid;
  if tid is null then return; end if;
  delete from public.team_current where user_id = p_user and team_id = tid;
  -- Out of the team's study room too.
  delete from public.study_room_members sm using public.study_rooms s
   where sm.room_id = s.id and s.team_id = tid and sm.user_id = p_user;
  select user_id into heir from public.team_members where team_id = tid order by vice desc, joined_at, user_id limit 1;
  if heir is null then
    update public.teams set closed_at = now(), leader = null where id = tid and closed_at is null;
    -- 最後一個人走了：團隊讀書室也關掉。
    perform public.close_team_rooms(tid);
  else
    update public.teams set leader = heir where id = tid and (leader is null or leader = p_user);
    update public.team_members set vice = false
     where user_id = heir and team_id = tid and exists (select 1 from public.teams where id = tid and leader = heir);
  end if;
end;
$$;

create or replace function public.admin_close_team(p_id bigint, p_reason text default null)
returns void language plpgsql security definer set search_path = public as $$
declare
  t public.teams;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  select * into t from public.teams where id = p_id;
  if t.id is null or t.closed_at is not null then raise exception 'team_not_found'; end if;
  delete from public.team_members where team_id = p_id;
  -- 團隊讀書室裡的人也請出去，讀書室關掉。
  perform public.close_team_rooms(p_id);
  update public.teams set closed_at = now(), leader = null where id = p_id;
  -- A raid still running ends now (whoever helped can still take the consolation reward).
  update public.team_raids set ends_at = now() where team_id = p_id and won_at is null and ends_at > now();
  -- One still waiting to start is taken away (nobody fought it).
  delete from public.team_raids where team_id = p_id and started_at is null;
  insert into public.admin_log (admin, action, target, detail)
  values (auth.uid(), '解散團隊', t.name, jsonb_build_object('code', t.code, 'reason', nullif(trim(coalesce(p_reason, '')), '')));
end;
$$;

-- 已經解散的團隊，還開著的讀書室現在關掉。
update public.study_rooms s set closed_at = now()
 where s.team_id is not null and s.closed_at is null
   and exists (select 1 from public.teams t where t.id = s.team_id and t.closed_at is not null);
delete from public.study_room_members sm using public.study_rooms s
 where sm.room_id = s.id and s.closed_at is not null;
