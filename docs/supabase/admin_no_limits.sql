-- 1.0.10：管理員開啟「無限資源」時，伺服器的數量 / 次數上限全部不算。
-- admin_free(u) = 角色是 admin 而且 admin_prefs.unlimited 開著。關掉開關就恢復一般限制。
-- 不影響規則類檢查（已經是好友、試用過、對方摯友滿了等）跟全站防灌（回饋每小時 100 則）。
-- 可重複執行。

create or replace function public.admin_free(p_user uuid)
returns boolean language sql stable security definer set search_path = public as $$
  select p_user is not null
     and exists (select 1 from public.profiles p where p.id = p_user and p.role = 'admin')
     and coalesce((select a.unlimited from public.admin_prefs a where a.user_id = p_user), false);
$$;
revoke all on function public.admin_free(uuid) from public, anon, authenticated;

CREATE OR REPLACE FUNCTION public.block_player(p_username text)
 RETURNS void
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public'
AS $function$
declare
  me uuid := auth.uid();
  them uuid;
begin
  if me is null then raise exception 'not_signed_in'; end if;
  select id into them from public.profiles where username = lower(trim(p_username));
  if them is null then raise exception 'user_not_found'; end if;
  if them = me then raise exception 'cannot_block_self'; end if;
  if (select count(*) from public.player_blocks where blocker = me) >= 500 then
    if not public.admin_free(me) then raise exception 'too_many_blocks'; end if;
  end if;
  insert into public.player_blocks (blocker, blocked) values (me, them) on conflict do nothing;
  delete from public.friendships
   where least(requester, addressee) = least(me, them) and greatest(requester, addressee) = greatest(me, them);
  delete from public.build_invites where (owner = me and guest = them) or (owner = them and guest = me);
end;
$function$
;;

CREATE OR REPLACE FUNCTION public.claim_team_pass()
 RETURNS text
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public'
AS $function$
declare
  me uuid := auth.uid();
  cur bigint := public.current_team(auth.uid());
  mon text := public.team_pass_month();
  cid bigint;
  tid bigint;
begin
  perform public.study_room_guard(me);
  if exists (select 1 from public.team_pass_claims where user_id = me and month = mon) then return mon; end if;
  if cur is null then raise exception 'not_in_team'; end if;
  -- The card on now (the one that started first, if they were stacked), in a team not suspended.
  select c.id, c.team_id into cid, tid from public.team_cards c
    join public.team_members m on m.team_id = c.team_id and m.user_id = me
    join public.teams t on t.id = c.team_id and t.suspended_at is null
   where c.starts_at <= now() and c.ends_at > now()
     and (c.purchase_token is null or exists (
       select 1 from public.purchases p where p.purchase_token = c.purchase_token and p.status = 'granted'))
     and (select count(*) from public.team_pass_claims x where x.card_id = c.id) < 20
   order by (c.team_id = cur) desc, c.starts_at limit 1;
  if cid is null then raise exception 'no_team_card'; end if;
  perform 1 from public.team_cards where id = cid for update;
  if (select count(*) from public.team_pass_claims where card_id = cid) >= 20 then if not public.admin_free(me) then raise exception 'team_card_full'; end if; end if;
  insert into public.team_pass_claims (user_id, month, team_id, card_id) values (me, mon, tid, cid) on conflict do nothing;
  return mon;
end;
$function$
;;

CREATE OR REPLACE FUNCTION public.create_study_room(p_name text)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public'
AS $function$
declare
  me uuid := auth.uid();
  nm text := left(trim(coalesce(p_name, '')), 20);
  c text;
  rid bigint;
  alphabet constant text := 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
begin
  perform public.study_room_guard(me);
  if nm = '' then nm := '讀書室'; end if;
  -- The same word filter as 暱稱 and 島名 (moderation.sql); the admin site can close a room too.
  if not public.name_ok(nm) then raise exception 'bad_room_name'; end if;
  -- At most 10 new rooms a day each.
  if (select count(*) from public.study_rooms where owner = me and created_at > now() - interval '1 day') >= 10 then
    if not public.admin_free(me) then raise exception 'too_many_rooms'; end if;
  end if;
  perform public.study_rooms_tidy();
  perform public.leave_study_room();
  loop
    c := '';
    for i in 1..6 loop
      c := c || substr(alphabet, 1 + floor(random() * length(alphabet))::int, 1);
    end loop;
    begin
      insert into public.study_rooms (code, name, owner) values (c, nm, me) returning id into rid;
      exit;
    exception when unique_violation then
      -- try another code
    end;
  end loop;
  insert into public.study_room_members (user_id, room_id) values (me, rid);
  return public.study_room_view(rid, me);
