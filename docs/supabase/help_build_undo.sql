-- 孤島求生：幫忙蓋可以按「上一步」收回（競賽版 0.82.3）
-- 在 Supabase SQL Editor 執行一次（要先執行過 friends.sql、build_requests.sql；有 bonds.sql 的話也會一起處理友誼值）。
-- 可重複執行。
--
--   undo_help_build(id)   收回自己剛放到朋友島上、對方還沒收下的建築（help_build 回傳的 id）。
--                         回傳建築名稱。對方已經收下 → 'help_already_taken'；
--                         不是自己放的或找不到 → 'help_not_found'。
--
-- 刪掉那一筆 build_contributions：今天能幫忙蓋的次數（help_build_left）自動加回 1；
-- 那次幫忙加的友誼值（bonds.sql 的 bond_events，同一個交易寫入）也一起扣回。
-- 建築退回背包、金幣謝禮扣回，都在 App 裡做。

create or replace function public.undo_help_build(p_id bigint)
returns text language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  c public.build_contributions%rowtype;
  ev_id bigint;
  ev_points int;
begin
  if me is null then raise exception 'not_signed_in'; end if;
  select * into c from public.build_contributions where id = p_id and builder = me for update;
  if not found then raise exception 'help_not_found'; end if;
  if c.applied_at is not null then raise exception 'help_already_taken'; end if;
  delete from public.build_contributions where id = p_id;
  -- The 友誼值 this building gave: written by the insert trigger in the same transaction,
  -- so it has the same created_at. None when bonds.sql isn't installed or the day was capped.
  if to_regclass('public.bond_events') is not null then
    select e.id, e.points into ev_id, ev_points from public.bond_events e
     where e.pair_a = least(me, c.owner) and e.pair_b = greatest(me, c.owner)
       and e.actor = me and e.kind = 'help' and e.created_at = c.created_at
     order by e.id desc limit 1;
    if ev_id is not null then
      delete from public.bond_events where id = ev_id;
      update public.friendships f set bond_points = greatest(0, f.bond_points - ev_points)
       where least(f.requester, f.addressee) = least(me, c.owner)
         and greatest(f.requester, f.addressee) = greatest(me, c.owner);
    end if;
  end if;
  return c.building;
end;
$$;

revoke all on function public.undo_help_build(bigint) from public, anon;
grant execute on function public.undo_help_build(bigint) to authenticated;
