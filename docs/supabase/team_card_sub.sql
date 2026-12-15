-- =====================================================================================
-- 孤島求生 1.0.1：群島月卡改成每月自動續訂的 Google Play 訂閱（商品 archipelago_card，
-- 基本方案 monthly，NT$400）。要先跑過 teams.sql（1.0.0）。可以重複執行。
--
-- 規則：
--   - 一個人訂閱，全隊享有；每次扣款（第一個月、每次續訂）記一筆 purchases（"token#訂單"，
--     expires_at = 這期付到哪天）。
--   - 月卡跟著「第一次訂閱時的團隊」。付款的人離開、被踢出或團隊解散：伺服器排進
--     team_card_cancels，edge function team-cards 會向 Google 取消續訂（不退款），
--     團隊的月卡用到他最後付費的那一期結束；之後的續訂不會再算給任何團隊。
--   - 還在續訂中的月卡多留 1 天緩衝（Google 續訂扣款可能晚幾小時）；取消、離隊後就只到
--     付費那天。
--   - 舊的一次性 team_card（1.0.0 內部測試買的）照舊有效。
-- =====================================================================================

alter table public.purchases add column if not exists expires_at timestamptz;

alter table public.team_cards add column if not exists sub_token  text;
alter table public.team_cards add column if not exists paid_until timestamptz;
alter table public.team_cards add column if not exists auto_renew boolean not null default false;
alter table public.team_cards add column if not exists checked_at timestamptz;
create unique index if not exists team_cards_sub on public.team_cards (sub_token) where sub_token is not null;

-- Subscriptions to stop renewing (payer left the team, was kicked, or the team is gone).
-- No foreign keys: the team or the account may already be deleted.
create table if not exists public.team_card_cancels (
  sub_token    text primary key,
  user_id      uuid,
  team_id      bigint,
  reason       text not null,
  requested_at timestamptz not null default now(),
  done_at      timestamptz,
  tries        int not null default 0,
  last_error   text
);
alter table public.team_card_cancels enable row level security;
revoke all on public.team_card_cancels from anon, authenticated;

-- How long a card that still renews stays on past its paid day (Google may charge a few hours late).
create or replace function public.team_card_grace() returns interval language sql immutable as $$ select interval '1 day' $$;

-- A 群島月卡 bought on Google Play (verify-purchase recorded it). One-time team_card (1.0.0):
-- 30 days after any card still on. Subscription archipelago_card (1.0.1): p_token is
-- "<subscription token>#<order>"; the first order starts the card for the buyer's team, later
-- orders extend that same card while the buyer is still in that team. Safe to call again.
create or replace function public.activate_team_card(p_token text)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  tid bigint;
  pu public.purchases;
  c public.team_cards;
  st timestamptz;
  base text;
  paid timestamptz;
begin
  perform public.study_room_guard(me);
  select * into pu from public.purchases where purchase_token = p_token;
  if pu.id is null or pu.user_id <> me or pu.status <> 'granted'
     or pu.product_id !~ '^(team_card(_off[0-9]{2})?|archipelago_card)$' then
    raise exception 'no_team_card';
  end if;

  if pu.product_id = 'archipelago_card' then
    base := split_part(p_token, '#', 1);
    paid := coalesce(pu.expires_at, pu.created_at + interval '30 days');
    select * into c from public.team_cards where sub_token = base for update;
    if c.id is not null then
      -- A renewal: only for the team it was bought for, while the buyer is still in it.
      if exists (select 1 from public.team_card_cancels x where x.sub_token = base)
         or not exists (select 1 from public.team_members m where m.team_id = c.team_id and m.user_id = me) then
        raise exception 'team_card_left';
      end if;
      update public.team_cards
         set paid_until = greatest(coalesce(paid_until, paid), paid),
             auto_renew = true,
             ends_at = greatest(ends_at, greatest(coalesce(paid_until, paid), paid) + public.team_card_grace())
       where id = c.id;
      return public.team_view(c.team_id, me);
    end if;
    if exists (select 1 from public.team_card_cancels x where x.sub_token = base) then raise exception 'team_card_left'; end if;
    select team_id into tid from public.team_members where user_id = me;
    if tid is null then raise exception 'not_in_team'; end if;
    perform public.team_guard(tid);
    perform 1 from public.teams where id = tid for update;
    insert into public.team_cards (team_id, bought_by, purchase_token, sub_token, days, starts_at, paid_until, ends_at, auto_renew, checked_at)
    values (tid, me, p_token, base, 30, now(), paid, paid + public.team_card_grace(), true, now());
    return public.team_view(tid, me);
  end if;

  select team_id into tid from public.team_cards where purchase_token = p_token;
  if tid is not null then return public.team_view(tid, me); end if;
  select team_id into tid from public.team_members where user_id = me;
  if tid is null then raise exception 'not_in_team'; end if;
  perform public.team_guard(tid);
  perform 1 from public.teams where id = tid for update;
  st := greatest(now(), coalesce(public.team_card_until(tid), now()));
  insert into public.team_cards (team_id, bought_by, purchase_token, days, starts_at, ends_at)
  values (tid, me, p_token, 30, st, st + interval '30 days');
  return public.team_view(tid, me);