end;
$function$
;;

CREATE OR REPLACE FUNCTION public.create_team(p_name text)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public'
AS $function$
declare
  me uuid := auth.uid();
  nm text := left(trim(coalesce(p_name, '')), 12);
  c text;
  tid bigint;
  alphabet constant text := 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
begin
  perform public.study_room_guard(me);
  if (select count(*) from public.team_members where user_id = me) >= public.team_limit() then if not public.admin_free(me) then raise exception 'team_limit'; end if; end if;
  if nm = '' then raise exception 'bad_team_name'; end if;
  if not public.name_ok(nm) then raise exception 'bad_team_name'; end if;
  if (select count(*) from public.teams where created_by = me and created_at > now() - interval '1 day') >= 3 then
    if not public.admin_free(me) then raise exception 'too_many_teams'; end if;
  end if;
  loop
    c := '';
    for i in 1..6 loop
      c := c || substr(alphabet, 1 + floor(random() * length(alphabet))::int, 1);
    end loop;
    begin
      insert into public.teams (code, name, leader, created_by) values (c, nm, me, me) returning id into tid;
      exit;
    exception when unique_violation then
      -- try another code
    end;
  end loop;
  insert into public.team_members (user_id, team_id) values (me, tid);
  perform public.set_current_team(me, tid);
  return public.my_team();
end;
$function$
;;

CREATE OR REPLACE FUNCTION public.help_build(p_owner uuid, p_building text, p_x integer, p_y integer)
 RETURNS bigint
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public'
AS $function$
declare
  me uuid := auth.uid();
  new_id bigint;
begin
  if me is null then raise exception 'not_signed_in'; end if;
  if me = p_owner or not public.are_friends(me, p_owner) then raise exception 'not_friends'; end if;
  if not public.can_help_build(p_owner, me) then raise exception 'build_not_allowed'; end if;
  if public.is_blocked(me, p_owner) then raise exception 'blocked'; end if;
  if p_building !~ '^[A-Z0-9_]{1,40}$' then raise exception 'bad_building'; end if;
  if p_x not between -500 and 500 or p_y not between -500 and 500 then raise exception 'bad_tile'; end if;
  if public.help_build_left(p_owner) <= 0 then if not public.admin_free(me) then raise exception 'help_limit'; end if; end if;
  if (select count(*) from public.build_contributions where owner = p_owner and applied_at is null) >= 30 then
    if not public.admin_free(me) then raise exception 'too_many_waiting'; end if;
  end if;
  insert into public.build_contributions (owner, builder, building, x, y)
  values (p_owner, me, p_building, p_x, p_y) returning id into new_id;
  return new_id;
end;
$function$
;;

CREATE OR REPLACE FUNCTION public.join_study_room(p_code text)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public'
AS $function$
declare
  me uuid := auth.uid();
  r public.study_rooms;
  cur bigint;
  cap int;
begin
  perform public.study_room_guard(me);
  perform public.study_rooms_tidy();
  select * into r from public.study_rooms
   where code = upper(trim(coalesce(p_code, ''))) and closed_at is null;
  if r.id is null then raise exception 'room_not_found'; end if;
  select room_id into cur from public.study_room_members where user_id = me;
  if cur = r.id then return public.study_room_view(r.id, me); end if;
  if r.team_id is not null and not exists (select 1 from public.team_members where user_id = me and team_id = r.team_id) then
    raise exception 'team_room_only';
  end if;
  if r.team_id is null then cap := 8; else cap := public.team_max(r.team_id); end if;
  if (select count(*) from public.study_room_members where room_id = r.id) >= cap then if not public.admin_free(me) then raise exception 'room_full'; end if; end if;
  perform public.leave_study_room();
  insert into public.study_room_members (user_id, room_id) values (me, r.id);
  return public.study_room_view(r.id, me);
end;
$function$
;;

CREATE OR REPLACE FUNCTION public.join_team(p_code text)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public'
AS $function$
declare
  me uuid := auth.uid();
  t public.teams;
