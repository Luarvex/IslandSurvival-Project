-- =====================================================================================
-- 孤島求生 · 鄰居併入朋友（競賽版 0.81.8）
-- Run after friends.sql, neighbors.sql and bonds.sql (Supabase → SQL Editor). Safe to run again.
-- =====================================================================================
-- There is no 摯友 tier any more: any friend can help build on your island (3 a day each,
-- more as the friendship grows: bonds.sql's help_build_limit), as they could already write on
-- your board. The best_friends table is left alone (nothing reads it now).

create or replace function public.help_build(p_owner uuid, p_building text, p_x int, p_y int)
returns bigint language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  new_id bigint;
begin
  if me is null then raise exception 'not_signed_in'; end if;
  if me = p_owner or not public.are_friends(me, p_owner) then raise exception 'not_friends'; end if;
  if public.is_blocked(me, p_owner) then raise exception 'blocked'; end if;
  if p_building !~ '^[A-Z0-9_]{1,40}$' then raise exception 'bad_building'; end if;
  if p_x not between -500 and 500 or p_y not between -500 and 500 then raise exception 'bad_tile'; end if;
  if public.help_build_left(p_owner) <= 0 then raise exception 'help_limit'; end if;
  if (select count(*) from public.build_contributions where owner = p_owner and applied_at is null) >= 30 then
    raise exception 'too_many_waiting';
  end if;
  insert into public.build_contributions (owner, builder, building, x, y)
  values (p_owner, me, p_building, p_x, p_y) returning id into new_id;
  return new_id;
end;
$$;

revoke all on function public.help_build(uuid, text, int, int) from public, anon;
grant execute on function public.help_build(uuid, text, int, int) to authenticated;