end;
$$;
revoke all on function public.activate_team_card(text) from public, anon;
grant execute on function public.activate_team_card(text) to authenticated;

-- The buyer left the team (left, kicked, or the team was disbanded): stop the renewals, and
-- the card lasts to the end of what was paid.
create or replace function public.team_card_member_left()
returns trigger language plpgsql security definer set search_path = public as $$
begin
  insert into public.team_card_cancels (sub_token, user_id, team_id, reason)
  select c.sub_token, old.user_id, old.team_id, 'left'
    from public.team_cards c
   where c.team_id = old.team_id and c.bought_by = old.user_id and c.sub_token is not null
  on conflict (sub_token) do nothing;
  update public.team_cards
     set auto_renew = false, ends_at = least(ends_at, coalesce(paid_until, ends_at))
   where team_id = old.team_id and bought_by = old.user_id and sub_token is not null;
  return old;
end;
$$;
revoke all on function public.team_card_member_left() from public, anon, authenticated;
drop trigger if exists team_card_member_left on public.team_members;
create trigger team_card_member_left after delete on public.team_members
  for each row execute function public.team_card_member_left();

-- A subscription card deleted with its team: stop the renewals too.
create or replace function public.team_card_gone()
returns trigger language plpgsql security definer set search_path = public as $$
begin
  if old.sub_token is not null then
    insert into public.team_card_cancels (sub_token, user_id, team_id, reason)
    values (old.sub_token, old.bought_by, old.team_id, 'team_gone')
    on conflict (sub_token) do nothing;
  end if;
  return old;
end;
$$;
revoke all on function public.team_card_gone() from public, anon, authenticated;
drop trigger if exists team_card_gone on public.team_cards;
create trigger team_card_gone before delete on public.team_cards
  for each row execute function public.team_card_gone();

-- For the team-cards edge function (service role only) ---------------------------------

-- Subscription cards to ask Google about: about to run out, or not checked for a day.
create or replace function public.team_card_due()
returns table (sub_token text) language sql stable security definer set search_path = public as $$
  select c.sub_token from public.team_cards c
   where c.sub_token is not null
     and c.ends_at > now() - interval '3 days'
     and not exists (select 1 from public.team_card_cancels x where x.sub_token = c.sub_token and x.done_at is not null
                       and c.ends_at < now())
     and (c.checked_at is null or c.checked_at < now() - interval '1 day'
          or (c.auto_renew and c.paid_until < now() + interval '6 hours'))
   order by c.paid_until nulls first
   limit 200;
$$;

-- What Google says about a subscription card now: p_paid (paid up to p_paid_until), its
-- latest order and price (recorded once in purchases), and whether it still renews.
create or replace function public.team_card_sync(p_sub text, p_paid boolean, p_order text, p_paid_until timestamptz, p_auto boolean, p_price int)
returns text language plpgsql security definer set search_path = public as $$
declare
  c public.team_cards;
  stays boolean;
  until timestamptz;
begin
  select * into c from public.team_cards where sub_token = p_sub for update;
  if c.id is null then return 'unknown'; end if;
  stays := c.bought_by is not null
       and exists (select 1 from public.team_members m where m.team_id = c.team_id and m.user_id = c.bought_by)
       and not exists (select 1 from public.team_card_cancels x where x.sub_token = p_sub);
  if p_paid and p_order is not null and c.bought_by is not null then
    insert into public.purchases (user_id, product_id, price_twd, store, purchase_token, status, expires_at)
    values (c.bought_by, 'archipelago_card', greatest(p_price, 0), 'google_play', p_sub || '#' || p_order, 'granted', p_paid_until)
    on conflict (purchase_token) do nothing;
  end if;
  if p_paid and stays then
    until := greatest(coalesce(c.paid_until, p_paid_until), p_paid_until);
    update public.team_cards
       set paid_until = until, auto_renew = p_auto,
           ends_at = until + case when p_auto then public.team_card_grace() else interval '0' end,
           checked_at = now()
     where id = c.id;
    return case when p_auto then 'renewing' else 'cancelled' end;
  end if;
  update public.team_cards
     set auto_renew = false, ends_at = least(ends_at, coalesce(paid_until, ends_at)), checked_at = now()
   where id = c.id;
  if p_paid and not stays and c.bought_by is not null then
    insert into public.team_card_cancels (sub_token, user_id, team_id, reason)
    values (p_sub, c.bought_by, c.team_id, 'left') on conflict (sub_token) do nothing;
  end if;
  return case when p_paid then 'left' else 'ended' end;