begin
  perform public.study_room_guard(me);
  select * into t from public.teams where code = upper(trim(coalesce(p_code, ''))) and closed_at is null;
  if t.id is null then raise exception 'team_not_found'; end if;
  if exists (select 1 from public.team_members where user_id = me and team_id = t.id) then
    perform public.set_current_team(me, t.id);
    return public.my_team();
  end if;
  if (select count(*) from public.team_members where user_id = me) >= public.team_limit() then if not public.admin_free(me) then raise exception 'team_limit'; end if; end if;
  perform public.team_guard(t.id);
  if not t.open_join then raise exception 'team_not_open'; end if;
  perform 1 from public.teams where id = t.id for update;
  if (select count(*) from public.team_members where team_id = t.id) >= public.team_max(t.id) then if not public.admin_free(me) then raise exception 'team_full'; end if; end if;
  insert into public.team_members (user_id, team_id) values (me, t.id);
  perform public.set_current_team(me, t.id);
  return public.my_team();
end;
$function$
;;

CREATE OR REPLACE FUNCTION public.new_team_study_room(p_name text)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public'
AS $function$
declare
  me uuid := auth.uid();
  t public.teams;
  rid bigint;
  room jsonb;
begin
  perform public.study_room_guard(me);
  select * into t from public.teams where id = public.current_team(me);
  if t.id is null then raise exception 'not_in_team'; end if;
  perform public.team_guard(t.id);
  perform 1 from public.teams where id = t.id for update;
  perform public.study_rooms_tidy();
  if (select count(*) from public.study_rooms s
       where s.team_id = t.id and s.closed_at is null
         and exists (select 1 from public.study_room_members m where m.room_id = s.id)) >= public.team_room_limit(t.id) then
    if not public.admin_free(me) then raise exception 'team_rooms_full'; end if;
  end if;
  room := public.create_study_room(coalesce(nullif(trim(coalesce(p_name, '')), ''), t.name));
  update public.study_rooms set team_id = t.id where code = room->>'code' returning id into rid;
  return public.study_room_view(rid, me);
end;
$function$
;;

CREATE OR REPLACE FUNCTION public.open_team_study_room()
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public'
AS $function$
declare
  me uuid := auth.uid();
  t public.teams;
  rid bigint;
  room jsonb;
begin
  perform public.study_room_guard(me);
  select * into t from public.teams where id = public.current_team(me);
  if t.id is null then raise exception 'not_in_team'; end if;
  perform public.team_guard(t.id);
  perform public.study_rooms_tidy();
  select s.id into rid from public.study_rooms s
   where s.team_id = t.id and s.closed_at is null
     and exists (select 1 from public.study_room_members m where m.room_id = s.id)
   order by s.created_at desc limit 1;
  if rid is not null then
    if not exists (select 1 from public.study_room_members where user_id = me and room_id = rid) then
      if (select count(*) from public.study_room_members where room_id = rid) >= public.team_max(t.id) then if not public.admin_free(me) then raise exception 'room_full'; end if; end if;
      perform public.leave_study_room();
      insert into public.study_room_members (user_id, room_id) values (me, rid);
    end if;
    return public.study_room_view(rid, me);
  end if;
  room := public.create_study_room(t.name);
  update public.study_rooms set team_id = t.id where code = room->>'code' returning id into rid;
  return public.study_room_view(rid, me);
end;
$function$
;;

CREATE OR REPLACE FUNCTION public.post_island_message(p_owner uuid, p_body text)
 RETURNS bigint
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public'
AS $function$
declare
  me uuid := auth.uid();
  clean text := btrim(regexp_replace(coalesce(p_body, ''), '\s+', ' ', 'g'));
  new_id bigint;
begin
  if me is null then raise exception 'not_signed_in'; end if;
  if me <> p_owner and not public.are_friends(me, p_owner) then raise exception 'not_friends'; end if;
  if me <> p_owner and public.is_blocked(me, p_owner) then raise exception 'blocked'; end if;
  if char_length(clean) = 0 then raise exception 'empty_message'; end if;
  if char_length(clean) > 80 then raise exception 'message_too_long'; end if;
  if not public.name_ok(clean) then raise exception 'bad_words'; end if;
  if public.message_has_contact(clean) then raise exception 'has_link'; end if;
  if (select count(*) from public.island_messages
       where author = me and created_at > now() - interval '1 day') >= 20 then
    if not public.admin_free(me) then raise exception 'message_limit'; end if;
  end if;
  insert into public.island_messages (owner, author, body) values (p_owner, me, clean) returning id into new_id;
  return new_id;
