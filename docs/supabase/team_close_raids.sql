-- 孤島求生：最後一個人離開、團隊自動解散時，副本也一起結束（App 1.0.13 起，只改伺服器）
-- 以前只有後台「解散」會結束副本；隊員自己走光的團隊，副本會一直掛著「進行中」。
--   進行中的副本：馬上結束（有出力的人還能領安慰獎），跟後台解散一樣。
--   還沒開始的副本：拿掉（沒人打過）。
--   後台「最近 30 天的副本」：團隊已解散的顯示「團隊解散了」。
-- 跑兩次也沒關係。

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
    -- 副本也結束：進行中的馬上結束（出力的人還能領安慰獎），還沒開始的拿掉。
    update public.team_raids set ends_at = now() where team_id = tid and won_at is null and ends_at > now();
    delete from public.team_raids where team_id = tid and started_at is null;
  else
    update public.teams set leader = heir where id = tid and (leader is null or leader = p_user);
    update public.team_members set vice = false
     where user_id = heir and team_id = tid and exists (select 1 from public.teams where id = tid and leader = heir);
  end if;
end;
$$;

-- 已經解散、副本還掛著的團隊：現在補結束。
update public.team_raids r set ends_at = now()
  from public.teams t
 where t.id = r.team_id and t.closed_at is not null and r.won_at is null and r.ends_at > now();
delete from public.team_raids r using public.teams t
 where t.id = r.team_id and t.closed_at is not null and r.started_at is null;

create or replace function public.admin_raids()
returns table(id bigint, team_name text, team_code text, kind text, member boolean, state text, paid text, hp integer, done integer, helpers integer, rage integer, rage_max integer, ults integer, created_at timestamptz, started_at timestamptz, ends_at timestamptz, won_at timestamptz, started_by text)
language plpgsql stable security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  return query
    select r.id, t.name, t.code, r.kind, r.member,
           case when r.won_at is not null then 'won'
                when t.closed_at is not null then 'closed'
                when r.started_at is null then 'ready'
                when r.ends_at <= now() then 'lost' else 'running' end,
           r.paid, r.hp, least(r.done, r.hp),
           (select count(distinct h.user_id)::int from public.team_raid_hits h where h.raid_id = r.id and h.minutes > 0),
           r.rage, r.rage_max, r.ults, r.created_at,
           r.started_at, r.ends_at, r.won_at, public.player_name(r.started_by)
      from public.team_raids r
      join public.teams t on t.id = r.team_id
     where r.created_at > now() - interval '30 days'
     order by r.created_at desc
     limit 500;
end;
$$;
revoke all on function public.admin_raids() from public, anon;
grant execute on function public.admin_raids() to authenticated;
revoke all on function public.team_remove(uuid, bigint) from public, anon, authenticated;