end;
$$;

-- Cancellations to send to Google, and marking them sent.
create or replace function public.team_card_cancels_due()
returns table (sub_token text) language sql stable security definer set search_path = public as $$
  select x.sub_token from public.team_card_cancels x where x.done_at is null and x.tries < 20 order by x.requested_at limit 100;
$$;

create or replace function public.team_card_cancel_result(p_sub text, p_ok boolean, p_error text)
returns void language sql security definer set search_path = public as $$
  update public.team_card_cancels
     set done_at = case when p_ok then now() else done_at end,
         tries = tries + case when p_ok then 0 else 1 end,
         last_error = case when p_ok then null else left(p_error, 300) end
   where sub_token = p_sub;
$$;

revoke all on function public.team_card_due() from public, anon, authenticated;
revoke all on function public.team_card_sync(text, boolean, text, timestamptz, boolean, int) from public, anon, authenticated;
revoke all on function public.team_card_cancels_due() from public, anon, authenticated;
revoke all on function public.team_card_cancel_result(text, boolean, text) from public, anon, authenticated;
grant execute on function public.team_card_due() to service_role;
grant execute on function public.team_card_sync(text, boolean, text, timestamptz, boolean, int) to service_role;
grant execute on function public.team_card_cancels_due() to service_role;
grant execute on function public.team_card_cancel_result(text, boolean, text) to service_role;

-- The team as the app sees it: the card now says whether it renews and who pays.
-- 1.0.5：一個團隊同時最多開幾間讀書室：免費 3 間，有群島月卡 5 間。
create or replace function public.team_room_limit(p_team bigint)
returns int language sql stable security definer set search_path = public as $$
  select case when public.team_has_card(p_team) then 5 else 3 end;
$$;

create or replace function public.team_view(p_team bigint, p_me uuid)
returns jsonb language plpgsql stable security definer set search_path = public as $$
declare
  t public.teams;
  r public.team_raids;
  rm public.study_rooms;
  card boolean;
  days int;