end;
$function$
;;

CREATE OR REPLACE FUNCTION public.redeem_gift_code(p_code text)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public'
AS $function$
declare
  me uuid := auth.uid();
  c public.gift_codes;
begin
  if me is null then raise exception 'not_signed_in'; end if;
  -- Guessing codes: at most 10 wrong tries an hour per account.
  if (select count(*) from public.gift_code_misses where user_id = me and at > now() - interval '1 hour') >= 10 then
    if not public.admin_free(me) then raise exception 'code_too_many_tries'; end if;
  end if;
  select * into c from public.gift_codes where code = trim(p_code)::citext for update;
  if c.code is null or not c.active then
    -- Returned, not raised: an error would also undo the miss being counted.
    insert into public.gift_code_misses (user_id) values (me);
    return jsonb_build_object('error', 'code_not_found');
  end if;
  if (c.starts_at is not null and now() < c.starts_at) or (c.ends_at is not null and now() > c.ends_at) then
    raise exception 'code_expired';
  end if;
  if exists (select 1 from public.gift_code_redemptions r where r.code = c.code and r.user_id = me) then
    raise exception 'code_already_used';
  end if;
  if c.max_uses is not null and c.uses >= c.max_uses then raise exception 'code_used_up'; end if;
  insert into public.gift_code_redemptions (code, user_id) values (c.code, me);
  update public.gift_codes set uses = uses + 1 where code = c.code;
  return jsonb_build_object('code', c.code::text) || c.reward;
end;
$function$
;;

CREATE OR REPLACE FUNCTION public.report_player(p_username text, p_reason text)
 RETURNS void
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public'
AS $function$
declare
  me uuid := auth.uid();
  them uuid;
begin
  if me is null then raise exception 'not_signed_in'; end if;
  if p_reason not in ('name', 'island', 'other') then raise exception 'bad_reason'; end if;
  select id into them from public.profiles where username = lower(trim(p_username));
  if them is null then raise exception 'user_not_found'; end if;
  if them = me then raise exception 'cannot_report_self'; end if;
  if (select count(*) from public.player_reports
       where reporter = me and created_at > now() - interval '1 day') >= 20 then
    if not public.admin_free(me) then raise exception 'too_many_reports'; end if;
  end if;
  insert into public.player_reports (reporter, target, reason, seen_name, seen_island)
  select me, them, p_reason, public.player_name(them), coalesce(s.island_name, p.island_name)
    from public.profiles p left join public.saves s on s.user_id = p.id
   where p.id = them
  on conflict do nothing;
end;
$function$
;;

CREATE OR REPLACE FUNCTION public.request_best_friend(p_friend uuid)
 RETURNS text
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public'
AS $function$
declare
  me uuid := auth.uid();
  row public.best_friends;
begin
  if me is null then raise exception 'not_signed_in'; end if;
  if not public.are_friends(me, p_friend) then raise exception 'not_friends'; end if;
  if public.is_blocked(me, p_friend) then raise exception 'blocked'; end if;
  select * into row from public.best_friends
   where least(requester, addressee) = least(me, p_friend) and greatest(requester, addressee) = greatest(me, p_friend);
  if row.id is null then
    if (select count(*) from public.best_friends where me in (requester, addressee)) >= 3 then
      if not public.admin_free(me) then raise exception 'too_many_best_friends'; end if;
    end if;
    if (select count(*) from public.best_friends where p_friend in (requester, addressee)) >= 3 then
      raise exception 'their_best_friends_full';
    end if;
    insert into public.best_friends (requester, addressee) values (me, p_friend);
    return 'requested';
  elsif row.status = 'accepted' then
    return 'already';
  elsif row.addressee = me then
    update public.best_friends set status = 'accepted', accepted_at = now() where id = row.id;
    return 'accepted';
  else
    return 'already';
  end if;
end;
$function$
;;

CREATE OR REPLACE FUNCTION public.send_feedback(p_kind text, p_body text, p_install_id text, p_app_version text, p_android integer, p_device text, p_crash text DEFAULT NULL::text)
 RETURNS void
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public'
AS $function$
declare body text := trim(coalesce(p_body, ''));
begin
  if p_kind not in ('bug', 'idea') then raise exception 'bad_feedback'; end if;
  if char_length(body) = 0 then raise exception 'empty_feedback'; end if;
  if p_install_id is null or char_length(p_install_id) not between 1 and 64 then raise exception 'bad_feedback'; end if;
  -- The install id comes from the caller, so the limits that hold are the ones for everybody:
  -- 100 an hour and 5,000 kept, so nobody can fill the database.
  -- 0.85.9: 停權中的帳號（不管哪一種）不能送；登入的帳號一天最多 3 則（一直刷回饋換謝禮的情況）。
  if auth.uid() is not null and public.banned_kind(auth.uid()) is not null then raise exception 'account_banned'; end if;
  if auth.uid() is not null
     and (select count(*) from public.feedback where user_id = auth.uid() and created_at > now() - interval '1 day') >= 3 then
    if not public.admin_free(auth.uid()) then raise exception 'too_many_feedback'; end if;
  end if;
  if (select count(*) from public.feedback where install_id = p_install_id and created_at > now() - interval '1 day') >= 10
     or (select count(*) from public.feedback where created_at > now() - interval '1 hour') >= 100
     or (select count(*) from public.feedback) >= 5000 then
    if not public.admin_free(auth.uid()) then raise exception 'too_many_feedback'; end if;
  end if;
  insert into public.feedback (kind, body, user_id, install_id, app_version, android, device, crash)
  values (p_kind, left(body, 2000), auth.uid(), p_install_id, left(coalesce(p_app_version, '?'), 40),
          coalesce(p_android, 0), left(coalesce(p_device, '?'), 120), nullif(left(p_crash, 8000), ''));
end;
$function$
;;

CREATE OR REPLACE FUNCTION public.send_friend_request(p_username text)
 RETURNS text
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public'
AS $function$
declare
  me uuid := auth.uid();
  them uuid;
  row public.friendships;
begin
  if me is null then raise exception 'not_signed_in'; end if;
  select id into them from public.profiles where username = lower(trim(p_username));
  if them is null then raise exception 'user_not_found'; end if;
  if them = me then raise exception 'cannot_add_self'; end if;
  select * into row from public.friendships
   where least(requester, addressee) = least(me, them) and greatest(requester, addressee) = greatest(me, them);
  if row.id is null then
    if (select count(*) from public.friendships where me in (requester, addressee)) >= 200 then
      if not public.admin_free(me) then raise exception 'too_many_friends'; end if;
    end if;
    insert into public.friendships (requester, addressee) values (me, them);
    return 'requested';
  elsif row.status = 'accepted' then
    return 'already';
  elsif row.addressee = me then
    update public.friendships set status = 'accepted', accepted_at = now() where id = row.id;
    return 'accepted';
  else
    return 'already';
  end if;
end;
$function$
;;

CREATE OR REPLACE FUNCTION public.send_gift(p_to uuid, p_kind text, p_amount integer, p_items jsonb, p_token text)
 RETURNS bigint
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public'
AS $function$
declare
  me uuid := auth.uid();
  new_id bigint;
  total int;
  today date := (now() at time zone 'Asia/Taipei')::date;