begin
  select * into t from public.teams where id = p_team;
  if t.id is null then return null; end if;
  select * into r from public.team_raids where team_id = t.id and created_at > now() - interval '14 days'
   order by created_at desc limit 1;
  card := public.team_has_card(t.id);
  days := case when card then 30 else 7 end;
  select * into rm from public.study_rooms s
   where s.team_id = t.id and s.closed_at is null
     and exists (select 1 from public.study_room_members m where m.room_id = s.id)
   order by s.created_at desc limit 1;
  return jsonb_build_object(
    'code', t.code,
    'name', t.name,
    'mine', t.leader = p_me,
    'members', coalesce((
      select jsonb_agg(jsonb_build_object(
               'id', m.user_id,
               'name', coalesce(nullif(p.display_name, ''), p.username::text, '島民'),
               'username', p.username,
               'me', m.user_id = p_me,
               'leader', m.user_id = t.leader,
               'vice', m.vice and card,
               'raid', case when r.id is null then 0 else coalesce(
                  (select sum(h.minutes)::int from public.team_raid_hits h where h.raid_id = r.id and h.user_id = m.user_id), 0) end,
               -- 專注紀錄: only one's own, unless the leader lets the team see each other's.
               'focus', case when m.user_id = p_me or t.show_focus then jsonb_build_object(
                  'today', coalesce((select sum(f.minutes)::int from public.team_focus f where f.user_id = m.user_id and f.team_id = t.id
                                       and f.started_at >= date_trunc('day', now() at time zone 'Asia/Taipei') at time zone 'Asia/Taipei'), 0),
                  'week', coalesce((select sum(f.minutes)::int from public.team_focus f where f.user_id = m.user_id and f.team_id = t.id
                                      and f.started_at > now() - interval '7 days'), 0),
                  'month', case when card then coalesce((select sum(f.minutes)::int from public.team_focus f where f.user_id = m.user_id and f.team_id = t.id
                                      and f.started_at > now() - interval '30 days'), 0) else null end,
                  'sessions', coalesce((select jsonb_agg(jsonb_build_object('at', (extract(epoch from x.started_at) * 1000)::bigint, 'minutes', x.minutes) order by x.started_at desc)
                                 from (select f.started_at, f.minutes from public.team_focus f where f.user_id = m.user_id and f.team_id = t.id
                                        and f.started_at > now() - make_interval(days => days) order by f.started_at desc limit case when card then 30 else 10 end) x), '[]'::jsonb)
                ) else null end
             ) order by m.joined_at)
        from public.team_members m
        left join public.profiles p on p.id = m.user_id
       where m.team_id = t.id
         and (m.user_id = p_me or not public.is_blocked(p_me, m.user_id))
    ), '[]'::jsonb),
    'room', case when rm.id is null then null else jsonb_build_object(
      'code', rm.code,
      'name', rm.name,
      'members', (select count(*) from public.study_room_members m where m.room_id = rm.id),
      'focusing', (select count(*) from public.study_room_members m where m.room_id = rm.id and m.state = 'focus' and m.focus_until > now())
    ) end,
    -- 1.0.5：團隊可以同時開好幾間讀書室（免費 3 間、有群島月卡 5 間）；'room' 留給舊版 App。
    'rooms', coalesce((select jsonb_agg(jsonb_build_object(
        'code', s.code,
        'name', s.name,
        'members', (select count(*) from public.study_room_members m where m.room_id = s.id),
        'focusing', (select count(*) from public.study_room_members m where m.room_id = s.id and m.state = 'focus' and m.focus_until > now())
      ) order by s.created_at)
       from public.study_rooms s
      where s.team_id = t.id and s.closed_at is null
        and exists (select 1 from public.study_room_members m where m.room_id = s.id)), '[]'::jsonb),
    'room_limit', public.team_room_limit(t.id),
    'raid', case when r.id is null then null else public.raid_json(r, p_me) end,
    'unclaimed', coalesce((
      select jsonb_agg(jsonb_build_object('id', x.id, 'kind', x.kind,
               -- 1.0.6: the full reward needs 5% of the HP (raid_full_need); under it, the consolation.
               'won', x.won_at is not null and x.mins >= public.raid_full_need(x.hp),
               'team_won', x.won_at is not null, 'need', public.raid_full_need(x.hp), 'minutes', x.mins) order by x.id)
        from (
          select tr.id, tr.kind, tr.won_at, tr.hp, sum(h.minutes)::int as mins
            from public.team_raids tr
            join public.team_raid_hits h on h.raid_id = tr.id and h.user_id = p_me
           where (tr.won_at is not null or tr.ends_at <= now())
             and tr.started_at > now() - interval '60 days'
             and not exists (select 1 from public.team_raid_claims c where c.raid_id = tr.id and c.user_id = p_me)
           group by tr.id
          having sum(h.minutes) > 0
        ) x
    ), '[]'::jsonb),
    'tickets', public.raid_tickets(p_me),
    'notice', case when card then t.notice else '' end,
    'emblem', case when card then t.emblem else 0 end,
    'max', public.team_max(t.id),
    'show_focus', t.show_focus,
    'open', t.open_join,
    'raid_rule', t.raid_rule,
    'suspended', case when t.suspended_at is null then null else jsonb_build_object(
      'at', (extract(epoch from t.suspended_at) * 1000)::bigint, 'reason', coalesce(t.suspend_reason, '')) end,
    'card', (select case when u is null then null else jsonb_build_object(
               'until', (extract(epoch from u) * 1000)::bigint,
               -- 後台送的（bought_by 是 null）顯示「官方」。
               'by', coalesce((select case when c.bought_by is null then '官方' else public.player_name(c.bought_by) end
                                 from public.team_cards c where c.team_id = t.id and c.ends_at > now()
                                order by c.auto_renew desc, c.created_at desc limit 1), '官方'),
               -- 1.0.1: renewing by itself (a subscription), when it renews next, and whether I pay for it.
               'auto', exists (select 1 from public.team_cards c where c.team_id = t.id and c.auto_renew and c.ends_at > now()),
               'renews', (select (extract(epoch from max(c.paid_until)) * 1000)::bigint from public.team_cards c
                           where c.team_id = t.id and c.auto_renew and c.ends_at > now()),
               'payer', exists (select 1 from public.team_cards c where c.team_id = t.id and c.bought_by = p_me
                                 and c.sub_token is not null and c.ends_at > now()))
             end from public.team_card_until(t.id) u),
    'pass_month', (select c.month from public.team_pass_claims c where c.user_id = p_me and c.month = public.team_pass_month())
  );
end;
$$;
revoke all on function public.team_view(bigint, uuid) from public, anon, authenticated;