begin
  if me is null then raise exception 'not_signed_in'; end if;
  if not public.are_friends(me, p_to) then raise exception 'not_friends'; end if;
  if p_kind in ('coins', 'diamonds', 'pack') then
    if p_kind = 'coins' and p_amount not between 1 and 1000 then raise exception 'bad_amount'; end if;
    if p_kind = 'diamonds' and p_amount not between 1 and 100 then raise exception 'bad_amount'; end if;
    if p_kind = 'pack' then
      if p_items is null or jsonb_typeof(p_items) <> 'array' or jsonb_array_length(p_items) not between 1 and 5 then
        raise exception 'bad_amount';
      end if;
      if exists (
        select 1 from jsonb_array_elements(p_items) e
         where coalesce(e->>'item', '') !~ '^[A-Z0-9_]{1,40}$'
            or jsonb_typeof(e->'n') <> 'number' or (e->>'n')::int not between 1 and 5
      ) then raise exception 'bad_amount'; end if;
      select sum((e->>'n')::int) into total from jsonb_array_elements(p_items) e;
      if total <> 5 then raise exception 'bad_amount'; end if;
      p_amount := 5;
    else
      p_items := null;
    end if;
    p_token := null;
    -- Flagged saves (schema.sql) can't send free gifts, except admins' (gift_admin.sql): their
    -- saves are flagged by the level test tool, and they stay off the leaderboard by role anyway.
    if exists (select 1 from public.saves s where s.user_id = me and s.flagged)
       and not exists (select 1 from public.profiles pr where pr.id = me and pr.role = 'admin') then
      raise exception 'gift_blocked';
    end if;
    -- One free gift a day; the lock keeps two at once from both getting through.
    perform pg_advisory_xact_lock(hashtext('gift:' || me::text));
    if exists (
      select 1 from public.gifts
       where sender = me and kind in ('coins', 'diamonds', 'pack', 'item')
         and (created_at at time zone 'Asia/Taipei')::date = today
    ) then if not public.admin_free(me) then raise exception 'gift_limit'; end if; end if;
  elsif p_kind in ('membership', 'pass') then
    if p_token is null or length(p_token) not between 1 and 200 then raise exception 'bad_amount'; end if;
    if exists (select 1 from public.gifts where token = p_token) then raise exception 'gift_sent'; end if;
    if coalesce((select value from public.app_settings where key = 'verify_purchases'), 'off') = 'on'
       and not exists (
         select 1 from public.purchases
          where purchase_token = p_token and user_id = me and status = 'granted'
            and (product_id = 'gift_' || p_kind or product_id like 'gift_' || p_kind || '_off%')
       ) then
      raise exception 'purchase_unverified';
    end if;
    p_amount := 1;
    p_items := null;
  elsif p_kind = 'paid_pack' then
    -- 1.0.0 儲值禮物: a diamond or coin top-up bought for the friend, with the same Google Play
    -- product as buying it for yourself. p_items = [{"pack": "<top-up id>"}]; the recipient's app
    -- gives what that pack holds, so the amount never comes from the sender.
    if p_token is null or length(p_token) not between 1 and 200 then raise exception 'bad_amount'; end if;
    if p_items is null or jsonb_typeof(p_items) <> 'array' or jsonb_array_length(p_items) <> 1
       or coalesce(p_items->0->>'pack', '') not in (
         'diamonds_80', 'diamonds_330', 'diamonds_680', 'diamonds_1280', 'diamonds_3280', 'diamonds_6480',
         'coins_360', 'coins_720', 'coins_1440', 'coins_2880', 'coins_5400')
    then raise exception 'bad_amount'; end if;
    if exists (select 1 from public.gifts where token = p_token) then raise exception 'gift_sent'; end if;
    if coalesce((select value from public.app_settings where key = 'verify_purchases'), 'off') = 'on'
       and not exists (
         select 1 from public.purchases
          where purchase_token = p_token and user_id = me and status = 'granted'
            and (product_id = p_items->0->>'pack' or product_id like (p_items->0->>'pack') || '_off%')
       ) then
      raise exception 'purchase_unverified';
    end if;
    p_amount := 1;
    p_items := jsonb_build_array(jsonb_build_object('pack', p_items->0->>'pack'));
  elsif p_kind = 'raid' then
    -- 1.0.8: friends can't give each other raids any more (ones already sent can still be received;
    -- admins, gift codes and events still hand them out).
    raise exception 'raid_not_giftable';
  else
    raise exception 'bad_kind';
  end if;
  insert into public.gifts (sender, recipient, kind, amount, items, token)
  values (me, p_to, p_kind, p_amount, p_items, p_token)
  returning id into new_id;
  return new_id;
end;
$function$
;;

CREATE OR REPLACE FUNCTION public.set_team_vice(p_user uuid, p_on boolean)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public'
AS $function$
declare
  me uuid := auth.uid();
  tid bigint;
begin
  perform public.study_room_guard(me);
  select t.id into tid from public.teams t where t.id = public.current_team(me) and t.leader = me;
  if tid is null then raise exception 'not_leader'; end if;
  perform public.team_guard(tid);
  if p_user is null or p_user = me or not exists (select 1 from public.team_members where user_id = p_user and team_id = tid) then
    raise exception 'not_in_team';
  end if;
  if coalesce(p_on, false) then
    if not public.team_has_card(tid) then raise exception 'needs_team_card'; end if;
    perform 1 from public.teams where id = tid for update;
    if (select count(*) from public.team_members where team_id = tid and vice and user_id <> p_user) >= 2 then
      if not public.admin_free(me) then raise exception 'too_many_vice'; end if;
    end if;
  end if;
  update public.team_members set vice = coalesce(p_on, false) where user_id = p_user and team_id = tid;
  return public.my_team();
end;
$function$
;;

CREATE OR REPLACE FUNCTION public.raid_apply_hit(p_raid bigint, p_user uuid, p_key text, p_damage integer)
 RETURNS team_raids
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public'
AS $function$
declare
  r public.team_raids;
  today int;
  credit int;
begin
  select coalesce(sum(minutes), 0) into today from public.team_raid_hits
   where user_id = p_user and raid_id = p_raid and at > now() - interval '1 day';
  credit := case when public.admin_free(p_user) then greatest(0, least(coalesce(p_damage, 0), 240))
                 else greatest(0, least(coalesce(p_damage, 0), 240, public.raid_day_cap() - today)) end;
  insert into public.team_raid_hits (user_id, session_key, raid_id, minutes) values (p_user, p_key, p_raid, credit)
    on conflict do nothing;
  if not found then
    select * into r from public.team_raids where id = p_raid;
    return r;
  end if;
  update public.team_raids set done = done + credit,
         won_at = case when won_at is not null then won_at when done + credit >= hp then now() else null end,
         rage = case when rage_max > 0 then rage + credit else 0 end
   where id = p_raid returning * into r;
  -- Its rage is full: a 大招 at the whole team (not once it is beaten).
  while r.rage_max > 0 and r.rage >= r.rage_max loop
    update public.team_raids set rage = rage - rage_max, ults = ults + 1 where id = r.id returning * into r;
    if r.won_at is null then
      insert into public.team_raid_events (raid_id, kind, n, at) values (r.id, 'ult', r.ults, now()) on conflict do nothing;
    end if;
  end loop;
  return r;
end;
$function$
;;

CREATE OR REPLACE FUNCTION public.claim_cofocus(p_friend uuid, p_day date)
 RETURNS integer
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public'
AS $function$
declare
  me uuid := auth.uid();
  today_tw date := (now() at time zone 'Asia/Taipei')::date;
  mins int;
begin
  if me is null then raise exception 'not_signed_in'; end if;
  if p_day is null or p_day < today_tw - 1 or p_day > today_tw then return 0; end if;
  if not public.are_friends(me, p_friend) then return 0; end if;
  select o.minutes into mins from public.cofocus_overlaps(me, p_friend, p_day) o where o.day = p_day;
  if mins is null then return 0; end if;
  -- At most 3 friends a day.
  if (select count(*) from public.cofocus_claims c where c.user_id = me and c.day = p_day) >= 3 and not public.admin_free(me) then return 0; end if;
  begin
    insert into public.cofocus_claims (user_id, friend, day, minutes) values (me, p_friend, p_day, least(mins, 240));
  exception when unique_violation then
    return 0;
  end;
  perform public.bond_add(me, p_friend, 'together', 10, p_day);
  return least(mins, 240);
end;
$function$;

-- 1.0.10：「免費取得」（取代原本的無限資源）：開關開著時，App 的付費按鈕不經過 Google Play。
-- 只在本機發放的（鑽石、金幣、禮包、島主月卡、通行證）不用伺服器；伺服器要查購買紀錄的
-- （送朋友的島主月卡／通行證／儲值禮物、副本券）在這裡記一筆 0 元、store = 'admin_free' 的購買，
-- 營收和訂閱統計都不會算到。
create or replace function public.admin_free_purchase(p_product text, p_token text)
returns boolean language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
begin
  if me is null then raise exception 'not_signed_in'; end if;
  if not public.admin_free(me) then raise exception 'not_admin'; end if;
  if p_token is null or p_token !~ '^admin-[0-9a-f-]{36}$' then raise exception 'bad_token'; end if;
  if p_product not in ('gift_membership', 'gift_pass', 'raid_ticket',
                       'diamonds_80', 'diamonds_330', 'diamonds_680', 'diamonds_1280', 'diamonds_3280', 'diamonds_6480',
                       'coins_360', 'coins_720', 'coins_1440', 'coins_2880', 'coins_5400') then
    raise exception 'bad_product';
  end if;
  insert into public.purchases (user_id, product_id, price_twd, store, purchase_token, status)
  values (me, p_product, 0, 'admin_free', p_token, 'granted')
  on conflict (purchase_token) do nothing;
  return true;
end;
$$;
revoke all on function public.admin_free_purchase(text, text) from public, anon;
grant execute on function public.admin_free_purchase(text, text) to authenticated;
