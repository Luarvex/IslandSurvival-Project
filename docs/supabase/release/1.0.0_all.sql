-- =====================================================================================
-- 孤島求生 1.0.0：上架前要執行的全部 SQL，合成一個檔（Supabase → SQL Editor 貼上整份 → Run）
-- 由 docs/supabase/release/build_1_0_0.sh 產生，不要直接改這個檔；改原本的檔再重新產生。
-- 每一段都可以重複執行。前提：之前版本的 SQL（schema.sql、friends.sql、moderation.sql、
-- gift_admin.sql…）都已經執行過。
-- google_only.sql 的第 3 段（停用非 Google 帳號）是註解，不會執行：先看第 2 段列出的結果再決定。
-- 內容：
--   supabase/ops.sql
--   supabase/gift_topup.sql
--   supabase/study_rooms.sql
--   supabase/teams.sql
--   sql/admin_web.sql
--   sql/admin_saves.sql
--   sql/live_events.sql
--   sql/pass_themes.sql
--   sql/pass_seasons.sql
--   sql/surveys.sql
--   sql/comeback.sql
--   sql/revenue.sql
--   sql/admin_by_id.sql
--   sql/study_rooms_admin.sql
--   sql/teams_admin.sql
--   sql/member_trial.sql
--   sql/test_bots.sql
--   sql/account_sweep.sql
--   supabase/gift_member_fix.sql
--   supabase/glory.sql
--   supabase/google_only.sql
--   supabase/admin_no_limits.sql
--   supabase/focus_tags.sql
--   supabase/raid_join.sql
--   supabase/team_close_raids.sql
-- =====================================================================================


-- #####################################################################################
-- ##### supabase/ops.sql
-- #####################################################################################

-- 孤島求生：系統信件、停權、限時活動、管理員看玩家的島（競賽版 0.85.2；0.85.5 加上信件的編輯和刪除；
-- 2026/11 加上信件的排程寄送和多位收件人）
-- 在 Supabase SQL Editor 執行一次（要先執行過 schema.sql、roles.sql、friends.sql、moderation.sql）；可重複執行。
--
-- 這份是 App 會用到的部分（玩家讀信、領獎、查停權、讀活動）。管理員寄信、停權、開活動
-- 用管理後台網站（它的 admin_web.sql 要在這份之後執行）。
--
--   系統信件  admin_mail：寄給一位玩家（target）或全部玩家（target 是 null）。可以附獎勵
--            （和禮包碼一樣的格式：coins、diamonds、flags、items、buildings）。玩家打開 App
--            時收到信箱裡的一封信，有獎勵就自動入帳（每個帳號一次）。撤回後還沒收到的人不會
--            收到，信箱裡的那封也會被拿掉；已經領的獎勵不會收回。
--   停權      bans：'social' 不能加好友、送禮、留言、檢舉、幫忙蓋、一起專注；'full' 連雲端
--            存檔都不能上傳，App 會顯示停權畫面。until 是 null = 永久。
--   限時活動  live_events：'coins'（專注金幣 +percent%）、'xp'（專注經驗 +percent%）、
--            'shop_sale'（商店半價）。App 每次打開會讀，時間到自動開始和結束。
--   每日上線  daily_active：App 每次打開時記下「這個帳號今天有上線」，給管理後台算留存率。
--   無限資源  admin_prefs：管理員帳號試玩用，在管理後台打開或關掉；關掉時 App 會恢復原本的數量。

-- ---------------------------------------------------------------------------------------
-- 停權
-- ---------------------------------------------------------------------------------------
-- 管理員找人（1.0.0）：玩家 ID（可以帶 @）或帳號編號（uuid）都行。還沒設定玩家 ID 的帳號
-- 只能用帳號編號找。玩家 ID 最多 20 字、不會有「-」，所以兩種不會混淆。
-- ---------------------------------------------------------------------------------------
create or replace function public.admin_user_ref(p_ref text)
returns uuid language plpgsql stable security definer set search_path = public as $$
declare
  r text := lower(trim(trim(coalesce(p_ref, '')), '@'));
  u uuid;
begin
  if r ~ '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$' then
    select p.id into u from public.profiles p where p.id = r::uuid;
  elsif r <> '' then
    select p.id into u from public.profiles p where p.username = r;
  end if;
  return u;
end;
$$;
revoke all on function public.admin_user_ref(text) from public, anon, authenticated;

-- ---------------------------------------------------------------------------------------
create table if not exists public.bans (
  user_id        uuid primary key references auth.users (id) on delete cascade,
  kind           text not null check (kind in ('social', 'full')),
  reason         text not null default '' check (char_length(reason) <= 300),
  until          timestamptz,
  -- The save's leaderboard flag before the ban (a ban takes the player off the leaderboard).
  flagged_before boolean,
  created_by     uuid,
  created_at     timestamptz not null default now()
);
alter table public.bans enable row level security;  -- no policies: functions only

create or replace function public.banned_kind(p_user uuid)
returns text language sql stable security definer set search_path = public as $$
  select kind from public.bans where user_id = p_user and (until is null or until > now());
$$;
revoke all on function public.banned_kind(uuid) from public, anon, authenticated;

-- Who opened the app on which day (Taiwan time): one row per player per day, for the admins'
-- retention numbers. Written by my_status below, which the app calls each time it opens.
create table if not exists public.daily_active (
  user_id uuid not null references auth.users (id) on delete cascade,
  day     date not null,
  primary key (user_id, day)
);
create index if not exists daily_active_day on public.daily_active (day);
alter table public.daily_active enable row level security;

-- 0.85.2: 無限資源 for admin accounts trying the game out (管理後台 → App 設定). Off: the app puts
-- the admin's real balances back.
create table if not exists public.admin_prefs (
  user_id   uuid primary key references auth.users (id) on delete cascade,
  unlimited boolean not null default false
);
alter table public.admin_prefs enable row level security;

-- What the app reads each time it opens: the caller's ban (or null) and, for admins, whether
-- 無限資源 is on. Also notes that the caller is here today.
drop function if exists public.my_ban();
create or replace function public.my_status()
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  b jsonb;
begin
  if auth.uid() is null then return null; end if;
  -- Admin accounts trying the game out stay out of the retention numbers.
  if not public.is_admin() then
    insert into public.daily_active (user_id, day) values (auth.uid(), (now() at time zone 'Asia/Taipei')::date)
    on conflict do nothing;
  end if;
  select jsonb_build_object('kind', kind, 'reason', reason, 'until', until) into b
    from public.bans where user_id = auth.uid() and (until is null or until > now());
  return jsonb_build_object(
    'ban', b,
    'unlimited', public.is_admin() and coalesce((select a.unlimited from public.admin_prefs a where a.user_id = auth.uid()), false)
  );
end;
$$;
revoke all on function public.my_status() from public, anon;
grant execute on function public.my_status() to authenticated;

-- Social actions by a banned player fail with account_banned. A trigger on the tables those
-- actions write, so every function that writes them is covered (auth.uid() is the caller even
-- inside security definer functions).
create or replace function public.block_banned_social()
returns trigger language plpgsql security definer set search_path = public as $$
begin
  if auth.uid() is not null and public.banned_kind(auth.uid()) is not null then
    raise exception 'account_banned';
  end if;
  return new;
end;
$$;

-- A fully banned player's island can't be uploaded.
create or replace function public.block_banned_save()
returns trigger language plpgsql security definer set search_path = public as $$
begin
  if auth.uid() is not null and auth.uid() = new.user_id and public.banned_kind(new.user_id) = 'full' then
    raise exception 'account_banned';
  end if;
  return new;
end;
$$;

do $$
declare
  t text;
begin
  foreach t in array array['friendships', 'gifts', 'island_messages', 'player_reports', 'build_invites',
                           'build_contributions', 'cofocus_claims', 'build_permissions', 'bond_events', 'best_friends'] loop
    if to_regclass('public.' || t) is not null then
      execute format('drop trigger if exists %I on public.%I', t || '_banned', t);
      execute format('create trigger %I before insert on public.%I for each row execute function public.block_banned_social()', t || '_banned', t);
    end if;
  end loop;
end $$;
drop trigger if exists saves_banned on public.saves;
create trigger saves_banned before insert or update on public.saves
  for each row execute function public.block_banned_save();

-- ---------------------------------------------------------------------------------------
-- 系統信件
-- ---------------------------------------------------------------------------------------
create table if not exists public.admin_mail (
  id           bigint generated always as identity primary key,
  -- null: every player (with include_new, also accounts made after it was sent).
  target       uuid references auth.users (id) on delete cascade,
  title        text not null check (char_length(title) between 1 and 40),
  body         text not null check (char_length(body) between 1 and 2000),
  reward       jsonb check (reward is null or jsonb_typeof(reward) = 'object'),
  include_new  boolean not null default false,
  created_at   timestamptz not null default now(),
  expire_at    timestamptz,
  retracted_at timestamptz,
  created_by   uuid
);
create index if not exists admin_mail_target on public.admin_mail (target, created_at desc);
-- 0.85.5: a letter edited (players' copies update at their next sync) or deleted (it leaves
-- every 信箱 like a taken-back one, and the admin website stops listing it).
alter table public.admin_mail add column if not exists edited_at timestamptz;
alter table public.admin_mail add column if not exists deleted_at timestamptz;
create table if not exists public.admin_mail_claims (
  mail_id    bigint not null references public.admin_mail (id) on delete cascade,
  user_id    uuid   not null references auth.users (id) on delete cascade,
  claimed_at timestamptz not null default now(),
  primary key (mail_id, user_id)
);
alter table public.admin_mail enable row level security;
alter table public.admin_mail_claims enable row level security;

-- 2026/11: a letter can wait until send_at (null = right away), and can go to a list of players
-- (group_mail, with admin_mail_recipients) instead of one (target) or everyone.
alter table public.admin_mail add column if not exists send_at timestamptz;
alter table public.admin_mail add column if not exists group_mail boolean not null default false;
create table if not exists public.admin_mail_recipients (
  mail_id bigint not null references public.admin_mail (id) on delete cascade,
  user_id uuid   not null references auth.users (id) on delete cascade,
  primary key (mail_id, user_id)
);
create index if not exists admin_mail_recipients_user on public.admin_mail_recipients (user_id);
alter table public.admin_mail_recipients enable row level security;

-- Whether letter [m] is for player [u]: theirs, one of its list, or everyone's (delivered after they
-- joined, unless include_new). Delivery time is send_at, or when it was written.
create or replace function public.admin_mail_for(m public.admin_mail, u uuid)
returns boolean language sql stable security definer set search_path = public as $$
  select m.target = u
      or (m.group_mail and exists (select 1 from public.admin_mail_recipients r where r.mail_id = m.id and r.user_id = u))
      or (m.target is null and not m.group_mail
          and (m.include_new or coalesce(m.send_at, m.created_at) >= (select p.created_at from public.profiles p where p.id = u)));
$$;
revoke all on function public.admin_mail_for(public.admin_mail, uuid) from public, anon, authenticated;

-- The mail the caller may see (admin_mail_for), delivered in the last 90 days; a scheduled one
-- only once its send_at has come, dated then. Taken-back ones too (retracted), so the app removes them.
create or replace function public.my_admin_mail()
returns table (id bigint, title text, body text, reward jsonb, created_at timestamptz, retracted boolean, claimed boolean)
language sql stable security definer set search_path = public as $$
  select m.id, m.title, m.body, m.reward, coalesce(m.send_at, m.created_at),
         m.retracted_at is not null or m.deleted_at is not null or (m.expire_at is not null and m.expire_at <= now()),
         exists (select 1 from public.admin_mail_claims c where c.mail_id = m.id and c.user_id = auth.uid())
    from public.admin_mail m
   where auth.uid() is not null
     and coalesce(m.send_at, m.created_at) <= now()
     and coalesce(m.send_at, m.created_at) > now() - interval '90 days'
     and public.admin_mail_for(m, auth.uid())
   order by coalesce(m.send_at, m.created_at) desc
   limit 50;
$$;

-- Marks the mail's reward taken by the caller and returns it (again on a retry: the app pays
-- each mail once per island). Null when there's nothing to take.
create or replace function public.claim_admin_mail(p_id bigint)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  m public.admin_mail;
begin
  if me is null then raise exception 'not_signed_in'; end if;
  select * into m from public.admin_mail a where a.id = p_id;
  if m.id is null or m.reward is null or m.retracted_at is not null or m.deleted_at is not null
     or (m.expire_at is not null and m.expire_at <= now())
     or coalesce(m.send_at, m.created_at) > now()
     or not public.admin_mail_for(m, me) then
    return null;
  end if;
  insert into public.admin_mail_claims (mail_id, user_id) values (m.id, me) on conflict do nothing;
  return m.reward;
end;
$$;

revoke all on function public.my_admin_mail() from public, anon;
revoke all on function public.claim_admin_mail(bigint) from public, anon;
grant execute on function public.my_admin_mail() to authenticated;
grant execute on function public.claim_admin_mail(bigint) to authenticated;

-- ---------------------------------------------------------------------------------------
-- 限時活動
-- ---------------------------------------------------------------------------------------
create table if not exists public.live_events (
  id           bigint generated always as identity primary key,
  kind         text not null check (kind in ('coins', 'xp', 'shop_sale')),
  percent      int  not null default 100 check (percent between 10 and 400),
  title        text not null check (char_length(title) between 1 and 30),
  starts_at    timestamptz not null,
  ends_at      timestamptz not null,
  retracted_at timestamptz,
  created_at   timestamptz not null default now(),
  created_by   uuid,
  check (ends_at > starts_at and ends_at - starts_at <= interval '31 days')
);
alter table public.live_events enable row level security;

-- Events on now or starting within a week (the app keeps them and switches them on and off).
-- live_events.sql（1.0.0）會換成多回傳 reward、note 的版本：重跑這份之後要再跑一次 live_events.sql。
drop function if exists public.live_events_now();
create function public.live_events_now()
returns table (id bigint, kind text, percent int, title text, starts_at timestamptz, ends_at timestamptz)
language sql stable security definer set search_path = public as $$
  select e.id, e.kind, e.percent, e.title, e.starts_at, e.ends_at
    from public.live_events e
   where e.retracted_at is null and e.ends_at > now() and e.starts_at < now() + interval '7 days'
   order by e.starts_at
   limit 20;
$$;
revoke all on function public.live_events_now() from public;
grant execute on function public.live_events_now() to anon, authenticated;

-- ---------------------------------------------------------------------------------------
-- 管理員看任何玩家的島（App 的「我的 → 管理員」和管理後台網站都用這支）
-- ---------------------------------------------------------------------------------------
-- Same shape as visit_island (friends.sql), for any player, by 玩家 ID. Admins only.
create or replace function public.admin_visit_island(p_username text)
returns jsonb language plpgsql stable security definer set search_path = public as $$
declare
  them uuid;
  result jsonb;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  them := public.admin_user_ref(p_username);
  if them is null then raise exception 'user_not_found'; end if;
  select jsonb_build_object(
           'username', (select username::text from public.profiles where id = them),
           'name', public.player_name(them),
           'island_name', s.island_name,
           'level', s.level,
           'updated_at', s.updated_at,
           'tile', coalesce(s.data -> 'tables' -> 'tile', '[]'::jsonb),
           'building', coalesce(s.data -> 'tables' -> 'building', '[]'::jsonb),
           'can_build', false
         )
    into result
    from public.saves s where s.user_id = them;
  if result is null then raise exception 'no_cloud_save'; end if;
  return result;
end;
$$;
revoke all on function public.admin_visit_island(text) from public, anon;
grant execute on function public.admin_visit_island(text) to authenticated;


-- #####################################################################################
-- ##### supabase/gift_topup.sql
-- #####################################################################################

-- 孤島求生 1.0.0：儲值禮物（幫好友買鑽石或金幣儲值）
-- 在 Supabase SQL Editor 執行一次（要先執行過 friends.sql、roles.sql、gift_admin.sql）；可重複執行。
--
-- 送禮頁的「付費禮物」多了儲值禮物：任何一個鑽石／金幣儲值方案都可以買來送給好友，
-- 價格和自己買一樣（同一個 Google Play 商品），好友收到該方案的全部數量（含加贈）。
-- 禮物的 kind 是 'paid_pack'，items 是 [{"pack": "diamonds_80"}] 這樣的方案代號；
-- 收到的數量由對方 App 依方案代號決定，不由送禮的人填。
--
-- 開啟購買驗證（app_settings.verify_purchases = 'on'）時，要有這個帳號、這個購買憑證、
-- 這個方案（或它的折扣商品 _off75／_off80）已經驗證過的購買紀錄才送得出去。
--
-- 這裡換掉 send_gift（以 gift_admin.sql 為底，管理員送免費禮物的例外照舊），並放寬 gifts 的 kind。
-- 1.0.0 也可以送副本（kind 'raid'，items 是 [{"raid": "kraken"}]）：從自己背包拿一份給好友，
-- 一天最多送 5 份，存檔被標記的帳號不能送。
--
-- 之後如果重跑 friends.sql、gift_no_minimum.sql 或 gift_admin.sql，要再跑一次這份。

alter table public.gifts drop constraint if exists gifts_kind_check;
alter table public.gifts add constraint gifts_kind_check
  check (kind in ('coins', 'diamonds', 'pack', 'membership', 'pass', 'item', 'paid_pack', 'raid'));

create or replace function public.send_gift(p_to uuid, p_kind text, p_amount int, p_items jsonb, p_token text)
returns bigint language plpgsql security definer set search_path = public as $$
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
    ) then raise exception 'gift_limit'; end if;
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
$$;

grant execute on function public.send_gift(uuid, text, int, jsonb, text) to authenticated;


-- #####################################################################################
-- ##### supabase/study_rooms.sql
-- #####################################################################################

-- =====================================================================================
-- 孤島求生 · 讀書室（1.0.0）
-- Run after schema.sql, moderation.sql and ops.sql (Supabase → SQL Editor). Safe to run again.
-- =====================================================================================
-- A room of up to 8 players who see each other focus in real time. Anyone signed in opens one
-- and gets a 6-letter code (and an invite link); others join with the code. Friends are not
-- needed. Each player is in at most one room; a room closes when its last player leaves.
--
--   create_study_room(name)        opens a room and joins it; returns the room
--   join_study_room(code)          joins (leaving any other room); returns the room
--   leave_study_room()             leaves; the room closes when it empties
--   study_room_beat(state, started_ms, until_ms, today_minutes)
--                                  the app's heartbeat (every 30 s while it is open): what this
--                                  player is doing now; returns the room, or null if not in one
--   kick_study_member(user)        the room's owner removes someone
--
-- The room (jsonb): { code, name, mine (I opened it), members: [ { id, name, username, me,
--   state ('idle' | 'focus' | 'paused'), started, until (epoch ms or null), today (minutes),
--   seen (seconds since the last heartbeat) } ] }. Players who blocked each other don't see
--   each other. Players gone a day are taken out.

create table if not exists public.study_rooms (
  id         bigserial primary key,
  code       text not null unique check (code ~ '^[A-HJ-NP-Z2-9]{6}$'),
  name       text not null check (char_length(name) between 1 and 20),
  owner      uuid not null references auth.users (id) on delete cascade,
  created_at timestamptz not null default now(),
  closed_at  timestamptz
);
create index if not exists study_rooms_owner on public.study_rooms (owner, created_at);
alter table public.study_rooms enable row level security;
revoke all on public.study_rooms from anon, authenticated;

create table if not exists public.study_room_members (
  user_id       uuid primary key references auth.users (id) on delete cascade,
  room_id       bigint not null references public.study_rooms (id) on delete cascade,
  joined_at     timestamptz not null default now(),
  seen_at       timestamptz not null default now(),
  state         text not null default 'idle' check (state in ('idle', 'focus', 'paused')),
  focus_started timestamptz,
  focus_until   timestamptz,
  today_minutes int not null default 0 check (today_minutes between 0 and 1440)
);
create index if not exists study_room_members_room on public.study_room_members (room_id);
alter table public.study_room_members enable row level security;
revoke all on public.study_room_members from anon, authenticated;
-- No policies: only the functions below read or write them.

-- The room as [p_me] sees it.
create or replace function public.study_room_view(p_room bigint, p_me uuid)
returns jsonb language sql stable security definer set search_path = public as $$
  select jsonb_build_object(
    'code', r.code,
    'name', r.name,
    'mine', r.owner = p_me,
    'members', coalesce((
      select jsonb_agg(jsonb_build_object(
               'id', m.user_id,
               'name', coalesce(nullif(p.display_name, ''), p.username::text, '島民'),
               'username', p.username,
               'me', m.user_id = p_me,
               'owner', m.user_id = r.owner,
               'state', m.state,
               'started', (extract(epoch from m.focus_started) * 1000)::bigint,
               'until', (extract(epoch from m.focus_until) * 1000)::bigint,
               'today', m.today_minutes,
               'seen', greatest(0, extract(epoch from now() - m.seen_at)::int)
             ) order by m.joined_at)
        from public.study_room_members m
        left join public.profiles p on p.id = m.user_id
       where m.room_id = r.id
         and (m.user_id = p_me or not public.is_blocked(p_me, m.user_id))
    ), '[]'::jsonb)
  )
  from public.study_rooms r where r.id = p_room;
$$;
revoke all on function public.study_room_view(bigint, uuid) from public, anon, authenticated;

-- Takes out players gone a day and closes the rooms left empty.
create or replace function public.study_rooms_tidy()
returns void language plpgsql security definer set search_path = public as $$
begin
  delete from public.study_room_members where seen_at < now() - interval '1 day';
  update public.study_rooms r set closed_at = now()
   where r.closed_at is null
     and not exists (select 1 from public.study_room_members m where m.room_id = r.id);
end;
$$;
revoke all on function public.study_rooms_tidy() from public, anon, authenticated;

create or replace function public.study_room_guard(p_me uuid)
returns void language plpgsql stable security definer set search_path = public as $$
begin
  if p_me is null then raise exception 'not_signed_in'; end if;
  if public.banned_kind(p_me) is not null then raise exception 'account_banned'; end if;
end;
$$;
revoke all on function public.study_room_guard(uuid) from public, anon, authenticated;

create or replace function public.leave_study_room()
returns void language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  rid bigint;
begin
  if me is null then raise exception 'not_signed_in'; end if;
  delete from public.study_room_members where user_id = me returning room_id into rid;
  if rid is not null and not exists (select 1 from public.study_room_members where room_id = rid) then
    update public.study_rooms set closed_at = now() where id = rid and closed_at is null;
  end if;
end;
$$;

create or replace function public.create_study_room(p_name text)
returns jsonb language plpgsql security definer set search_path = public as $$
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
    raise exception 'too_many_rooms';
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
$$;

create or replace function public.join_study_room(p_code text)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  r public.study_rooms;
  cur bigint;
begin
  perform public.study_room_guard(me);
  perform public.study_rooms_tidy();
  select * into r from public.study_rooms
   where code = upper(trim(coalesce(p_code, ''))) and closed_at is null;
  if r.id is null then raise exception 'room_not_found'; end if;
  select room_id into cur from public.study_room_members where user_id = me;
  if cur = r.id then return public.study_room_view(r.id, me); end if;
  if (select count(*) from public.study_room_members where room_id = r.id) >= 8 then raise exception 'room_full'; end if;
  perform public.leave_study_room();
  insert into public.study_room_members (user_id, room_id) values (me, r.id);
  return public.study_room_view(r.id, me);
end;
$$;

create or replace function public.study_room_beat(p_state text, p_started_ms bigint, p_until_ms bigint, p_today int)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  rid bigint;
  st timestamptz;
  un timestamptz;
  s text := case when p_state in ('focus', 'paused') then p_state else 'idle' end;
begin
  if me is null then raise exception 'not_signed_in'; end if;
  select room_id into rid from public.study_room_members where user_id = me;
  if rid is null then return null; end if;
  if public.banned_kind(me) is not null then
    perform public.leave_study_room();
    return null;
  end if;
  if s <> 'idle' and p_started_ms is not null and p_until_ms is not null then
    st := to_timestamp(p_started_ms / 1000.0);
    un := to_timestamp(p_until_ms / 1000.0);
    -- Plausible sessions only (at most 4 hours, started in the last 4 hours).
    if un <= st or un - st > interval '4 hours' or st < now() - interval '4 hours' or st > now() + interval '5 minutes' then
      s := 'idle'; st := null; un := null;
    end if;
  else
    s := 'idle';
  end if;
  update public.study_room_members
     set seen_at = now(), state = s, focus_started = st, focus_until = un,
         today_minutes = least(greatest(coalesce(p_today, 0), 0), 1440)
   where user_id = me;
  return public.study_room_view(rid, me);
end;
$$;

create or replace function public.kick_study_member(p_user uuid)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  rid bigint;
begin
  perform public.study_room_guard(me);
  select m.room_id into rid from public.study_room_members m
    join public.study_rooms r on r.id = m.room_id
   where m.user_id = me and r.owner = me;
  if rid is null then raise exception 'not_owner'; end if;
  if p_user = me then raise exception 'cannot_kick_self'; end if;
  delete from public.study_room_members where user_id = p_user and room_id = rid;
  return public.study_room_view(rid, me);
end;
$$;

revoke all on function public.create_study_room(text) from public, anon;
revoke all on function public.join_study_room(text) from public, anon;
revoke all on function public.leave_study_room() from public, anon;
revoke all on function public.study_room_beat(text, bigint, bigint, int) from public, anon;
revoke all on function public.kick_study_member(uuid) from public, anon;
grant execute on function public.create_study_room(text) to authenticated;
grant execute on function public.join_study_room(text) to authenticated;
grant execute on function public.leave_study_room() to authenticated;
grant execute on function public.study_room_beat(text, bigint, bigint, int) to authenticated;
grant execute on function public.kick_study_member(uuid) to authenticated;


-- #####################################################################################
-- ##### supabase/teams.sql
-- #####################################################################################

-- =====================================================================================
-- 孤島求生 · 團隊與副本（1.0.0）
-- Run after schema.sql, moderation.sql, ops.sql and study_rooms.sql (Supabase → SQL Editor).
-- Safe to run again.
-- =====================================================================================
-- 團隊: a lasting group of up to 10 players (20 with a 團隊月卡; study rooms come and go; a
-- team stays). Each player is in at most one team. Anyone signed in makes one and gets a
-- 6-letter code (and an invite link). When the leader leaves, a 副隊長 or else the
-- longest-standing member leads; the team closes when its last member leaves.
--
-- 隊長 settings (update_team): name, whether members see each other's 專注紀錄 (show_focus;
-- off: everyone sees only their own), whether new players may join (open), who may provide
-- raids ('all' | 'leader'); the leader also removes members, hands the team over and makes a
-- new code. An admin can 停權 a team (teams_admin.sql): it can be seen and left, nothing else.
--
-- 團隊月卡 (product team_card, NT$400, 30 days; stacked cards run one after another; an admin
-- can also give one): while it is on —
--   · up to 20 members (a team over 10 when it ends keeps them, but nobody new joins);
--   · everyone in it gets that month's 豪華通行證 (claim_team_pass; up to 20 players per card);
--   · a 團隊公告 and a 徽章 colour; up to 2 副隊長 (remove members, edit the notice, provide
--     raids under 'leader');
--   · raids run 24 hours longer and give 20% more coins;
--   · 30 days of 專注紀錄 (7 without) and the month's minutes.
--
-- A team can open its own 讀書室 (a study room tied to the team): everyone in the team sees it
-- is open and joins it with one tap.
--
-- 副本: a boss the whole team beats by focusing (62 kinds, domain/RaidCatalog.kt: 30 for
-- anyone, 20 only a member (島主月卡) can provide, 12 from the monthly 豪華通行證; anyone in
-- the team fights them). A raid is an item in the player's bag (bought with coins or diamonds,
-- a 副本券 on Play, from the pass, a gift…; the app keeps the bag). Whoever provides one
-- prepares it, and starts it when the team is ready (or cancels it before: it goes back to the
-- bag). Its HP is minutes of focus (per member, at least 2 members' worth); every finished
-- session of a member counts. Once started, the clock runs, and the boss strikes back: every
-- few hours (an 'attack' event) and, for most bosses, with a 大招 ('ult' event) each time its
-- rage fills (rage = minutes it was hit; rage_max per member). The app turns events into lost
-- HP, settled once a day and reduced by the player's 防禦值 (it can reach 0: a Game Over). Beat it in time: everyone who helped gets the rewards and a building
-- only found there. One raid at a time per team.
--
--   create_team(name)              makes a team and joins it; returns the team
--   join_team(code)                joins; returns the team
--   leave_team()                   leaves
--   kick_team_member(user)         the leader (or a 副隊長) removes someone
--   update_team(name, notice, show_focus, open, raid_rule, emblem)
--                                  the leader's settings (null: unchanged); returns the team
--   transfer_team_leader(user)     hands the team over
--   set_team_vice(user, on)        副隊長 on or off
--   new_team_code()                a new invite code
--   activate_team_card(token)      a team_card purchase starts (or extends) the 團隊月卡
--   claim_team_pass()              this month's 豪華通行證 from the 團隊月卡: '2026-12'
--   my_team()                      the team (null: not in one)
--   open_team_study_room()         joins the team's open 讀書室, or opens one; returns the room
--                                  (the study_room_view jsonb of study_rooms.sql)
--   prepare_team_raid(kind, member) provides a raid from the bag (member: the app says this
--                                  player is a member, for the members-only raids); returns the team
--   begin_team_raid()              whoever prepared it starts it; returns the team
--   cancel_team_raid()             … or cancels it before it starts; returns the team
--   report_raid_focus(key, started_ms, minutes, streak)
--                                  a finished session (key: the app's session id): kept for the
--                                  專注紀錄 and hits the team's raid (any session finished today
--                                  counts, wherever it was started; 1 minute = 1 damage, bent by
--                                  the 連續天數 streak: raid_streak_pct); returns { credited, hp,
--                                  done, won, rage, rage_max, pct } (null: no raid). A raid that
--                                  begins later today takes the day's earlier sessions at once.
--   claim_raid_reward(raid)        once per player and raid: { kind, won, minutes, bonus }
--
-- The team (jsonb): { code, name, mine (I lead it), members: [ { id, name, username, me,
--   leader, vice, raid (minutes in the current raid), focus: { today, week, month, sessions:
--   [ { at, minutes } ] } or null (hidden) } ], room: { code, name, members, focusing } or
--   null, raid: { id, kind, state ('ready' | 'running' | 'won' | 'lost'), hp, done, created,
--   started, ends (epoch ms; null while ready), won, over, mine (my minutes), by (who paid for
--   it), by_me, paid, member, rage, rage_max, events: [ { id, kind ('attack' | 'ult'), at } ]
--   (since I joined the team) } or null, unclaimed: [ { id, kind, won, minutes } ], tickets,
--   notice, emblem, max, show_focus, open, raid_rule, suspended: { at, reason } or null,
--   card: { until, by } or null, pass_month (this month's pass taken from the card) }.

create table if not exists public.teams (
  id         bigserial primary key,
  code       text not null unique check (code ~ '^[A-HJ-NP-Z2-9]{6}$'),
  name       text not null check (char_length(name) between 1 and 12),
  leader     uuid references auth.users (id) on delete set null,
  created_by uuid references auth.users (id) on delete set null,
  created_at timestamptz not null default now(),
  closed_at  timestamptz
);
create index if not exists teams_created_by on public.teams (created_by, created_at);
alter table public.teams enable row level security;
revoke all on public.teams from anon, authenticated;

create table if not exists public.team_members (
  user_id   uuid primary key references auth.users (id) on delete cascade,
  team_id   bigint not null references public.teams (id) on delete cascade,
  joined_at timestamptz not null default now()
);
create index if not exists team_members_team on public.team_members (team_id, joined_at);
alter table public.team_members enable row level security;
revoke all on public.team_members from anon, authenticated;

-- 隊長的設定 and 停權 (1.0.0).
alter table public.teams add column if not exists notice text not null default '',
                         add column if not exists show_focus boolean not null default true,
                         add column if not exists open_join boolean not null default true,
                         add column if not exists raid_rule text not null default 'all',
                         add column if not exists suspended_at timestamptz,
                         add column if not exists suspend_reason text,
                         add column if not exists emblem int not null default 0;
alter table public.teams drop constraint if exists teams_emblem_check;
alter table public.teams add constraint teams_emblem_check check (emblem between 0 and 11);
-- 副隊長 (團隊月卡 teams: up to 2).
alter table public.team_members add column if not exists vice boolean not null default false;
alter table public.teams drop constraint if exists teams_notice_check;
alter table public.teams add constraint teams_notice_check check (char_length(notice) <= 60);
alter table public.teams drop constraint if exists teams_raid_rule_check;
alter table public.teams add constraint teams_raid_rule_check check (raid_rule in ('all', 'leader'));

-- Every finished session of a member (the team page's 專注紀錄).
create table if not exists public.team_focus (
  user_id     uuid not null references auth.users (id) on delete cascade,
  session_key text not null check (char_length(session_key) between 1 and 64),
  team_id     bigint not null references public.teams (id) on delete cascade,
  minutes     int not null check (minutes between 0 and 240),
  started_at  timestamptz not null,
  at          timestamptz not null default now(),
  primary key (user_id, session_key)
);
create index if not exists team_focus_team on public.team_focus (team_id, user_id, started_at desc);
-- The 連續天數 bonus the player had when the session ended (%, 90–120): a raid started later the
-- same day still hits with it.
alter table public.team_focus add column if not exists pct int not null default 100;
alter table public.team_focus enable row level security;
revoke all on public.team_focus from anon, authenticated;

-- 團隊月卡: 30 days (product team_card, or given by an admin: no token). While one is on,
-- everyone in the team gets that month's 豪華通行證 (team_pass_claims: once a month per player,
-- at most 20 players per card), and the team gets more (see the header).
create table if not exists public.team_cards (
  id             bigserial primary key,
  team_id        bigint not null references public.teams (id) on delete cascade,
  bought_by      uuid references auth.users (id) on delete set null,
  purchase_token text unique,
  days           int not null check (days between 1 and 366),
  starts_at      timestamptz not null,
  ends_at        timestamptz not null,
  note           text,
  created_at     timestamptz not null default now()
);
create index if not exists team_cards_team on public.team_cards (team_id, ends_at desc);
alter table public.team_cards enable row level security;
revoke all on public.team_cards from anon, authenticated;

create table if not exists public.team_pass_claims (
  user_id    uuid not null references auth.users (id) on delete cascade,
  month      text not null check (month ~ '^[0-9]{4}-[0-9]{2}$'),
  team_id    bigint not null references public.teams (id) on delete cascade,
  card_id    bigint not null references public.team_cards (id) on delete cascade,
  claimed_at timestamptz not null default now(),
  primary key (user_id, month)
);
create index if not exists team_pass_claims_card on public.team_pass_claims (card_id);
alter table public.team_pass_claims enable row level security;
revoke all on public.team_pass_claims from anon, authenticated;

-- A team's own 讀書室.
alter table public.study_rooms add column if not exists team_id bigint references public.teams (id) on delete set null;
create index if not exists study_rooms_team on public.study_rooms (team_id) where closed_at is null;

create table if not exists public.team_raids (
  id         bigserial primary key,
  team_id    bigint not null references public.teams (id) on delete cascade,
  kind       text not null,
  hp         int not null check (hp > 0),
  done       int not null default 0,
  started_by uuid references auth.users (id) on delete set null,
  paid       text not null,
  member     boolean not null default false,
  created_at timestamptz not null default now(),
  started_at timestamptz,
  ends_at    timestamptz,
  won_at     timestamptz,
  rage       int not null default 0,
  rage_max   int not null default 0,
  ults       int not null default 0
);
-- Earlier drafts of this file: four kinds only, started at once.
alter table public.team_raids drop constraint if exists team_raids_kind_check;
alter table public.team_raids alter column started_at drop not null, alter column started_at drop default,
                              alter column ends_at drop not null;
alter table public.team_raids add column if not exists member boolean not null default false,
                              add column if not exists created_at timestamptz not null default now(),
                              add column if not exists rage int not null default 0,
                              add column if not exists rage_max int not null default 0,
                              add column if not exists ults int not null default 0;
-- 1.0.0: raids are items in the bag; a 豪華通行證 raid is paid 'pass'.
alter table public.team_raids drop constraint if exists team_raids_paid_check;
alter table public.team_raids add constraint team_raids_paid_check check (paid in ('coins', 'diamonds', 'ticket', 'pass'));
create index if not exists team_raids_team on public.team_raids (team_id, created_at desc);
create index if not exists team_raids_ticket on public.team_raids (started_by) where paid = 'ticket';
alter table public.team_raids enable row level security;
revoke all on public.team_raids from anon, authenticated;

-- The boss striking back: 'attack' every few hours (n: the nth), 'ult' each time its rage fills.
create table if not exists public.team_raid_events (
  id      bigserial primary key,
  raid_id bigint not null references public.team_raids (id) on delete cascade,
  kind    text not null check (kind in ('attack', 'ult')),
  n       int not null,
  at      timestamptz not null,
  unique (raid_id, kind, n)
);
alter table public.team_raid_events enable row level security;
revoke all on public.team_raid_events from anon, authenticated;

create table if not exists public.team_raid_hits (
  user_id     uuid not null references auth.users (id) on delete cascade,
  session_key text not null check (char_length(session_key) between 1 and 64),
  raid_id     bigint not null references public.team_raids (id) on delete cascade,
  minutes     int not null check (minutes between 0 and 240),
  at          timestamptz not null default now(),
  primary key (user_id, session_key)
);
create index if not exists team_raid_hits_raid on public.team_raid_hits (raid_id, user_id);
create index if not exists team_raid_hits_day on public.team_raid_hits (user_id, at);
alter table public.team_raid_hits enable row level security;
revoke all on public.team_raid_hits from anon, authenticated;

create table if not exists public.team_raid_claims (
  raid_id    bigint not null references public.team_raids (id) on delete cascade,
  user_id    uuid not null references auth.users (id) on delete cascade,
  claimed_at timestamptz not null default now(),
  primary key (raid_id, user_id)
);
alter table public.team_raid_claims enable row level security;
revoke all on public.team_raid_claims from anon, authenticated;
-- No policies: only the functions below read or write them.

-- The raids (generated with the app's domain/RaidCatalog.kt by tools/raids/gen_raids.py): HP
-- minutes per member, hours to beat it, how it is paid, a counterattack every N hours, rage per
-- member (0: no 大招), members only.
-- 1.0.0 副本改版：回傳的欄位變了，舊的要先刪掉（第一版跑過的資料庫）。
drop function if exists public.raid_spec(text);
create or replace function public.raid_spec(p_kind text, out per_member int, out hours int, out paid text,
                                            out attack_hours int, out rage_per_member int, out member boolean)
language sql immutable as $$
  select s.per_member, s.hours, s.paid, s.attack_hours, s.rage_per_member, s.member
    from (values
    -- raids (generated by tools/raids/gen_raids.py)
      ('pirate', 70, 36, 'coins', 12, 0, false),
      ('crab', 70, 36, 'coins', 12, 0, false),
      ('monkey', 70, 36, 'coins', 12, 0, false),
      ('slime', 70, 36, 'coins', 12, 0, false),
      ('gull', 70, 36, 'coins', 12, 0, false),
      ('urchin', 70, 36, 'coins', 12, 0, false),
      ('octopus', 70, 36, 'coins', 12, 0, false),
      ('boar', 70, 36, 'coins', 12, 0, false),
      ('kraken', 130, 48, 'coins', 12, 45, false),
      ('serpent', 130, 48, 'diamonds', 12, 45, false),
      ('treant', 130, 48, 'coins', 12, 45, false),
      ('ghost_captain', 130, 48, 'diamonds', 12, 45, false),
      ('snow_wolf', 130, 48, 'coins', 12, 45, false),
      ('thunderbird', 130, 48, 'diamonds', 12, 45, false),
      ('magma_slime', 130, 48, 'coins', 12, 45, false),
      ('skeleton', 130, 48, 'diamonds', 12, 45, false),
      ('golem', 200, 72, 'coins', 16, 70, false),
      ('crystal_golem', 200, 72, 'diamonds', 16, 70, false),
      ('iron_crab', 200, 72, 'coins', 16, 70, false),
      ('scorpion', 200, 72, 'diamonds', 16, 70, false),
      ('jungle_ape', 200, 72, 'coins', 16, 70, false),
      ('bat_king', 200, 72, 'diamonds', 16, 70, false),
      ('sea_dragon', 200, 72, 'coins', 16, 70, false),
      ('frost_giant', 270, 96, 'coins', 20, 80, false),
      ('thunder_turtle', 270, 96, 'diamonds', 20, 80, false),
      ('ghost_fox', 270, 96, 'coins', 20, 80, false),
      ('elder_tree', 270, 96, 'diamonds', 20, 80, false),
      ('dragon', 360, 120, 'ticket', 24, 95, false),
      ('leviathan', 360, 120, 'ticket', 24, 95, false),
      ('phoenix', 360, 120, 'ticket', 24, 95, false),
      ('storm_titan', 360, 120, 'ticket', 24, 95, false),
      ('shadow_dragon', 360, 120, 'ticket', 24, 95, false),
      ('nine_tail_fox', 360, 120, 'ticket', 24, 95, false),
      ('snow_queen', 360, 120, 'ticket', 24, 95, false),
      ('sky_whale', 360, 120, 'ticket', 24, 95, false),
      ('sand_wyrm', 360, 120, 'ticket', 24, 95, false),
      ('star_crystal', 360, 120, 'ticket', 24, 95, false),
      ('moon_jelly', 90, 36, 'coins', 12, 30, true),
      ('star_slime', 90, 36, 'diamonds', 12, 30, true),
      ('golden_crab', 90, 36, 'coins', 12, 30, true),
      ('sakura_spirit', 90, 36, 'diamonds', 12, 30, true),
      ('aurora_fox', 90, 36, 'coins', 12, 30, true),
      ('treasure_golem', 160, 48, 'coins', 12, 55, true),
      ('coral_dragon', 160, 48, 'diamonds', 12, 55, true),
      ('midnight_ghost', 160, 48, 'coins', 12, 55, true),
      ('amethyst_golem', 160, 48, 'diamonds', 12, 55, true),
      ('storm_eagle', 160, 48, 'coins', 12, 55, true),
      ('ice_dragon', 230, 72, 'coins', 16, 80, true),
      ('golden_ape', 230, 72, 'diamonds', 16, 80, true),
      ('king_serpent', 230, 72, 'coins', 16, 80, true),
      ('lich', 230, 72, 'diamonds', 16, 80, true),
      ('magma_golem', 230, 72, 'coins', 16, 80, true),
      ('storm_dragon', 300, 96, 'coins', 20, 95, true),
      ('world_tree', 300, 96, 'diamonds', 20, 95, true),
      ('diamond_golem', 300, 96, 'coins', 20, 95, true),
      ('golden_dragon', 400, 120, 'ticket', 24, 110, true),
      ('star_kraken', 400, 120, 'ticket', 24, 110, true),
      ('nian', 210, 72, 'pass', 16, 70, false),
      ('heart_thief', 210, 72, 'pass', 16, 70, false),
      ('pollen_queen', 210, 72, 'pass', 16, 70, false),
      ('toy_king', 210, 72, 'pass', 16, 70, false),
      ('carnation', 210, 72, 'pass', 16, 70, false),
      ('exam_golem', 210, 72, 'pass', 16, 70, false),
      ('shark_king', 210, 72, 'pass', 16, 70, false),
      ('milky_dragon', 210, 72, 'pass', 16, 70, false),
      ('moon_rabbit', 210, 72, 'pass', 16, 70, false),
      ('pumpkin_king', 210, 72, 'pass', 16, 70, false),
      ('scarecrow', 210, 72, 'pass', 16, 70, false),
      ('blizzard', 210, 72, 'pass', 16, 70, false)
    -- end raids
    ) as s (kind, per_member, hours, paid, attack_hours, rage_per_member, member)
   where s.kind = p_kind;
$$;

-- Most raid minutes a player can put in a day.
create or replace function public.raid_day_cap() returns int language sql immutable as $$ select 600 $$;

-- When the team's 團隊月卡 runs out (null: none on). A card bought on Play counts while its
-- purchase stands (a refunded one stops counting).
-- 1.0.8: a team with an admin whose 無限資源 is on (管理後台 → App 設定) has the card too, kept 30
-- days ahead while it stays on (greatest() skips the null when there is no such admin).
create or replace function public.team_card_until(p_team bigint)
returns timestamptz language sql stable security definer set search_path = public as $$
  select greatest(
    (select max(c.ends_at) from public.team_cards c
      where c.team_id = p_team and c.ends_at > now()
        and (c.purchase_token is null or exists (
          select 1 from public.purchases p where p.purchase_token = c.purchase_token and p.status = 'granted'))),
    (select now() + interval '30 days'
      where exists (select 1 from public.team_members m
                      join public.profiles pr on pr.id = m.user_id and pr.role = 'admin'
                      join public.admin_prefs a on a.user_id = m.user_id and a.unlimited
                     where m.team_id = p_team)));
$$;
revoke all on function public.team_card_until(bigint) from public, anon, authenticated;

create or replace function public.team_has_card(p_team bigint)
returns boolean language sql stable security definer set search_path = public as $$
  select public.team_card_until(p_team) is not null;
$$;
revoke all on function public.team_has_card(bigint) from public, anon, authenticated;

-- 人數上限: 10, or 20 with a 團隊月卡.
create or replace function public.team_max(p_team bigint)
returns int language sql stable security definer set search_path = public as $$
  select case when public.team_has_card(p_team) then 20 else 10 end;
$$;
revoke all on function public.team_max(bigint) from public, anon, authenticated;

-- An admin stopped the team (停權): it can be seen and left, nothing else.
create or replace function public.team_guard(p_team bigint)
returns void language plpgsql stable security definer set search_path = public as $$
begin
  if exists (select 1 from public.teams where id = p_team and suspended_at is not null) then
    raise exception 'team_suspended';
  end if;
end;
$$;
revoke all on function public.team_guard(bigint) from public, anon, authenticated;

-- The month (Taiwan time) a 團隊月卡 gives 豪華通行證 for.
create or replace function public.team_pass_month()
returns text language sql stable as $$ select to_char(now() at time zone 'Asia/Taipei', 'YYYY-MM') $$;

-- 副本券 left: verified raid_ticket purchases minus raids prepared with one (a cancelled one is deleted).
create or replace function public.raid_tickets(p_user uuid)
returns int language sql stable security definer set search_path = public as $$
  select greatest(0,
    (select count(*)::int from public.purchases
      where user_id = p_user and status = 'granted' and product_id ~ '^raid_ticket(_off[0-9]{2})?$')
    - (select count(*)::int from public.team_raids where started_by = p_user and paid = 'ticket'));
$$;
revoke all on function public.raid_tickets(uuid) from public, anon, authenticated;

-- Writes the counterattacks that are due for a running raid (at started + n × attack_hours).
create or replace function public.raid_tick(p_raid bigint)
returns void language plpgsql security definer set search_path = public as $$
declare
  r public.team_raids;
  s record;
  upto timestamptz;
  k int;
begin
  select * into r from public.team_raids where id = p_raid;
  if r.id is null or r.started_at is null then return; end if;
  select * into s from public.raid_spec(r.kind);
  if s.attack_hours is null or s.attack_hours <= 0 then return; end if;
  upto := least(now(), r.ends_at, coalesce(r.won_at, 'infinity'::timestamptz));
  k := floor(extract(epoch from upto - r.started_at) / (s.attack_hours * 3600.0))::int;
  if k < 1 then return; end if;
  insert into public.team_raid_events (raid_id, kind, n, at)
  select r.id, 'attack', g, r.started_at + make_interval(hours => s.attack_hours * g)
    from generate_series(1, k) g
  on conflict (raid_id, kind, n) do nothing;
end;
$$;
revoke all on function public.raid_tick(bigint) from public, anon, authenticated;

-- 1.0.6: damage a player has to deal (5% of the raid's HP, at least 1) to take the full reward
-- of a beaten raid; below it they get the consolation (the app pays 2 coins a minute, up to a quarter of its coins).
create or replace function public.raid_full_need(p_hp int)
returns int language sql immutable as $$
  select greatest(1, ceil(coalesce(p_hp, 0) * 5 / 100.0)::int);
$$;
grant execute on function public.raid_full_need(int) to authenticated;

create or replace function public.raid_json(r public.team_raids, p_me uuid)
returns jsonb language sql stable security definer set search_path = public as $$
  select jsonb_build_object(
    'id', r.id,
    'kind', r.kind,
    'state', case when r.started_at is null then 'ready' when r.won_at is not null then 'won'
                  when r.ends_at <= now() then 'lost' else 'running' end,
    'hp', r.hp,
    'done', least(r.done, r.hp),
    'created', (extract(epoch from r.created_at) * 1000)::bigint,
    'started', (extract(epoch from r.started_at) * 1000)::bigint,
    'ends', (extract(epoch from r.ends_at) * 1000)::bigint,
    'won', r.won_at is not null,
    'over', r.won_at is not null or r.ends_at <= now(),
    'need', public.raid_full_need(r.hp),
    'mine', coalesce((select sum(h.minutes)::int from public.team_raid_hits h where h.raid_id = r.id and h.user_id = p_me), 0),
    'by', coalesce(public.player_name(r.started_by), '島民'),
    'by_me', r.started_by is not distinct from p_me,
    'paid', r.paid,
    'member', r.member,
    'rage', r.rage,
    'rage_max', r.rage_max,
    'events', coalesce((
      select jsonb_agg(jsonb_build_object('id', e.id, 'kind', e.kind, 'at', (extract(epoch from e.at) * 1000)::bigint) order by e.at, e.id)
        from (select * from public.team_raid_events e
               where e.raid_id = r.id
                 and e.at >= coalesce((select m.joined_at from public.team_members m where m.user_id = p_me and m.team_id = r.team_id), '-infinity'::timestamptz)
               order by e.at desc, e.id desc limit 100) e
    ), '[]'::jsonb)
  );
$$;
revoke all on function public.raid_json(public.team_raids, uuid) from public, anon, authenticated;

-- The team as [p_me] sees it.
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
               'by', coalesce((select public.player_name(c.bought_by) from public.team_cards c where c.team_id = t.id order by c.created_at desc limit 1), '島民'))
             end from public.team_card_until(t.id) u),
    'pass_month', (select c.month from public.team_pass_claims c where c.user_id = p_me and c.month = public.team_pass_month())
  );
end;
$$;
revoke all on function public.team_view(bigint, uuid) from public, anon, authenticated;

create or replace function public.my_team()
returns jsonb language plpgsql volatile security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  tid bigint;
begin
  if me is null then raise exception 'not_signed_in'; end if;
  select team_id into tid from public.team_members where user_id = me;
  if tid is null then return null; end if;
  perform public.raid_tick(x.id) from public.team_raids x
    where x.team_id = tid and x.started_at is not null and x.created_at > now() - interval '14 days';
  return public.team_view(tid, me);
end;
$$;

create or replace function public.create_team(p_name text)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  nm text := left(trim(coalesce(p_name, '')), 12);
  c text;
  tid bigint;
  alphabet constant text := 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
begin
  perform public.study_room_guard(me);
  if exists (select 1 from public.team_members where user_id = me) then raise exception 'already_in_team'; end if;
  if nm = '' then raise exception 'bad_team_name'; end if;
  if not public.name_ok(nm) then raise exception 'bad_team_name'; end if;
  if (select count(*) from public.teams where created_by = me and created_at > now() - interval '1 day') >= 3 then
    raise exception 'too_many_teams';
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
  return public.team_view(tid, me);
end;
$$;

create or replace function public.join_team(p_code text)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  t public.teams;
  cur bigint;
begin
  perform public.study_room_guard(me);
  select * into t from public.teams where code = upper(trim(coalesce(p_code, ''))) and closed_at is null;
  if t.id is null then raise exception 'team_not_found'; end if;
  select team_id into cur from public.team_members where user_id = me;
  if cur = t.id then return public.team_view(t.id, me); end if;
  if cur is not null then raise exception 'already_in_team'; end if;
  perform public.team_guard(t.id);
  if not t.open_join then raise exception 'team_not_open'; end if;
  perform 1 from public.teams where id = t.id for update;
  if (select count(*) from public.team_members where team_id = t.id) >= public.team_max(t.id) then raise exception 'team_full'; end if;
  insert into public.team_members (user_id, team_id) values (me, t.id);
  return public.team_view(t.id, me);
end;
$$;

-- Takes [p_user] out of their team: a new leader if needed, closed when empty.
create or replace function public.team_remove(p_user uuid)
returns void language plpgsql security definer set search_path = public as $$
declare
  tid bigint;
  heir uuid;
begin
  delete from public.team_members where user_id = p_user returning team_id into tid;
  if tid is null then return; end if;
  select user_id into heir from public.team_members where team_id = tid order by vice desc, joined_at, user_id limit 1;
  if heir is null then
    update public.teams set closed_at = now(), leader = null where id = tid and closed_at is null;
  else
    update public.teams set leader = heir where id = tid and (leader is null or leader = p_user);
    update public.team_members set vice = false where user_id = heir and exists (select 1 from public.teams where id = tid and leader = heir);
  end if;
end;
$$;
revoke all on function public.team_remove(uuid) from public, anon, authenticated;

create or replace function public.leave_team()
returns void language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
begin
  if me is null then raise exception 'not_signed_in'; end if;
  perform public.team_remove(me);
end;
$$;

create or replace function public.kick_team_member(p_user uuid)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  tid bigint;
begin
  perform public.study_room_guard(me);
  select m.team_id into tid from public.team_members m
    join public.teams t on t.id = m.team_id
   where m.user_id = me and (t.leader = me or (m.vice and public.team_has_card(t.id)));
  if tid is null then raise exception 'not_leader'; end if;
  if p_user = me then raise exception 'cannot_kick_self'; end if;
  if not exists (select 1 from public.team_members where user_id = p_user and team_id = tid) then
    return public.team_view(tid, me);
  end if;
  -- A 副隊長 removes members only (not the leader, not the other 副隊長).
  if not exists (select 1 from public.teams where id = tid and leader = me)
     and (exists (select 1 from public.teams where id = tid and leader = p_user)
          or exists (select 1 from public.team_members where user_id = p_user and vice)) then
    raise exception 'not_leader';
  end if;
  perform public.team_remove(p_user);
  return public.team_view(tid, me);
end;
$$;

-- The team's 讀書室: join the open one, or open one named after the team.
create or replace function public.open_team_study_room()
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  t public.teams;
  rc text;
  room jsonb;
begin
  perform public.study_room_guard(me);
  select tm.* into t from public.teams tm join public.team_members m on m.team_id = tm.id where m.user_id = me;
  if t.id is null then raise exception 'not_in_team'; end if;
  perform public.team_guard(t.id);
  perform public.study_rooms_tidy();
  select s.code into rc from public.study_rooms s
   where s.team_id = t.id and s.closed_at is null
     and exists (select 1 from public.study_room_members m where m.room_id = s.id)
   order by s.created_at desc limit 1;
  if rc is not null then return public.join_study_room(rc); end if;
  room := public.create_study_room(t.name);
  update public.study_rooms set team_id = t.id where code = room->>'code';
  return room;
end;
$$;

-- Earlier draft: started at once.
drop function if exists public.start_team_raid(text);

create or replace function public.prepare_team_raid(p_kind text, p_member boolean default false)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  tid bigint;
  s record;
  n int;
begin
  perform public.study_room_guard(me);
  select team_id into tid from public.team_members where user_id = me;
  if tid is null then raise exception 'not_in_team'; end if;
  select * into s from public.raid_spec(p_kind);
  if s.per_member is null then raise exception 'bad_raid'; end if;
  if s.member and not coalesce(p_member, false) then raise exception 'members_only'; end if;
  perform public.team_guard(tid);
  if exists (select 1 from public.teams where id = tid and raid_rule = 'leader' and leader is distinct from me)
     and not exists (select 1 from public.team_members where user_id = me and vice and public.team_has_card(tid)) then
    raise exception 'leader_only_raid';
  end if;
  perform 1 from public.teams where id = tid for update;
  if exists (select 1 from public.team_raids where team_id = tid and won_at is null and (started_at is null or ends_at > now())) then
    raise exception 'raid_running';
  end if;
  -- The raid comes out of the player's bag (the app takes it and gives it back on cancel).
  select count(*) into n from public.team_members where team_id = tid;
  insert into public.team_raids (team_id, kind, hp, started_by, paid, member)
  values (tid, p_kind, s.per_member * greatest(n, 2), me, s.paid, s.member);
  return public.team_view(tid, me);
end;
$$;

create or replace function public.begin_team_raid()
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  tid bigint;
  r public.team_raids;
  s record;
  n int;
  f record;
begin
  perform public.study_room_guard(me);
  select team_id into tid from public.team_members where user_id = me;
  if tid is null then raise exception 'not_in_team'; end if;
  select * into r from public.team_raids where team_id = tid and started_at is null order by created_at desc limit 1 for update;
  if r.id is null then raise exception 'no_raid'; end if;
  if r.started_by is distinct from me then raise exception 'not_raid_owner'; end if;
  perform public.team_guard(tid);
  select * into s from public.raid_spec(r.kind);
  select count(*) into n from public.team_members where team_id = tid;
  -- HP and rage follow the team as it is when the fight starts.
  update public.team_raids
     set hp = s.per_member * greatest(n, 2), rage_max = s.rage_per_member * greatest(n, 2),
         started_at = now(),
         -- 團隊月卡: a day longer.
         ends_at = now() + make_interval(hours => s.hours + case when public.team_has_card(tid) then 24 else 0 end)
   where id = r.id;
  -- Focus the team already finished today (before the start) hits it at once: 1 minute = 1
  -- damage, with each session's 連續天數 bonus.
  for f in select x.user_id, x.session_key, x.minutes, x.pct from public.team_focus x
            where x.team_id = tid and x.started_at + make_interval(mins => x.minutes) >= public.raid_day_start()
              and not exists (select 1 from public.team_raid_hits h where h.user_id = x.user_id and h.session_key = x.session_key)
            order by x.started_at loop
    perform public.raid_apply_hit(r.id, f.user_id, f.session_key, public.raid_damage(f.minutes, f.pct));
  end loop;
  return public.team_view(tid, me);
end;
$$;

create or replace function public.cancel_team_raid()
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  tid bigint;
  r public.team_raids;
begin
  perform public.study_room_guard(me);
  select team_id into tid from public.team_members where user_id = me;
  if tid is null then raise exception 'not_in_team'; end if;
  select * into r from public.team_raids where team_id = tid and started_at is null order by created_at desc limit 1 for update;
  if r.id is null then raise exception 'no_raid'; end if;
  if r.started_by is distinct from me then raise exception 'not_raid_owner'; end if;
  delete from public.team_raids where id = r.id;
  return public.team_view(tid, me) || jsonb_build_object('cancelled', jsonb_build_object('id', r.id, 'kind', r.kind, 'paid', r.paid));
end;
$$;

-- 連續天數 (the daily-goal streak) bends a hit a little: broken −10%, 1–2 days ±0, 3+ +5%,
-- 7+ +10%, 14+ +15%, 30+ +20%. 1 focus minute = 1 damage before it.
create or replace function public.raid_streak_pct(p_streak int) returns int language sql immutable as $$
  select case when coalesce(p_streak, 0) <= 0 then 90 when p_streak < 3 then 100 when p_streak < 7 then 105
              when p_streak < 14 then 110 when p_streak < 30 then 115 else 120 end
$$;

create or replace function public.raid_damage(p_minutes int, p_pct int) returns int language sql immutable as $$
  select least(240, (greatest(coalesce(p_minutes, 0), 0) * least(greatest(coalesce(p_pct, 100), 90), 120)) / 100)
$$;

-- The start of today on the Taiwan clock (a session from today hits a raid started later today).
create or replace function public.raid_day_start() returns timestamptz language sql stable as $$
  select ((now() at time zone 'Asia/Taipei')::date)::timestamp at time zone 'Asia/Taipei'
$$;

-- Puts one hit on a running raid (the day cap, rage and its 大招 included). The caller holds
-- the raid row's lock.
create or replace function public.raid_apply_hit(p_raid bigint, p_user uuid, p_key text, p_damage int)
returns public.team_raids language plpgsql security definer set search_path = public as $$
declare
  r public.team_raids;
  today int;
  credit int;
begin
  select coalesce(sum(minutes), 0) into today from public.team_raid_hits where user_id = p_user and at > now() - interval '1 day';
  credit := greatest(0, least(coalesce(p_damage, 0), 240, public.raid_day_cap() - today));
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
$$;

-- The 3-argument version (before the streak bonus) goes: next to a 4-argument one with a
-- default, a 3-argument call would be ambiguous.
drop function if exists public.report_raid_focus(text, bigint, int);
create or replace function public.report_raid_focus(p_key text, p_started_ms bigint, p_minutes int, p_streak int default 0)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  tid bigint;
  r public.team_raids;
  st timestamptz;
  en timestamptz;
  pct int := public.raid_streak_pct(p_streak);
  dmg int;
  before int;
begin
  perform public.study_room_guard(me);
  if p_key is null or char_length(p_key) not between 1 and 64 then raise exception 'bad_session'; end if;
  select team_id into tid from public.team_members where user_id = me;
  if tid is null then return null; end if;
  if exists (select 1 from public.teams where id = tid and suspended_at is not null) then return null; end if;
  -- 專注紀錄 (any session that ended in the last day). A raid started later today still counts it.
  if p_started_ms is not null and coalesce(p_minutes, 0) > 0 then
    st := to_timestamp(p_started_ms / 1000.0);
    if st + make_interval(mins => least(p_minutes, 240)) between now() - interval '1 day' and now() + interval '5 minutes' then
      insert into public.team_focus (user_id, session_key, team_id, minutes, started_at, pct)
      values (me, p_key, tid, least(p_minutes, 240), st, pct) on conflict do nothing;
    end if;
  end if;
  select * into r from public.team_raids where team_id = tid and started_at is not null and won_at is null and ends_at > now()
   order by started_at desc limit 1 for update;
  if r.id is null then return null; end if;
  perform public.raid_tick(r.id);
  if exists (select 1 from public.team_raid_hits where user_id = me and session_key = p_key) then
    return jsonb_build_object('credited', 0, 'hp', r.hp, 'done', least(r.done, r.hp), 'won', false, 'rage', r.rage, 'rage_max', r.rage_max, 'pct', pct);
  end if;
  st := to_timestamp(coalesce(p_started_ms, 0) / 1000.0);
  en := st + make_interval(mins => least(greatest(coalesce(p_minutes, 0), 0), 240));
  -- A session that finished (give or take a little clock drift) today, or since the raid started:
  -- all of it counts, wherever it was started from.
  if en > now() + interval '5 minutes' or en < now() - interval '1 day' or en < least(r.started_at, public.raid_day_start()) then
    dmg := 0;
  else
    dmg := public.raid_damage(p_minutes, pct);
  end if;
  before := r.done;
  r := public.raid_apply_hit(r.id, me, p_key, dmg);
  return jsonb_build_object('credited', r.done - before, 'hp', r.hp, 'done', least(r.done, r.hp), 'won', r.won_at is not null,
                            'rage', r.rage, 'rage_max', r.rage_max, 'pct', pct);
end;
$$;

create or replace function public.claim_raid_reward(p_raid bigint)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  r public.team_raids;
  mins int;
begin
  perform public.study_room_guard(me);
  select * into r from public.team_raids where id = p_raid;
  if r.id is null or (r.won_at is null and r.ends_at > now()) then raise exception 'not_claimable'; end if;
  select coalesce(sum(minutes), 0) into mins from public.team_raid_hits where raid_id = r.id and user_id = me;
  if mins <= 0 then raise exception 'not_claimable'; end if;
  insert into public.team_raid_claims (raid_id, user_id) values (r.id, me) on conflict do nothing;
  if not found then raise exception 'already_claimed'; end if;
  -- 團隊月卡: +20% coins (the team had one on when the raid ended or now).
  -- 1.0.6: 'won' (the full reward) needs 5% of its HP; 'team_won' is whether the team beat it.
  return jsonb_build_object('id', r.id, 'kind', r.kind, 'won', r.won_at is not null and mins >= public.raid_full_need(r.hp),
    'team_won', r.won_at is not null, 'need', public.raid_full_need(r.hp), 'minutes', mins,
    'bonus', exists (select 1 from public.team_cards c where c.team_id = r.team_id
                      and c.starts_at <= coalesce(r.won_at, r.ends_at) and c.ends_at > coalesce(r.won_at, r.ends_at))
             or public.team_has_card(r.team_id));
end;
$$;

-- 隊長的設定: only what is passed changes (null: as it is).
drop function if exists public.update_team(text, text, boolean, boolean, text);
create or replace function public.update_team(p_name text default null, p_notice text default null,
                                              p_show_focus boolean default null, p_open boolean default null,
                                              p_raid_rule text default null, p_emblem int default null)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  t public.teams;
  nm text := left(trim(coalesce(p_name, '')), 12);
  nt text := left(trim(coalesce(p_notice, '')), 60);
begin
  perform public.study_room_guard(me);
  select tm.* into t from public.teams tm join public.team_members m on m.team_id = tm.id where m.user_id = me;
  if t.id is null then raise exception 'not_in_team'; end if;
  perform public.team_guard(t.id);
  if t.leader is distinct from me then
    -- A 副隊長 may change the notice, nothing else.
    if not (public.team_has_card(t.id) and exists (select 1 from public.team_members where user_id = me and vice))
       or p_name is not null or p_show_focus is not null or p_open is not null or p_raid_rule is not null or p_emblem is not null then
      raise exception 'not_leader';
    end if;
  end if;
  if (p_notice is not null or p_emblem is not null) and not public.team_has_card(t.id) then raise exception 'needs_team_card'; end if;
  if p_emblem is not null and p_emblem not between 0 and 11 then raise exception 'bad_emblem'; end if;
  if p_name is not null and (nm = '' or not public.name_ok(nm)) then raise exception 'bad_team_name'; end if;
  if p_notice is not null and not public.name_ok(nt) then raise exception 'bad_team_notice'; end if;
  if p_raid_rule is not null and p_raid_rule not in ('all', 'leader') then raise exception 'bad_raid_rule'; end if;
  update public.teams set
    name = case when p_name is null then name else nm end,
    notice = case when p_notice is null then notice else nt end,
    show_focus = coalesce(p_show_focus, show_focus),
    open_join = coalesce(p_open, open_join),
    raid_rule = coalesce(p_raid_rule, raid_rule),
    emblem = coalesce(p_emblem, emblem)
  where id = t.id;
  return public.team_view(t.id, me);
end;
$$;

-- The leader hands the team to another member.
create or replace function public.transfer_team_leader(p_user uuid)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  tid bigint;
begin
  perform public.study_room_guard(me);
  select m.team_id into tid from public.team_members m join public.teams t on t.id = m.team_id
   where m.user_id = me and t.leader = me;
  if tid is null then raise exception 'not_leader'; end if;
  if p_user is null or p_user = me or not exists (select 1 from public.team_members where user_id = p_user and team_id = tid) then
    raise exception 'not_in_team';
  end if;
  update public.teams set leader = p_user where id = tid;
  update public.team_members set vice = false where user_id = p_user;
  return public.team_view(tid, me);
end;
$$;

-- A new code (the old one and its invite link stop working).
create or replace function public.new_team_code()
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  tid bigint;
  c text;
  alphabet constant text := 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
begin
  perform public.study_room_guard(me);
  select m.team_id into tid from public.team_members m join public.teams t on t.id = m.team_id
   where m.user_id = me and t.leader = me;
  if tid is null then raise exception 'not_leader'; end if;
  perform public.team_guard(tid);
  loop
    c := '';
    for i in 1..6 loop
      c := c || substr(alphabet, 1 + floor(random() * length(alphabet))::int, 1);
    end loop;
    begin
      update public.teams set code = c where id = tid;
      exit;
    exception when unique_violation then
      -- try another code
    end;
  end loop;
  return public.team_view(tid, me);
end;
$$;

-- 副隊長 (團隊月卡 teams, at most 2).
create or replace function public.set_team_vice(p_user uuid, p_on boolean)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  tid bigint;
begin
  perform public.study_room_guard(me);
  select m.team_id into tid from public.team_members m join public.teams t on t.id = m.team_id
   where m.user_id = me and t.leader = me;
  if tid is null then raise exception 'not_leader'; end if;
  perform public.team_guard(tid);
  if p_user is null or p_user = me or not exists (select 1 from public.team_members where user_id = p_user and team_id = tid) then
    raise exception 'not_in_team';
  end if;
  if coalesce(p_on, false) then
    if not public.team_has_card(tid) then raise exception 'needs_team_card'; end if;
    perform 1 from public.teams where id = tid for update;
    if (select count(*) from public.team_members where team_id = tid and vice and user_id <> p_user) >= 2 then
      raise exception 'too_many_vice';
    end if;
  end if;
  update public.team_members set vice = coalesce(p_on, false) where user_id = p_user;
  return public.team_view(tid, me);
end;
$$;

-- A 團隊月卡 bought on Google Play (verify-purchase recorded it): 30 days for the buyer's team,
-- after any card still on. Once per purchase.
create or replace function public.activate_team_card(p_token text)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  tid bigint;
  pu public.purchases;
  st timestamptz;
begin
  perform public.study_room_guard(me);
  select * into pu from public.purchases where purchase_token = p_token;
  if pu.id is null or pu.user_id <> me or pu.status <> 'granted' or pu.product_id !~ '^team_card(_off[0-9]{2})?$' then
    raise exception 'no_team_card';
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

-- This month's 豪華通行證 from the team's 團隊月卡: the month ('2026-12'), once per player
-- and month (asking again gives the same month), at most 20 players per card.
create or replace function public.claim_team_pass()
returns text language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  tid bigint;
  mon text := public.team_pass_month();
  cid bigint;
begin
  perform public.study_room_guard(me);
  if exists (select 1 from public.team_pass_claims where user_id = me and month = mon) then return mon; end if;
  select team_id into tid from public.team_members where user_id = me;
  if tid is null then raise exception 'not_in_team'; end if;
  perform public.team_guard(tid);
  -- The card on now (the one that started first, if they were stacked).
  select c.id into cid from public.team_cards c
   where c.team_id = tid and c.starts_at <= now() and c.ends_at > now()
     and (c.purchase_token is null or exists (
       select 1 from public.purchases p where p.purchase_token = c.purchase_token and p.status = 'granted'))
   order by c.starts_at limit 1;
  if cid is null then raise exception 'no_team_card'; end if;
  perform 1 from public.team_cards where id = cid for update;
  if (select count(*) from public.team_pass_claims where card_id = cid) >= 20 then raise exception 'team_card_full'; end if;
  insert into public.team_pass_claims (user_id, month, team_id, card_id) values (me, mon, tid, cid) on conflict do nothing;
  return mon;
end;
$$;

revoke all on function public.my_team() from public, anon;
revoke all on function public.create_team(text) from public, anon;
revoke all on function public.join_team(text) from public, anon;
revoke all on function public.leave_team() from public, anon;
revoke all on function public.kick_team_member(uuid) from public, anon;
revoke all on function public.open_team_study_room() from public, anon;
revoke all on function public.prepare_team_raid(text, boolean) from public, anon;
revoke all on function public.begin_team_raid() from public, anon;
revoke all on function public.cancel_team_raid() from public, anon;
revoke all on function public.report_raid_focus(text, bigint, int, int) from public, anon;
revoke all on function public.raid_apply_hit(bigint, uuid, text, int) from public, anon, authenticated;
revoke all on function public.claim_raid_reward(bigint) from public, anon;
revoke all on function public.update_team(text, text, boolean, boolean, text, int) from public, anon;
revoke all on function public.set_team_vice(uuid, boolean) from public, anon;
revoke all on function public.transfer_team_leader(uuid) from public, anon;
revoke all on function public.new_team_code() from public, anon;
revoke all on function public.activate_team_card(text) from public, anon;
revoke all on function public.claim_team_pass() from public, anon;
grant execute on function public.my_team() to authenticated;
grant execute on function public.create_team(text) to authenticated;
grant execute on function public.join_team(text) to authenticated;
grant execute on function public.leave_team() to authenticated;
grant execute on function public.kick_team_member(uuid) to authenticated;
grant execute on function public.open_team_study_room() to authenticated;
grant execute on function public.prepare_team_raid(text, boolean) to authenticated;
grant execute on function public.begin_team_raid() to authenticated;
grant execute on function public.cancel_team_raid() to authenticated;
grant execute on function public.report_raid_focus(text, bigint, int, int) to authenticated;
grant execute on function public.claim_raid_reward(bigint) to authenticated;
grant execute on function public.update_team(text, text, boolean, boolean, text, int) to authenticated;
grant execute on function public.set_team_vice(uuid, boolean) to authenticated;
grant execute on function public.transfer_team_leader(uuid) to authenticated;
grant execute on function public.new_team_code() to authenticated;
grant execute on function public.activate_team_card(text) to authenticated;
grant execute on function public.claim_team_pass() to authenticated;


-- #####################################################################################
-- ##### sql/admin_web.sql
-- #####################################################################################

-- 孤島求生：管理後台（網站）要用的伺服器函式（競賽版）
-- 在 Supabase SQL Editor 執行一次；可重複執行。
-- 要先執行過：schema.sql、roles.sql、friends.sql、social.sql、moderation.sql、referral.sql、
-- gift_codes.sql、app_update.sql、tutorial.sql、daily_wheel.sql、cofocus.sql、feedback.sql、
-- leaderboard_prosperity.sql（上線中的資料庫應該都跑過了）。
--
-- 每支函式第一行都檢查 is_admin()：不是管理員的帳號呼叫只會得到 not_admin，什麼都讀不到。
-- 這份不改任何資料表，只新增函式；不用就不會有任何影響。

-- ---------------------------------------------------------------------------------------
-- 數據總覽
-- ---------------------------------------------------------------------------------------
-- 管理員帳號不算進任何統計（試玩、無限資源會讓數字失真）。看的是「現在」的身份組。
create or replace function public.is_staff(p_user uuid)
returns boolean language sql stable security definer set search_path = public as $$
  select exists (select 1 from public.profiles where id = p_user and role = 'admin');
$$;
revoke all on function public.is_staff(uuid) from public, anon, authenticated;

-- 1.0.9：可疑帳號（Google 測試機器人、審核帳號、登入一下就走的帳號）。回傳原因，不是就回 null。
-- 共同條件：不是管理員或榮譽、沒有任何付款紀錄、註冊超過 1 小時、Lv 1、專注 0 分鐘
-- （Google 測試實驗室的帳號不看等級和專注）。符合其中一種就算：
--   · 信箱 @cloudtestlabaccounts.com（Google Play 發布前報告的測試機器人）
--   · 沒設玩家 ID
--   · 信箱是「英文名.4～6 位數字@gmail.com」（Google 審核人員的帳號樣式，例如 lelathompson.49057@gmail.com）
create or replace function public.suspect_reason(p_user uuid)
returns text language sql stable security definer set search_path = public as $$
  select case
           when lower(coalesce(u.email, '')) like '%@cloudtestlabaccounts.com' then 'Google 測試機器人'
           when coalesce(s.focus_minutes, 0) > 0 or coalesce(s.level, 1) > 1 then null
           when p.username is null then '沒設玩家 ID、沒玩過'
           when lower(coalesce(u.email, '')) ~ '^[a-z]+\.[0-9]{4,6}@gmail\.com$' then 'Google 審核帳號樣式'
         end
    from public.profiles p
    left join auth.users u on u.id = p.id
    left join public.saves s on s.user_id = p.id
   where p.id = p_user
     and coalesce(p.role, 'default') not in ('admin', 'glory')
     and p.created_at < now() - interval '1 hour'
     and (to_regclass('public.purchases') is null
          or not exists (select 1 from public.purchases pu where pu.user_id = p.id));
$$;
revoke all on function public.suspect_reason(uuid) from public, anon, authenticated;

-- 玩家數據、玩家列表用的「機器人」＝ 可疑帳號。
create or replace function public.is_test_bot(p_user uuid)
returns boolean language sql stable security definer set search_path = public as $$
  select public.suspect_reason(p_user) is not null;
$$;
revoke all on function public.is_test_bot(uuid) from public, anon, authenticated;

-- 「活躍」= 那天有上傳存檔、專注或轉轉盤的帳號（近似值：存檔歷史只留最近幾份）。
create or replace function public.admin_stats()
returns jsonb language plpgsql stable security definer set search_path = public as $$
declare
  today date := (now() at time zone 'Asia/Taipei')::date;
  out jsonb;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  with staff as (select id from public.profiles where role = 'admin'
                 union select id from public.profiles where public.is_test_bot(id)),  -- 1.0.9：機器人也不算
  pl as (select * from public.profiles where id not in (select id from staff)),
  sv as (select * from public.saves where user_id not in (select id from staff)),
  fs as (select * from public.focus_sessions where user_id not in (select id from staff)),
  ws as (select * from public.daily_wheel_spins where user_id not in (select id from staff)),
  act as (
    select user_id, (created_at at time zone 'Asia/Taipei')::date d from public.save_history where created_at > now() - interval '31 days'
    union select user_id, (updated_at at time zone 'Asia/Taipei')::date from sv where updated_at > now() - interval '31 days'
    union select user_id, (started_at at time zone 'Asia/Taipei')::date from fs where started_at > now() - interval '31 days'
    union select user_id, day from ws where day > today - 31
    union select user_id, day from public.daily_active where day > today - 31
  ),
  real_act as (select * from act where user_id not in (select id from staff)),
  days as (select generate_series(today - 13, today, interval '1 day')::date d)
  select jsonb_build_object(
    'players',        (select count(*) from pl),
    'bots',           (select count(*) from public.profiles where public.is_test_bot(id)),
    'with_save',      (select count(*) from sv),
    'new_today',      (select count(*) from pl where (created_at at time zone 'Asia/Taipei')::date = today),
    'new_7d',         (select count(*) from pl where created_at > now() - interval '7 days'),
    'active_today',   (select count(distinct user_id) from real_act where d = today),
    'active_7d',      (select count(distinct user_id) from real_act where d > today - 7),
    'active_30d',     (select count(distinct user_id) from real_act where d > today - 30),
    'focus_minutes',  (select coalesce(sum(focus_minutes), 0) from sv),
    'focus_today',    (select coalesce(sum(extract(epoch from ended_at - started_at) / 60), 0)::bigint
                         from fs where (started_at at time zone 'Asia/Taipei')::date = today),
    'sessions_today', (select count(*) from fs where (started_at at time zone 'Asia/Taipei')::date = today),
    'avg_level',      (select coalesce(round(avg(level), 1), 0) from sv),
    'flagged',        (select count(*) from sv where flagged),
    'friendships',    (select count(*) from public.friendships f where f.status = 'accepted'
                         and f.requester not in (select id from staff) and f.addressee not in (select id from staff)),
    'gifts_7d',       (select count(*) from public.gifts g where g.created_at > now() - interval '7 days' and g.sender not in (select id from staff)),
    'cofocus_7d',     (select count(*) from public.cofocus_claims c where c.day > today - 7 and c.user_id not in (select id from staff)),
    'codes_7d',       (select count(*) from public.gift_code_redemptions r where r.redeemed_at > now() - interval '7 days' and r.user_id not in (select id from staff)),
    'wheel_today',    (select count(*) from ws where day = today),
    'roles',          (select coalesce(jsonb_object_agg(role, n), '{}') from (select role, count(*) n from public.profiles group by role) r),
    'levels',         (select coalesce(jsonb_agg(jsonb_build_object('band', band, 'n', n) order by band), '[]')
                         from (select least(level / 10, 10) * 10 band, count(*) n from sv group by 1) b),
    'versions',       (select coalesce(jsonb_agg(jsonb_build_object('version', app_version, 'n', n) order by n desc), '[]')
                         from (select app_version, count(*) n from sv
                                where updated_at > now() - interval '30 days' group by 1 order by 2 desc limit 8) v),
    'wheel_prizes',   (select coalesce(jsonb_agg(jsonb_build_object('prize', prize, 'n', n) order by n desc), '[]')
                         from (select prize, count(*) n from ws where day > today - 7 group by 1) w),
    'daily',          (select jsonb_agg(jsonb_build_object(
                          'day', days.d,
                          'active', (select count(distinct user_id) from real_act where real_act.d = days.d),
                          'new', (select count(*) from pl where (pl.created_at at time zone 'Asia/Taipei')::date = days.d),
                          'focus', (select coalesce(sum(extract(epoch from ended_at - started_at) / 60), 0)::bigint
                                      from fs where (fs.started_at at time zone 'Asia/Taipei')::date = days.d)
                        ) order by days.d) from days)
  ) into out;
  return out;
end;
$$;

-- ---------------------------------------------------------------------------------------
-- 玩家
-- ---------------------------------------------------------------------------------------
-- 搜尋 玩家 ID、暱稱或島名（空字串 = 最近上線的人）。p_filter: 'all'、'admin'、'glory'、'flagged'、'new'。
-- 1.0.0：多回傳帳號編號（id），還沒設定玩家 ID 的帳號也能點開、管理；也能用帳號編號搜尋。
drop function if exists public.admin_players(text, text);
create or replace function public.admin_players(p_query text default '', p_filter text default 'all')
returns table (username text, name text, island_name text, role text, level int, focus_minutes bigint,
               prosperity int, flagged boolean, app_version text, created_at timestamptz, last_save_at timestamptz,
               id uuid)
language plpgsql stable security definer set search_path = public as $$
declare
  q text := '%' || replace(replace(replace(coalesce(trim(p_query), ''), '\', '\\'), '%', '\%'), '_', '\_') || '%';
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  return query
    select p.username::text, p.display_name, coalesce(s.island_name, p.island_name), p.role,
           coalesce(s.level, 1), coalesce(s.focus_minutes, 0), coalesce(s.prosperity, 0), coalesce(s.flagged, false),
           s.app_version, p.created_at, s.updated_at, p.id
      from public.profiles p
      left join public.saves s on s.user_id = p.id
     where (coalesce(trim(p_query), '') = ''
            or p.username::text ilike q or p.display_name ilike q or p.id::text = lower(trim(p_query))
            or s.island_name ilike q or p.island_name ilike q)
       and case coalesce(p_filter, 'all')
             when 'admin' then p.role = 'admin'
             when 'glory' then p.role = 'glory'
             when 'flagged' then coalesce(s.flagged, false)
             when 'noid' then p.username is null
             when 'new' then p.created_at > now() - interval '7 days'
             when 'bots' then public.is_test_bot(p.id)
             else true end
       -- 1.0.9：測試機器人只在「機器人」篩選或搜尋時出現。
       and (coalesce(p_filter, 'all') = 'bots' or coalesce(trim(p_query), '') <> '' or not public.is_test_bot(p.id))
     order by s.updated_at desc nulls last, p.created_at desc
     limit 200;
end;
$$;

-- 一個玩家的詳細資料（用玩家 ID 或帳號編號找，見 ops.sql 的 admin_user_ref）。
create or replace function public.admin_player(p_username text)
returns jsonb language plpgsql stable security definer set search_path = public as $$
declare
  them uuid;
  pl jsonb;
  out jsonb;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  them := public.admin_user_ref(p_username);
  if them is null then raise exception 'user_not_found'; end if;
  select s.data #> '{tables,player,0}' into pl from public.saves s where s.user_id = them;
  select jsonb_build_object(
    'id', p.id, 'username', p.username::text, 'name', p.display_name, 'island_name', coalesce(s.island_name, p.island_name),
    'role', p.role, 'created_at', p.created_at, 'email', u.email, 'last_sign_in_at', u.last_sign_in_at,
    'provider', u.raw_app_meta_data ->> 'provider',
    'referral_code', p.referral_code::text, 'referral_claimed', p.referral_claimed,
    'save', case when s.user_id is null then null else jsonb_build_object(
        'level', s.level, 'focus_minutes', s.focus_minutes, 'prosperity', s.prosperity, 'land', s.land,
        'flagged', s.flagged, 'app_version', s.app_version, 'revision', s.revision, 'updated_at', s.updated_at,
        'bytes', octet_length(s.data::text),
        'coins', pl -> 'coins', 'diamonds', pl -> 'diamonds', 'hp', pl -> 'hp', 'xp', pl -> 'xp',
        'flags', pl -> 'expansionFlags', 'streak', pl -> 'streakCount', 'best_streak', pl -> 'bestStreak',
        'buildings', jsonb_array_length(coalesce(s.data #> '{tables,building}', '[]')),
        'tiles', jsonb_array_length(coalesce(s.data #> '{tables,tile}', '[]'))) end,
    'friends', (select count(*) from public.friendships f where f.status = 'accepted' and them in (f.requester, f.addressee)),
    'referees', (select count(*) from public.referrals r where r.referrer = them),
    'referred_by', (select rp.username::text from public.referrals r join public.profiles rp on rp.id = r.referrer where r.referee = them),
    'open_reports', (select count(*) from public.player_reports r where r.target = them and r.resolved_at is null),
    'all_reports', (select count(*) from public.player_reports r where r.target = them),
    'blocked_by', (select count(*) from public.player_blocks b where b.blocked = them),
    'feedback', (select count(*) from public.feedback f where f.user_id = them),
    'tutorial_generation', coalesce((select generation from public.tutorial_reissues t where t.user_id = them), 0),
    'codes', (select coalesce(jsonb_agg(jsonb_build_object('code', r.code::text, 'at', r.redeemed_at) order by r.redeemed_at desc), '[]')
                from public.gift_code_redemptions r where r.user_id = them),
    'moderated', (select coalesce(jsonb_agg(jsonb_build_object('kind', m.kind, 'value', m.value, 'at', m.at) order by m.at desc), '[]')
                    from public.moderated_names m where m.user_id = them),
    'sessions', (select coalesce(jsonb_agg(jsonb_build_object('started_at', x.started_at,
                    'minutes', round(extract(epoch from x.ended_at - x.started_at) / 60)) order by x.started_at desc), '[]')
                   from (select * from public.focus_sessions f where f.user_id = them order by f.started_at desc limit 10) x),
    'history', (select coalesce(jsonb_agg(jsonb_build_object('revision', h.revision, 'app_version', h.app_version,
                    'at', h.created_at, 'bytes', octet_length(h.data::text)) order by h.created_at desc), '[]')
                  from (select * from public.save_history h where h.user_id = them order by h.created_at desc limit 10) h)
  ) into out
  from public.profiles p
  join auth.users u on u.id = p.id
  left join public.saves s on s.user_id = p.id
  where p.id = them;
  return out;
end;
$$;

-- 身份組：'admin'、'glory'（榮譽）或 'default'。不能把自己的管理員拿掉（避免沒有人能登入後台）。
create or replace function public.admin_set_role(p_username text, p_role text)
returns void language plpgsql security definer set search_path = public as $$
declare
  them uuid;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  if p_role not in ('admin', 'glory', 'default') then raise exception 'bad_role'; end if;
  them := public.admin_user_ref(p_username);
  if them is null then raise exception 'user_not_found'; end if;
  if them = auth.uid() and p_role <> 'admin' then raise exception 'cannot_demote_self'; end if;
  update public.profiles set role = p_role where id = them;
end;
$$;

-- 存檔標記（flagged）：標記的存檔不會上排行榜、不能送免費禮物。誤判時可以解除。
create or replace function public.admin_set_flag(p_username text, p_flagged boolean)
returns void language plpgsql security definer set search_path = public as $$
declare
  them uuid;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  them := public.admin_user_ref(p_username);
  if them is null then raise exception 'user_not_found'; end if;
  update public.saves set flagged = p_flagged where user_id = them;
  if not found then raise exception 'no_save'; end if;
end;
$$;

-- 重新發新手教學（玩家下次開 App 時會再跑一次教學，章節獎勵不會重複給）。回傳成功的人數。
create or replace function public.admin_reissue_tutorial(p_usernames text[])
returns int language plpgsql security definer set search_path = public as $$
declare
  n int := 0;
  them uuid;
  name text;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  if p_usernames is null or cardinality(p_usernames) > 500 then raise exception 'bad_list'; end if;
  foreach name in array p_usernames loop
    them := public.admin_user_ref(name);
    if them is not null then
      insert into public.tutorial_reissues (user_id, generation) values (them, 1)
      on conflict (user_id) do update set generation = public.tutorial_reissues.generation + 1, reissued_at = now();
      n := n + 1;
    end if;
  end loop;
  return n;
end;
$$;

-- 清除暱稱／島名（和結案檢舉一樣會禁止這個玩家再用同一個名字），但不動檢舉。
create or replace function public.admin_clear_names(p_username text, p_clear_name boolean, p_clear_island boolean)
returns void language plpgsql security definer set search_path = public as $$
declare
  them uuid;
  old_name text;
  old_island text;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  select p.id, p.display_name, coalesce(s.island_name, p.island_name) into them, old_name, old_island
    from public.profiles p left join public.saves s on s.user_id = p.id
   where p.id = public.admin_user_ref(p_username);
  if them is null then raise exception 'user_not_found'; end if;
  if p_clear_name and old_name is not null then
    insert into public.moderated_names (user_id, kind, value) values (them, 'name', old_name) on conflict do nothing;
    update public.profiles set display_name = null where id = them;
  end if;
  if p_clear_island and old_island is not null then
    insert into public.moderated_names (user_id, kind, value) values (them, 'island', old_island) on conflict do nothing;
    update public.profiles set island_name = null where id = them;
    update public.saves set island_name = null where user_id = them;
  end if;
end;
$$;

-- ---------------------------------------------------------------------------------------
-- 禮包碼
-- ---------------------------------------------------------------------------------------
create or replace function public.admin_gift_codes()
returns table (code text, reward jsonb, max_uses int, uses int, starts_at timestamptz, ends_at timestamptz,
               active boolean, note text, created_at timestamptz, last_used_at timestamptz)
language plpgsql stable security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  return query
    select c.code::text, c.reward, c.max_uses, c.uses, c.starts_at, c.ends_at, c.active, c.note, c.created_at,
           (select max(r.redeemed_at) from public.gift_code_redemptions r where r.code = c.code)
      from public.gift_codes c
     order by c.created_at desc;
end;
$$;

-- 檢查獎勵內容：只收 App 認得的欄位，數量要合理。
create or replace function public.admin_gift_reward_ok(r jsonb)
returns boolean language plpgsql immutable set search_path = public as $$
declare
  k text;
  v jsonb;
begin
  if r is null or jsonb_typeof(r) <> 'object' or r = '{}'::jsonb then return false; end if;
  for k, v in select * from jsonb_each(r) loop
    if k in ('coins', 'diamonds', 'flags', 'shopSaleHours') then
      if jsonb_typeof(v) <> 'number' or (v #>> '{}')::numeric <> trunc((v #>> '{}')::numeric) then return false; end if;
      if (v #>> '{}')::numeric < 0
         or (k = 'coins' and (v #>> '{}')::numeric > 10000000)
         or (k = 'diamonds' and (v #>> '{}')::numeric > 100000)
         or (k = 'flags' and (v #>> '{}')::numeric > 1000)
         or (k = 'shopSaleHours' and (v #>> '{}')::numeric > 720) then return false; end if;
    elsif k = 'coinMultiplier' then
      if jsonb_typeof(v) <> 'number' or (v #>> '{}')::numeric not between 1 and 10 then return false; end if;
    elsif k in ('items', 'buildings') then
      if jsonb_typeof(v) <> 'object' then return false; end if;
      if exists (select 1 from jsonb_each(v) e
                  where e.key !~ '^[A-Z0-9_]{1,40}$' or jsonb_typeof(e.value) <> 'number'
                     or (e.value #>> '{}')::numeric not between 1 and 999
                     or (e.value #>> '{}')::numeric <> trunc((e.value #>> '{}')::numeric)) then return false; end if;
    elsif k = 'raids' then
      -- 1.0.0：副本（App 的副本代號，小寫），每種 1～10 個，放進背包。
      if jsonb_typeof(v) <> 'object' then return false; end if;
      if exists (select 1 from jsonb_each(v) e
                  where e.key !~ '^[a-z][a-z_]{0,40}$' or jsonb_typeof(e.value) <> 'number'
                     or (e.value #>> '{}')::numeric not between 1 and 10
                     or (e.value #>> '{}')::numeric <> trunc((e.value #>> '{}')::numeric)) then return false; end if;
    else
      return false;
    end if;
  end loop;
  return true;
end;
$$;

-- 新增（p_new = true，碼已存在就失敗）或修改一個禮包碼。已經被用過的次數不會變。
create or replace function public.admin_save_gift_code(
  p_code text, p_reward jsonb, p_max_uses int, p_starts_at timestamptz, p_ends_at timestamptz,
  p_note text, p_active boolean, p_new boolean)
returns void language plpgsql security definer set search_path = public as $$
declare
  c text := trim(p_code);
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  if c is null or char_length(c) not between 4 and 32 or c !~ '^[A-Za-z0-9_-]+$' then raise exception 'bad_code'; end if;
  if not public.admin_gift_reward_ok(p_reward) then raise exception 'bad_reward'; end if;
  if p_max_uses is not null and p_max_uses < 1 then raise exception 'bad_max_uses'; end if;
  if p_starts_at is not null and p_ends_at is not null and p_ends_at <= p_starts_at then raise exception 'bad_dates'; end if;
  if char_length(coalesce(p_note, '')) > 200 then raise exception 'bad_note'; end if;
  if p_new then
    if exists (select 1 from public.gift_codes g where g.code = c::citext) then raise exception 'code_exists'; end if;
    insert into public.gift_codes (code, reward, max_uses, starts_at, ends_at, note, active)
    values (c, p_reward, p_max_uses, p_starts_at, p_ends_at, nullif(trim(p_note), ''), coalesce(p_active, true));
  else
    update public.gift_codes g
       set reward = p_reward, max_uses = p_max_uses, starts_at = p_starts_at, ends_at = p_ends_at,
           note = nullif(trim(p_note), ''), active = coalesce(p_active, g.active)
     where g.code = c::citext;
    if not found then raise exception 'code_not_found'; end if;
  end if;
end;
$$;

create or replace function public.admin_set_gift_code_active(p_code text, p_active boolean)
returns void language plpgsql security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  update public.gift_codes set active = p_active where code = trim(p_code)::citext;
  if not found then raise exception 'code_not_found'; end if;
end;
$$;

-- 刪掉禮包碼（連同兌換紀錄）。已經兌換的玩家獎勵不會被收回。
create or replace function public.admin_delete_gift_code(p_code text)
returns void language plpgsql security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  delete from public.gift_codes where code = trim(p_code)::citext;
  if not found then raise exception 'code_not_found'; end if;
end;
$$;

create or replace function public.admin_gift_code_redemptions(p_code text)
returns table (username text, name text, level int, redeemed_at timestamptz)
language plpgsql stable security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  return query
    select p.username::text, public.player_name(r.user_id), s.level, r.redeemed_at
      from public.gift_code_redemptions r
      left join public.profiles p on p.id = r.user_id
      left join public.saves s on s.user_id = r.user_id
     where r.code = trim(p_code)::citext
     order by r.redeemed_at desc
     limit 1000;
end;
$$;

-- 清空一個碼的兌換紀錄（測試用的碼要再測一次時用）。p_username 有填就只清那個人。
create or replace function public.admin_reset_gift_code(p_code text, p_username text default null)
returns int language plpgsql security definer set search_path = public as $$
declare
  n int;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  delete from public.gift_code_redemptions r
   where r.code = trim(p_code)::citext
     and (p_username is null or r.user_id = public.admin_user_ref(p_username));
  get diagnostics n = row_count;
  update public.gift_codes g
     set uses = (select count(*) from public.gift_code_redemptions r where r.code = g.code)
   where g.code = trim(p_code)::citext;
  return n;
end;
$$;

-- ---------------------------------------------------------------------------------------
-- App 設定（強制更新）
-- ---------------------------------------------------------------------------------------
create or replace function public.admin_app_settings()
returns table (key text, value text)
language plpgsql stable security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  return query select a.key, a.value from public.app_settings a where a.key in ('min_version_code', 'update_message') order by a.key;
end;
$$;

create or replace function public.admin_set_app_setting(p_key text, p_value text)
returns void language plpgsql security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  if p_key = 'min_version_code' then
    if p_value !~ '^[0-9]{1,9}$' then raise exception 'bad_value'; end if;
  elsif p_key = 'update_message' then
    if char_length(coalesce(p_value, '')) > 300 then raise exception 'bad_value'; end if;
  else
    raise exception 'bad_key';
  end if;
  insert into public.app_settings (key, value) values (p_key, coalesce(p_value, ''))
  on conflict (key) do update set value = excluded.value;
end;
$$;

-- ---------------------------------------------------------------------------------------
-- 名稱過濾
-- ---------------------------------------------------------------------------------------
create or replace function public.admin_banned_words()
returns table (word text)
language plpgsql stable security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  return query select w.word from public.banned_words w order by w.word;
end;
$$;

-- 加入多個禁用詞（自動轉小寫、去掉空白和符號，和比對時的規則一樣）。回傳新加入的數量。
create or replace function public.admin_add_banned_words(p_words text[])
returns int language plpgsql security definer set search_path = public as $$
declare
  n int;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  if p_words is null or cardinality(p_words) > 500 then raise exception 'bad_list'; end if;
  insert into public.banned_words (word)
  select distinct w from (select regexp_replace(lower(x), '[\s._\-·・*]+', '', 'g') w from unnest(p_words) x) t
   where char_length(w) between 1 and 30
  on conflict do nothing;
  get diagnostics n = row_count;
  return n;
end;
$$;

create or replace function public.admin_remove_banned_word(p_word text)
returns void language plpgsql security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  delete from public.banned_words where word = p_word;
end;
$$;

-- 試試看一個名字會不會被擋；回傳擋到它的詞（沒有 = 可以用）。
create or replace function public.admin_check_name(p_name text)
returns text[] language plpgsql stable security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  return coalesce((select array_agg(w.word order by w.word) from public.banned_words w
                    where position(w.word in regexp_replace(lower(p_name), '[\s._\-·・*]+', '', 'g')) > 0), '{}');
end;
$$;

-- 被管理員清除過的名字（玩家不能再改回這些名字）。
create or replace function public.admin_moderated_names()
returns table (username text, kind text, value text, at timestamptz)
language plpgsql stable security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  return query
    select p.username::text, m.kind, m.value, m.at
      from public.moderated_names m left join public.profiles p on p.id = m.user_id
     order by m.at desc limit 500;
end;
$$;

-- 解除：玩家之後可以再用這個名字（不會自動把名字改回去）。
create or replace function public.admin_unmoderate_name(p_username text, p_kind text, p_value text)
returns void language plpgsql security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  delete from public.moderated_names m
   where m.user_id = public.admin_user_ref(p_username)
     and m.kind = p_kind and m.value = p_value;
end;
$$;

-- ---------------------------------------------------------------------------------------
-- 邀請碼（推薦）排行
-- ---------------------------------------------------------------------------------------
create or replace function public.admin_referrals()
returns table (username text, name text, referral_code text, referees bigint, claimed int, last_at timestamptz)
language plpgsql stable security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  return query
    select p.username::text, public.player_name(p.id), p.referral_code::text, count(*), p.referral_claimed, max(r.created_at)
      from public.referrals r join public.profiles p on p.id = r.referrer
     group by p.id, p.username, p.referral_code, p.referral_claimed
     order by count(*) desc, max(r.created_at) desc
     limit 200;
end;
$$;

-- ---------------------------------------------------------------------------------------
-- 權限：只給登入的帳號（函式裡面再檢查是不是管理員）
-- ---------------------------------------------------------------------------------------
do $$
declare
  f text;
begin
  foreach f in array array[
    'admin_stats()', 'admin_players(text, text)', 'admin_player(text)', 'admin_set_role(text, text)',
    'admin_set_flag(text, boolean)', 'admin_reissue_tutorial(text[])', 'admin_clear_names(text, boolean, boolean)',
    'admin_gift_codes()', 'admin_gift_reward_ok(jsonb)',
    'admin_save_gift_code(text, jsonb, int, timestamptz, timestamptz, text, boolean, boolean)',
    'admin_set_gift_code_active(text, boolean)', 'admin_delete_gift_code(text)', 'admin_gift_code_redemptions(text)',
    'admin_reset_gift_code(text, text)', 'admin_app_settings()', 'admin_set_app_setting(text, text)',
    'admin_banned_words()', 'admin_add_banned_words(text[])', 'admin_remove_banned_word(text)', 'admin_check_name(text)',
    'admin_moderated_names()', 'admin_unmoderate_name(text, text, text)', 'admin_referrals()'
  ] loop
    execute format('revoke all on function public.%s from public, anon', f);
    execute format('grant execute on function public.%s to authenticated', f);
  end loop;
end $$;

-- =======================================================================================
-- 第三版：操作紀錄、存檔回復、系統信件、停權、限時活動、留存率、新手教學完成率、經濟監控
-- 要先執行 docs/supabase/ops.sql（系統信件、停權、限時活動、每日上線的資料表）。
-- =======================================================================================

do $$ begin
  if to_regclass('public.admin_mail') is null or to_regclass('public.bans') is null or to_regclass('public.daily_active') is null then
    raise exception '請先執行 docs/supabase/ops.sql，再執行這份 admin_web.sql';
  end if;
  -- 2026/11：信件的排程和多位收件人在 ops.sql（玩家讀信的函式也在那裡），要先重新執行。
  if to_regclass('public.admin_mail_recipients') is null then
    raise exception '請先重新執行一次 ops.sql（新版：信件排程、多位收件人），再執行這份 admin_web.sql';
  end if;
end $$;

create or replace function public.jnum(x jsonb) returns numeric language sql immutable as $$
  select case when jsonb_typeof(x) = 'number' then (x #>> '{}')::numeric end;
$$;

-- ---------------------------------------------------------------------------------------
-- 操作紀錄：管理員改了什麼，由資料表的觸發器自動記下（App 裡的管理員工具和這個網站都算）。
-- 在 SQL Editor 直接改的也會記，管理員欄位是空的（顯示成「SQL Editor」）。
-- ---------------------------------------------------------------------------------------
create table if not exists public.admin_log (
  id      bigint generated always as identity primary key,
  at      timestamptz not null default now(),
  admin   uuid,
  action  text not null,
  target  text,
  detail  jsonb
);
create index if not exists admin_log_at on public.admin_log (at desc);
alter table public.admin_log enable row level security;

create or replace function public.admin_log_write()
returns trigger language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  admin_me boolean := me is not null and public.is_admin();
  -- Tables only admins write: changes from the SQL Editor (no signed-in user) count too.
  admin_table boolean := tg_table_name in ('announcements', 'gift_codes', 'app_settings', 'banned_words', 'bans', 'admin_mail', 'live_events');
  r record := case when tg_op = 'DELETE' then old else new end;
  act text;
  tgt text;
  det jsonb;
  who text;
begin
  if not (admin_me or (me is null and admin_table)) then return null; end if;
  case tg_table_name
    when 'announcements' then
      tgt := r.title;
      act := case tg_op when 'INSERT' then '發布公告' when 'DELETE' then '刪除公告'
             else case when old.retracted_at is null and new.retracted_at is not null then '撤回公告'
                       when old.retracted_at is not null and new.retracted_at is null then '恢復公告' else '編輯公告' end end;
    when 'gift_codes' then
      tgt := r.code::text;
      if tg_op = 'UPDATE' and old.uses is distinct from new.uses and old.reward = new.reward and old.active = new.active
         and old.max_uses is not distinct from new.max_uses and old.ends_at is not distinct from new.ends_at then
        return null;  -- a player redeemed it, or a reset (logged on the redemptions)
      end if;
      act := case tg_op when 'INSERT' then '新增禮包碼' when 'DELETE' then '刪除禮包碼'
             else case when old.active <> new.active then case when new.active then '啟用禮包碼' else '停用禮包碼' end else '編輯禮包碼' end end;
      det := jsonb_build_object('reward', r.reward, 'max_uses', r.max_uses);
    when 'gift_code_redemptions' then
      if tg_op <> 'DELETE' then return null; end if;
      act := '清除禮包碼兌換紀錄'; tgt := old.code::text;
      det := jsonb_build_object('player', (select username::text from public.profiles where id = old.user_id));
    when 'app_settings' then
      act := '修改 App 設定'; tgt := r.key; det := jsonb_build_object('value', r.value);
      if tg_op = 'UPDATE' then
        if old.value = new.value then return null; end if;
        det := det || jsonb_build_object('before', old.value);
      end if;
    when 'banned_words' then
      act := case tg_op when 'INSERT' then '加入禁用詞' else '移除禁用詞' end; tgt := r.word;
    when 'moderated_names' then
      if tg_op <> 'DELETE' then return null; end if;
      act := '解除被清除的名字'; tgt := (select username::text from public.profiles where id = old.user_id);
      det := jsonb_build_object('kind', old.kind, 'value', old.value);
    when 'profiles' then
      if tg_op <> 'UPDATE' or new.id = me then return null; end if;
      tgt := new.username::text;
      if old.role is distinct from new.role then
        act := '修改身份組'; det := jsonb_build_object('from', old.role, 'to', new.role);
      elsif old.display_name is not null and new.display_name is null then
        act := '清除暱稱'; det := jsonb_build_object('value', old.display_name);
      elsif old.island_name is not null and new.island_name is null then
        act := '清除島名'; det := jsonb_build_object('value', old.island_name);
      else
        return null;
      end if;
    when 'saves' then
      if tg_op <> 'UPDATE' or new.user_id = me then return null; end if;
      tgt := (select username::text from public.profiles where id = new.user_id);
      if new.device_id = 'admin-restore' and new.revision <> old.revision then
        -- 存檔健檢的「套用校正」也是這樣送到玩家手機，用 island.admin_action 分辨。
        act := coalesce(nullif(current_setting('island.admin_action', true), ''), '回復存檔');
        det := jsonb_build_object('revision', new.revision);
      elsif old.flagged is distinct from new.flagged then
        act := case when new.flagged then '標記存檔' else '解除存檔標記' end;
      else
        return null;
      end if;
    when 'feedback' then
      tgt := '#' || r.id;
      if tg_op = 'DELETE' then act := '刪除回饋'; det := jsonb_build_object('body', left(old.body, 80));
      elsif old.done is distinct from new.done then act := case when new.done then '標記已處理' else '改回未處理' end;
      else return null; end if;
    when 'feedback_messages' then
      tgt := '#' || r.feedback_id;
      if tg_op = 'INSERT' then
        act := case when new.kind = 'thanks' then '送謝禮' else '回覆回饋' end;
        det := case when new.kind = 'thanks' then jsonb_build_object('coins', new.coins, 'diamonds', new.diamonds) else jsonb_build_object('body', left(new.body, 80)) end;
      elsif old.retracted_at is null and new.retracted_at is not null then act := '撤回回覆';
      elsif old.body is distinct from new.body then act := '編輯回覆'; det := jsonb_build_object('body', left(new.body, 80));
      else return null; end if;
    when 'player_reports' then
      if tg_op <> 'UPDATE' or not (old.resolved_at is null and new.resolved_at is not null) then return null; end if;
      act := '結案檢舉'; tgt := (select username::text from public.profiles where id = new.target);
    when 'tutorial_reissues' then
      act := '重發新手教學'; tgt := (select username::text from public.profiles where id = r.user_id);
    when 'bans' then
      tgt := (select username::text from public.profiles where id = r.user_id);
      act := case tg_op when 'DELETE' then '解除停權'
                        when 'UPDATE' then case when old.until is null or old.until > now() then '修改停權' else '停權' end
                        else '停權' end;
      if tg_op <> 'DELETE' then det := jsonb_build_object('kind', new.kind, 'reason', new.reason, 'until', new.until); end if;
    when 'admin_mail' then
      tgt := coalesce((select username::text from public.profiles where id = r.target), case when r.group_mail then '多位玩家' else '全部玩家' end);
      if tg_op = 'INSERT' then act := '寄系統信件'; det := jsonb_build_object('title', new.title, 'reward', new.reward, 'send_at', new.send_at);
      elsif tg_op = 'UPDATE' and old.deleted_at is null and new.deleted_at is not null then
        act := '刪除系統信件'; det := jsonb_build_object('title', new.title);
      elsif tg_op = 'UPDATE' and old.retracted_at is distinct from new.retracted_at then
        act := case when new.retracted_at is null then '恢復系統信件' else '撤回系統信件' end; det := jsonb_build_object('title', new.title);
      elsif tg_op = 'UPDATE' and (old.title, old.body, old.reward, old.expire_at, old.send_at) is distinct from (new.title, new.body, new.reward, new.expire_at, new.send_at) then
        act := '編輯系統信件'; det := jsonb_build_object('title', new.title, 'before', old.title);
      else return null; end if;
    when 'live_events' then
      tgt := r.title;
      act := case tg_op when 'INSERT' then '新增活動' when 'DELETE' then '刪除活動'
             else case when old.retracted_at is null and new.retracted_at is not null then '提早結束活動' else '編輯活動' end end;
      det := jsonb_build_object('kind', r.kind, 'percent', r.percent, 'starts_at', r.starts_at, 'ends_at', r.ends_at);
    else
      return null;
  end case;
  insert into public.admin_log (admin, action, target, detail) values (me, act, tgt, det);
  return null;
exception when others then
  return null;  -- the log never gets in the way of the change itself
end;
$$;

do $$
declare
  t text;
begin
  foreach t in array array['announcements', 'gift_codes', 'gift_code_redemptions', 'app_settings', 'banned_words', 'moderated_names',
                           'profiles', 'saves', 'feedback', 'feedback_messages', 'player_reports', 'tutorial_reissues',
                           'bans', 'admin_mail', 'live_events'] loop
    if to_regclass('public.' || t) is not null then
      execute format('drop trigger if exists %I on public.%I', t || '_admin_log', t);
      execute format('create trigger %I after insert or update or delete on public.%I for each row execute function public.admin_log_write()', t || '_admin_log', t);
    end if;
  end loop;
end $$;

create or replace function public.admin_audit_log(p_query text default '', p_limit int default 200)
returns table (id bigint, at timestamptz, admin_username text, action text, target text, detail jsonb)
language plpgsql stable security definer set search_path = public as $$
declare
  q text := '%' || coalesce(trim(p_query), '') || '%';
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  return query
    select l.id, l.at, p.username::text, l.action, l.target, l.detail
      from public.admin_log l left join public.profiles p on p.id = l.admin
     where coalesce(trim(p_query), '') = '' or l.action ilike q or l.target ilike q or p.username::text ilike q or l.detail::text ilike q
     order by l.at desc
     limit least(greatest(coalesce(p_limit, 200), 1), 1000);
end;
$$;

-- ---------------------------------------------------------------------------------------
-- 每次上傳存檔時記下：金幣、鑽石、新手教學進度（給經濟監控和教學完成率），
-- 每天第一次上傳前的存檔（給存檔回復，留 3 天），以及今天有上線（給留存率）。
-- ---------------------------------------------------------------------------------------
create table if not exists public.player_stats (
  user_id       uuid primary key references auth.users (id) on delete cascade,
  coins         bigint,
  diamonds      bigint,
  xp            bigint,
  tutorial_step int,
  tutorial_done boolean,
  updated_at    timestamptz not null default now()
);
create table if not exists public.economy_daily (
  user_id        uuid not null references auth.users (id) on delete cascade,
  day            date not null,
  coins_start    bigint,
  coins_end      bigint,
  diamonds_start bigint,
  diamonds_end   bigint,
  primary key (user_id, day)
);
create index if not exists economy_daily_day on public.economy_daily (day);
create table if not exists public.save_snapshots (
  id          bigint generated always as identity primary key,
  user_id     uuid not null references auth.users (id) on delete cascade,
  day         date not null,
  revision    bigint not null,
  data        jsonb not null,
  db_version  int,
  app_version text,
  saved_at    timestamptz,
  unique (user_id, day)
);
alter table public.player_stats enable row level security;
alter table public.economy_daily enable row level security;
alter table public.save_snapshots enable row level security;

create or replace function public.saves_track()
returns trigger language plpgsql security definer set search_path = public as $$
declare
  today date := (now() at time zone 'Asia/Taipei')::date;
  pl jsonb := new.data #> '{tables,player,0}';
  c bigint := public.jnum(pl -> 'coins');
  d bigint := public.jnum(pl -> 'diamonds');
  c0 bigint := c;
  d0 bigint := d;
begin
  if tg_op = 'UPDATE' then
    c0 := public.jnum(old.data #> '{tables,player,0,coins}');
    d0 := public.jnum(old.data #> '{tables,player,0,diamonds}');
    -- The island as it was before today's first upload: a restore point.
    if not exists (select 1 from public.save_snapshots s where s.user_id = new.user_id and s.day = today) then
      insert into public.save_snapshots (user_id, day, revision, data, db_version, app_version, saved_at)
      values (old.user_id, today, old.revision, old.data, old.db_version, old.app_version, old.updated_at)
      on conflict do nothing;
      delete from public.save_snapshots s where s.user_id = new.user_id and s.day < today - 2;
    end if;
  end if;
  -- Admin accounts: keep the restore point above, but stay out of the numbers.
  if public.is_staff(new.user_id) then return null; end if;
  insert into public.daily_active (user_id, day) values (new.user_id, today) on conflict do nothing;
  insert into public.player_stats (user_id, coins, diamonds, xp, tutorial_step, tutorial_done, updated_at)
  values (new.user_id, c, d, public.jnum(pl -> 'xp'),
          public.jnum(new.data #> '{prefs,ui,tutorial_reached,v}')::int,
          case when new.data #>> '{prefs,ui,tutorial_done,v}' = 'true' then true
               when new.data #>> '{prefs,ui,tutorial_done,v}' = 'false' then false end,
          now())
  on conflict (user_id) do update set coins = excluded.coins, diamonds = excluded.diamonds, xp = excluded.xp,
    tutorial_step = coalesce(excluded.tutorial_step, public.player_stats.tutorial_step),
    tutorial_done = coalesce(excluded.tutorial_done, public.player_stats.tutorial_done), updated_at = now();
  insert into public.economy_daily (user_id, day, coins_start, coins_end, diamonds_start, diamonds_end)
  values (new.user_id, today, c0, c, d0, d)
  on conflict (user_id, day) do update set coins_end = excluded.coins_end, diamonds_end = excluded.diamonds_end;
  delete from public.economy_daily e where e.user_id = new.user_id and e.day < today - 60;
  return null;
exception when others then
  return null;  -- never gets in the way of saving
end;
$$;
drop trigger if exists saves_track on public.saves;
create trigger saves_track after insert or update of data on public.saves
  for each row execute function public.saves_track();

-- One-time fill from what's already there (safe to run again).
insert into public.player_stats (user_id, coins, diamonds, xp, tutorial_step, tutorial_done, updated_at)
select s.user_id, public.jnum(s.data #> '{tables,player,0,coins}'), public.jnum(s.data #> '{tables,player,0,diamonds}'),
       public.jnum(s.data #> '{tables,player,0,xp}'), public.jnum(s.data #> '{prefs,ui,tutorial_reached,v}')::int,
       case when s.data #>> '{prefs,ui,tutorial_done,v}' = 'true' then true when s.data #>> '{prefs,ui,tutorial_done,v}' = 'false' then false end,
       s.updated_at
  from public.saves s
 where not public.is_staff(s.user_id)
on conflict (user_id) do nothing;
insert into public.daily_active (user_id, day)
select * from (
  select user_id, (updated_at at time zone 'Asia/Taipei')::date from public.saves
  union select user_id, (created_at at time zone 'Asia/Taipei')::date from public.save_history
  union select id, (created_at at time zone 'Asia/Taipei')::date from public.profiles
) x(user_id, day)
where not public.is_staff(x.user_id)
on conflict do nothing;
do $$ begin
  if to_regclass('public.focus_sessions') is not null then
    insert into public.daily_active (user_id, day)
    select user_id, (started_at at time zone 'Asia/Taipei')::date from public.focus_sessions
     where not public.is_staff(user_id) on conflict do nothing;
  end if;
  if to_regclass('public.daily_wheel_spins') is not null then
    insert into public.daily_active (user_id, day) select user_id, day from public.daily_wheel_spins
     where not public.is_staff(user_id) on conflict do nothing;
  end if;
end $$;

-- ---------------------------------------------------------------------------------------
-- 存檔回復
-- ---------------------------------------------------------------------------------------
-- admin_saves.sql（1.0.0）會換成多回傳 note 的版本：重跑這份之後要再跑一次 admin_saves.sql。
drop function if exists public.admin_save_versions(text);
create function public.admin_save_versions(p_username text)
returns table (source text, id bigint, revision bigint, at timestamptz, app_version text, bytes int,
               xp numeric, coins numeric, diamonds numeric, tiles int, buildings int)
language plpgsql stable security definer set search_path = public as $$
declare
  them uuid;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  them := public.admin_user_ref(p_username);
  if them is null then raise exception 'user_not_found'; end if;
  return query
    select x.source, x.id, x.revision, x.at, x.app_version, octet_length(x.data::text),
           public.jnum(x.data #> '{tables,player,0,xp}'), public.jnum(x.data #> '{tables,player,0,coins}'),
           public.jnum(x.data #> '{tables,player,0,diamonds}'),
           jsonb_array_length(coalesce(x.data #> '{tables,tile}', '[]')), jsonb_array_length(coalesce(x.data #> '{tables,building}', '[]'))
      from (
        select 'current'::text source, 0::bigint id, s.revision, s.updated_at at, s.app_version, s.data from public.saves s where s.user_id = them
        union all
        select 'history', h.id, h.revision, h.created_at, h.app_version, h.data from public.save_history h where h.user_id = them
        union all
        select 'snapshot', n.id, n.revision, n.saved_at, n.app_version, n.data from public.save_snapshots n where n.user_id = them
      ) x
     order by x.at desc nulls last;
end;
$$;

-- Puts an older copy back as the cloud save. The current one goes to the history first, so a
-- restore can itself be undone. The player's phone takes it at its next upload (App 0.85.2+).
create or replace function public.admin_restore_save(p_username text, p_source text, p_id bigint)
returns bigint language plpgsql security definer set search_path = public as $$
declare
  them uuid;
  d jsonb;
  v text;
  new_rev bigint;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  them := public.admin_user_ref(p_username);
  if them is null then raise exception 'user_not_found'; end if;
  if p_source = 'history' then
    select h.data, h.app_version into d, v from public.save_history h where h.id = p_id and h.user_id = them;
  elsif p_source = 'snapshot' then
    select n.data, n.app_version into d, v from public.save_snapshots n where n.id = p_id and n.user_id = them;
  end if;
  if d is null then raise exception 'version_not_found'; end if;
  insert into public.save_history (user_id, revision, data, app_version)
    select s.user_id, s.revision, s.data, s.app_version from public.saves s where s.user_id = them;
  update public.saves s
     set data = d, app_version = coalesce(v, s.app_version), device_id = 'admin-restore',
         db_version = coalesce(public.jnum(d -> 'dbVersion')::int, s.db_version),
         revision = s.revision + 1, updated_at = now()
   where s.user_id = them
  returning s.revision into new_rev;
  if new_rev is null then raise exception 'no_save'; end if;
  return new_rev;
end;
$$;

-- ---------------------------------------------------------------------------------------
-- 存檔健檢：網站讀出玩家現在的雲端存檔，在瀏覽器裡對帳、算出校正後的存檔，確認後再送回來。
-- ---------------------------------------------------------------------------------------
create or replace function public.admin_save_data(p_username text)
returns table (revision bigint, app_version text, updated_at timestamptz, flagged boolean, data jsonb)
language plpgsql stable security definer set search_path = public as $$
declare
  them uuid;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  them := public.admin_user_ref(p_username);
  if them is null then raise exception 'user_not_found'; end if;
  return query select s.revision, s.app_version, s.updated_at, s.flagged, s.data from public.saves s where s.user_id = them;
end;
$$;

-- 禮包碼和系統信件的禮物內容（App 給禮物時帳本只記「領過」，不記金額）：存檔健檢對帳時要扣掉。
-- key 和 App 帳本的一樣：giftcode:<大寫的碼>、adminmail:<信件 id>。刪掉的碼或信查不到。
create or replace function public.admin_reward_lookup(p_codes text[], p_mail_ids bigint[])
returns table (key text, reward jsonb)
language plpgsql stable security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  return query
    select 'giftcode:' || upper(g.code::text), g.reward from public.gift_codes g
     where upper(g.code::text) = any (select upper(c) from unnest(coalesce(p_codes, '{}')) c)
    union all
    select 'adminmail:' || m.id, m.reward from public.admin_mail m
     where m.id = any (coalesce(p_mail_ids, '{}')) and m.reward is not null;
end;
$$;

-- Puts a corrected save in place of the current one, the same way as admin_restore_save: the
-- current one goes to the history first (so it can be undone with 存檔回復), and the phone takes
-- it at its next sync. p_revision must still be the cloud revision the check was made on, so a
-- newer upload from the phone is never overwritten by a correction of an older copy.
create or replace function public.admin_apply_fixed_save(p_username text, p_revision bigint, p_data jsonb, p_level int)
returns bigint language plpgsql security definer set search_path = public as $$
declare
  them uuid;
  new_rev bigint;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  them := public.admin_user_ref(p_username);
  if them is null then raise exception 'user_not_found'; end if;
  if p_data ->> 'app' is distinct from 'islandsurvival' or jsonb_array_length(coalesce(p_data #> '{tables,player}', '[]')) <> 1
     or coalesce(p_data ->> 'packed', '') = '' then
    raise exception 'bad_save';
  end if;
  if not exists (select 1 from public.saves s where s.user_id = them and s.revision = p_revision) then
    raise exception 'save_changed';
  end if;
  insert into public.save_history (user_id, revision, data, app_version)
    select s.user_id, s.revision, s.data, s.app_version from public.saves s where s.user_id = them;
  perform set_config('island.admin_action', '校正存檔', true);
  update public.saves s
     set data = p_data, device_id = 'admin-restore',
         db_version = coalesce(public.jnum(p_data -> 'dbVersion')::int, s.db_version),
         level = greatest(1, least(100, coalesce(p_level, s.level))),
         revision = s.revision + 1, updated_at = now()
   where s.user_id = them
  returning s.revision into new_rev;
  perform set_config('island.admin_action', '', true);
  return new_rev;
end;
$$;

-- ---------------------------------------------------------------------------------------
-- 系統信件
-- ---------------------------------------------------------------------------------------
-- 寄信：p_usernames 空白 = 全部玩家，一位 = 寄給他（target），兩位以上 = 一封信寄給這些人（group_mail）。
-- p_send_at：排程寄出的時間（空白或已經過了 = 馬上寄出）；到時間之前玩家看不到、也領不到。
drop function if exists public.admin_send_mail(text, text, text, jsonb, timestamptz, boolean);
create or replace function public.admin_send_mail(p_usernames text[], p_title text, p_body text, p_reward jsonb,
                                                  p_expire_at timestamptz, p_include_new boolean, p_send_at timestamptz)
returns bigint language plpgsql security definer set search_path = public as $$
declare
  names text[];
  ids uuid[];
  missing text;
  new_id bigint;
  v_send timestamptz := case when p_send_at > now() then p_send_at end;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  select coalesce(array_agg(distinct x), '{}') into names
    from (select lower(trim(trim(u), '@')) x from unnest(coalesce(p_usernames, '{}')) u) t where x <> '';
  if cardinality(names) > 500 then raise exception 'bad_list'; end if;
  select string_agg(n, '、' order by n) into missing
    from unnest(names) n where public.admin_user_ref(n) is null;
  if missing is not null then raise exception 'users_not_found:%', missing; end if;
  select coalesce(array_agg(distinct public.admin_user_ref(n)), '{}') into ids from unnest(names) n;
  if char_length(trim(coalesce(p_title, ''))) not between 1 and 40 then raise exception 'bad_title'; end if;
  if char_length(trim(coalesce(p_body, ''))) not between 1 and 2000 then raise exception 'bad_body'; end if;
  if p_reward is not null and p_reward <> '{}'::jsonb and not public.admin_gift_reward_ok(p_reward) then raise exception 'bad_reward'; end if;
  if v_send > now() + interval '365 days' then raise exception 'bad_send_at'; end if;
  if p_expire_at is not null and p_expire_at <= coalesce(v_send, now()) then raise exception 'bad_dates'; end if;
  insert into public.admin_mail (target, group_mail, title, body, reward, include_new, expire_at, send_at, created_by)
  values (case when cardinality(ids) = 1 then ids[1] end, cardinality(ids) > 1, trim(p_title), trim(p_body),
          nullif(p_reward, '{}'::jsonb), cardinality(ids) = 0 and coalesce(p_include_new, false), p_expire_at, v_send, auth.uid())
  returning id into new_id;
  if cardinality(ids) > 1 then
    insert into public.admin_mail_recipients (mail_id, user_id) select new_id, unnest(ids);
  end if;
  return new_id;
end;
$$;

drop function if exists public.admin_mail_list();
create or replace function public.admin_mail_list()
returns table (id bigint, target_username text, target_name text, title text, body text, reward jsonb, include_new boolean,
               created_at timestamptz, expire_at timestamptz, retracted_at timestamptz, claims bigint, recipients bigint, sender text,
               edited_at timestamptz, send_at timestamptz, group_usernames text[])
language plpgsql stable security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  return query
    select m.id, tp.username::text, case when m.target is null then null else public.player_name(m.target) end,
           m.title, m.body, m.reward, m.include_new, m.created_at, m.expire_at, m.retracted_at,
           (select count(*) from public.admin_mail_claims c where c.mail_id = m.id),
           case when m.target is not null then 1::bigint
                when m.group_mail then (select count(*) from public.admin_mail_recipients r where r.mail_id = m.id)
                when m.include_new then (select count(*) from public.profiles)
                else (select count(*) from public.profiles p where p.created_at <= coalesce(m.send_at, m.created_at)) end,
           sp.username::text, m.edited_at, m.send_at,
           case when m.group_mail then (select array_agg(p.username::text order by p.username)
                                          from public.admin_mail_recipients r join public.profiles p on p.id = r.user_id
                                         where r.mail_id = m.id) end
      from public.admin_mail m
      left join public.profiles tp on tp.id = m.target
      left join public.profiles sp on sp.id = m.created_by
     where m.deleted_at is null
     order by coalesce(m.send_at, m.created_at) desc
     limit 200;
end;
$$;

create or replace function public.admin_retract_mail(p_id bigint, p_retract boolean)
returns void language plpgsql security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  update public.admin_mail set retracted_at = case when p_retract then now() end where id = p_id;
  if not found then raise exception 'mail_not_found'; end if;
end;
$$;

create or replace function public.admin_mail_claims(p_id bigint)
returns table (username text, name text, claimed_at timestamptz)
language plpgsql stable security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  return query
    select p.username::text, public.player_name(c.user_id), c.claimed_at
      from public.admin_mail_claims c left join public.profiles p on p.id = c.user_id
     where c.mail_id = p_id order by c.claimed_at desc limit 1000;
end;
$$;

-- ---------------------------------------------------------------------------------------
-- 停權
-- ---------------------------------------------------------------------------------------
create or replace function public.admin_ban(p_username text, p_kind text, p_reason text, p_until timestamptz)
returns void language plpgsql security definer set search_path = public as $$
declare
  them uuid;
  was boolean;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  if p_kind not in ('social', 'full') then raise exception 'bad_kind'; end if;
  if p_until is not null and p_until <= now() then raise exception 'bad_dates'; end if;
  if char_length(coalesce(p_reason, '')) > 300 then raise exception 'bad_reason'; end if;
  them := public.admin_user_ref(p_username);
  if them is null then raise exception 'user_not_found'; end if;
  if them = auth.uid() or exists (select 1 from public.profiles p where p.id = them and p.role = 'admin') then
    raise exception 'cannot_ban_admin';
  end if;
  select s.flagged into was from public.saves s where s.user_id = them;
  insert into public.bans (user_id, kind, reason, until, flagged_before, created_by)
  values (them, p_kind, trim(coalesce(p_reason, '')), p_until, was, auth.uid())
  on conflict (user_id) do update set kind = excluded.kind, reason = excluded.reason, until = excluded.until,
    created_by = excluded.created_by, created_at = now(),
    -- Re-banning someone still banned keeps the flag they had before the first ban.
    flagged_before = case when public.bans.until is null or public.bans.until > now() then public.bans.flagged_before else excluded.flagged_before end;
  -- Off the leaderboard while banned.
  update public.saves set flagged = true where user_id = them and not flagged;
end;
$$;

create or replace function public.admin_unban(p_username text)
returns void language plpgsql security definer set search_path = public as $$
declare
  them uuid;
  b public.bans;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  them := public.admin_user_ref(p_username);
  if them is null then raise exception 'user_not_found'; end if;
  delete from public.bans where user_id = them returning * into b;
  if b.user_id is null then raise exception 'not_banned'; end if;
  if b.flagged_before is false then update public.saves set flagged = false where user_id = them; end if;
end;
$$;

-- 1.0.0：多回傳 user_id，沒有玩家 ID 的帳號也能從停權頁編輯、解除。
drop function if exists public.admin_bans();
create or replace function public.admin_bans()
returns table (username text, name text, kind text, reason text, until timestamptz, created_at timestamptz, by_username text, active boolean,
               user_id uuid)
language plpgsql stable security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  return query
    select p.username::text, public.player_name(b.user_id), b.kind, b.reason, b.until, b.created_at, bp.username::text,
           b.until is null or b.until > now(), b.user_id
      from public.bans b
      left join public.profiles p on p.id = b.user_id
      left join public.profiles bp on bp.id = b.created_by
     order by (b.until is null or b.until > now()) desc, b.created_at desc
     limit 500;
end;
$$;

-- ---------------------------------------------------------------------------------------
-- 限時活動
-- ---------------------------------------------------------------------------------------
-- live_events.sql（1.0.0）會換成多回傳 reward、note 的版本：重跑這份之後要再跑一次 live_events.sql。
drop function if exists public.admin_live_events();
create function public.admin_live_events()
returns table (id bigint, kind text, percent int, title text, starts_at timestamptz, ends_at timestamptz,
               retracted_at timestamptz, created_at timestamptz, by_username text)
language plpgsql stable security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  return query
    select e.id, e.kind, e.percent, e.title, e.starts_at, e.ends_at, e.retracted_at, e.created_at, p.username::text
      from public.live_events e left join public.profiles p on p.id = e.created_by
     where e.ends_at > now() - interval '60 days'
     order by e.starts_at desc
     limit 200;
end;
$$;

-- New (p_id null) or edited event.
create or replace function public.admin_save_live_event(p_id bigint, p_kind text, p_percent int, p_title text,
                                                        p_starts_at timestamptz, p_ends_at timestamptz)
returns bigint language plpgsql security definer set search_path = public as $$
declare
  out_id bigint;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  if p_kind not in ('coins', 'xp', 'shop_sale') then raise exception 'bad_kind'; end if;
  if p_kind <> 'shop_sale' and (p_percent is null or p_percent not between 10 and 400) then raise exception 'bad_percent'; end if;
  if char_length(trim(coalesce(p_title, ''))) not between 1 and 30 then raise exception 'bad_title'; end if;
  if p_starts_at is null or p_ends_at is null or p_ends_at <= p_starts_at or p_ends_at - p_starts_at > interval '31 days' then
    raise exception 'bad_dates';
  end if;
  if p_id is null then
    insert into public.live_events (kind, percent, title, starts_at, ends_at, created_by)
    values (p_kind, case when p_kind = 'shop_sale' then 100 else p_percent end, trim(p_title), p_starts_at, p_ends_at, auth.uid())
    returning id into out_id;
  else
    update public.live_events
       set kind = p_kind, percent = case when p_kind = 'shop_sale' then 100 else p_percent end, title = trim(p_title),
           starts_at = p_starts_at, ends_at = p_ends_at
     where id = p_id
    returning id into out_id;
    if out_id is null then raise exception 'event_not_found'; end if;
  end if;
  return out_id;
end;
$$;

-- 提早結束（或取消還沒開始的）。商店半價已經開始的話，App 裡已生效的半價會到原本的結束時間。
create or replace function public.admin_end_live_event(p_id bigint)
returns void language plpgsql security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  update public.live_events set retracted_at = now() where id = p_id and retracted_at is null;
  if not found then raise exception 'event_not_found'; end if;
end;
$$;

-- ---------------------------------------------------------------------------------------
-- 留存率、新手教學完成率、經濟監控
-- ---------------------------------------------------------------------------------------
-- 每一天註冊的玩家，第 1、3、7、14、30 天還有上線的人數（還沒到那一天的是 null）。
create or replace function public.admin_retention(p_days int default 45)
returns table (day date, signups bigint, d1 bigint, d3 bigint, d7 bigint, d14 bigint, d30 bigint)
language plpgsql stable security definer set search_path = public as $$
declare
  today date := (now() at time zone 'Asia/Taipei')::date;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  return query
    with c as (
      select p.id, (p.created_at at time zone 'Asia/Taipei')::date d from public.profiles p
       where p.created_at > now() - make_interval(days => least(greatest(coalesce(p_days, 45), 1), 120) + 1)
         and p.role is distinct from 'admin'
    )
    select c.d, count(*),
      case when c.d + 1 < today then count(*) filter (where exists (select 1 from public.daily_active a where a.user_id = c.id and a.day = c.d + 1)) end,
      case when c.d + 3 < today then count(*) filter (where exists (select 1 from public.daily_active a where a.user_id = c.id and a.day = c.d + 3)) end,
      case when c.d + 7 < today then count(*) filter (where exists (select 1 from public.daily_active a where a.user_id = c.id and a.day = c.d + 7)) end,
      case when c.d + 14 < today then count(*) filter (where exists (select 1 from public.daily_active a where a.user_id = c.id and a.day = c.d + 14)) end,
      case when c.d + 30 < today then count(*) filter (where exists (select 1 from public.daily_active a where a.user_id = c.id and a.day = c.d + 30)) end
      from c group by c.d order by c.d desc;
end;
$$;

-- 新手教學每一步走到的人數（近 p_days 天註冊、App 0.85.2 起會回報進度）。step 是 App 裡
-- TutorialStep 的順序：0 歡迎 … 11 完成。
create or replace function public.admin_tutorial_funnel(p_days int default 30)
returns jsonb language plpgsql stable security definer set search_path = public as $$
declare
  out jsonb;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  with c as (
    select p.id, s.tutorial_step, s.tutorial_done
      from public.profiles p left join public.player_stats s on s.user_id = p.id
     where p.created_at > now() - make_interval(days => least(greatest(coalesce(p_days, 30), 1), 365))
       and p.role is distinct from 'admin'
  )
  select jsonb_build_object(
    'players', (select count(*) from c),
    'reported', (select count(*) from c where tutorial_step is not null or tutorial_done is not null),
    'done', (select count(*) from c where tutorial_done or tutorial_step >= 11),
    'steps', (select jsonb_agg(jsonb_build_object('step', g, 'n', (select count(*) from c where coalesce(c.tutorial_step, case when c.tutorial_done then 11 end) >= g)) order by g)
                from generate_series(0, 11) g)
  ) into out;
  return out;
end;
$$;

create or replace function public.admin_economy(p_coin_alert bigint default 50000, p_diamond_alert bigint default 500)
returns jsonb language plpgsql stable security definer set search_path = public as $$
declare
  today date := (now() at time zone 'Asia/Taipei')::date;
  out jsonb;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  select jsonb_build_object(
    'total_coins', (select coalesce(sum(coins), 0) from public.player_stats where not public.is_staff(user_id)),
    'total_diamonds', (select coalesce(sum(diamonds), 0) from public.player_stats where not public.is_staff(user_id)),
    'players', (select count(*) from public.player_stats where not public.is_staff(user_id)),
    'daily', (select coalesce(jsonb_agg(jsonb_build_object('day', x.day, 'coins', x.c, 'diamonds', x.d, 'players', x.n) order by x.day), '[]')
                from (select e.day, sum(coalesce(e.coins_end, 0) - coalesce(e.coins_start, 0)) c,
                             sum(coalesce(e.diamonds_end, 0) - coalesce(e.diamonds_start, 0)) d, count(*) n
                        from public.economy_daily e where e.day > today - 14 and not public.is_staff(e.user_id) group by e.day) x),
    'gainers', (select coalesce(jsonb_agg(row_to_json(g) order by g.coins desc), '[]') from (
                  select p.username::text username, public.player_name(e.user_id) name, ps.coins now_coins, ps.diamonds now_diamonds,
                         sum(coalesce(e.coins_end, 0) - coalesce(e.coins_start, 0)) coins,
                         sum(coalesce(e.diamonds_end, 0) - coalesce(e.diamonds_start, 0)) diamonds,
                         max(coalesce(e.coins_end, 0) - coalesce(e.coins_start, 0)) best_day
                    from public.economy_daily e left join public.profiles p on p.id = e.user_id
                    left join public.player_stats ps on ps.user_id = e.user_id
                   where e.day > today - 7 and not public.is_staff(e.user_id) group by e.user_id, p.username, ps.coins, ps.diamonds
                   order by 5 desc limit 15) g),
    'richest', (select coalesce(jsonb_agg(row_to_json(r) order by r.coins desc nulls last), '[]') from (
                  select p.username::text username, public.player_name(s.user_id) name, s.coins, s.diamonds, sv.level, sv.flagged
                    from public.player_stats s left join public.profiles p on p.id = s.user_id
                    left join public.saves sv on sv.user_id = s.user_id
                   where not public.is_staff(s.user_id)
                   order by s.coins desc nulls last limit 10) r),
    'alerts', (select coalesce(jsonb_agg(row_to_json(a) order by a.day desc), '[]') from (
                  select p.username::text username, public.player_name(e.user_id) name, e.day,
                         coalesce(e.coins_end, 0) - coalesce(e.coins_start, 0) coins,
                         coalesce(e.diamonds_end, 0) - coalesce(e.diamonds_start, 0) diamonds,
                         sv.flagged, (select b.kind from public.bans b where b.user_id = e.user_id and (b.until is null or b.until > now())) banned
                    from public.economy_daily e left join public.profiles p on p.id = e.user_id
                    left join public.saves sv on sv.user_id = e.user_id
                   where e.day > today - 7 and not public.is_staff(e.user_id)
                     and (coalesce(e.coins_end, 0) - coalesce(e.coins_start, 0) >= p_coin_alert
                          or coalesce(e.diamonds_end, 0) - coalesce(e.diamonds_start, 0) >= p_diamond_alert)
                   limit 100) a)
  ) into out;
  return out;
end;
$$;

-- 玩家詳細資料再加上：停權、教學進度、可以回復的存檔數量。
create or replace function public.admin_player_extra(p_username text)
returns jsonb language plpgsql stable security definer set search_path = public as $$
declare
  them uuid;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  them := public.admin_user_ref(p_username);
  if them is null then raise exception 'user_not_found'; end if;
  return jsonb_build_object(
    'ban', (select jsonb_build_object('kind', b.kind, 'reason', b.reason, 'until', b.until, 'at', b.created_at)
              from public.bans b where b.user_id = them and (b.until is null or b.until > now())),
    'tutorial_step', (select s.tutorial_step from public.player_stats s where s.user_id = them),
    'tutorial_done', (select s.tutorial_done from public.player_stats s where s.user_id = them),
    'active_days_30', (select count(*) from public.daily_active a where a.user_id = them and a.day > (now() at time zone 'Asia/Taipei')::date - 30),
    'mail', (select count(*) from public.admin_mail m where m.target = them
               or (m.group_mail and exists (select 1 from public.admin_mail_recipients r where r.mail_id = m.id and r.user_id = them)))
  );
end;
$$;

do $$
declare
  f text;
begin
  foreach f in array array[
    'admin_audit_log(text, int)', 'admin_save_versions(text)', 'admin_restore_save(text, text, bigint)',
    'admin_save_data(text)', 'admin_apply_fixed_save(text, bigint, jsonb, int)', 'admin_reward_lookup(text[], bigint[])',
    'admin_send_mail(text[], text, text, jsonb, timestamptz, boolean, timestamptz)', 'admin_mail_list()', 'admin_retract_mail(bigint, boolean)',
    'admin_mail_claims(bigint)', 'admin_ban(text, text, text, timestamptz)', 'admin_unban(text)', 'admin_bans()',
    'admin_live_events()', 'admin_save_live_event(bigint, text, int, text, timestamptz, timestamptz)', 'admin_end_live_event(bigint)',
    'admin_retention(int)', 'admin_tutorial_funnel(int)', 'admin_economy(bigint, bigint)', 'admin_player_extra(text)'
  ] loop
    execute format('revoke all on function public.%s from public, anon', f);
    execute format('grant execute on function public.%s to authenticated', f);
  end loop;
end $$;
revoke all on function public.admin_log_write() from public, anon, authenticated;
revoke all on function public.saves_track() from public, anon, authenticated;

-- ---------------------------------------------------------------------------------------
-- 無限資源（管理員帳號試玩用）：App 0.85.2 起讀 my_status。
-- ---------------------------------------------------------------------------------------
create or replace function public.admin_accounts()
returns table (username text, name text, unlimited boolean, level int, last_save_at timestamptz)
language plpgsql stable security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  return query
    select p.username::text, public.player_name(p.id), coalesce(a.unlimited, false), s.level, s.updated_at
      from public.profiles p
      left join public.admin_prefs a on a.user_id = p.id
      left join public.saves s on s.user_id = p.id
     where p.role = 'admin'
     order by p.username;
end;
$$;

create or replace function public.admin_set_unlimited(p_username text, p_on boolean)
returns void language plpgsql security definer set search_path = public as $$
declare
  them uuid;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  select p.id into them from public.profiles p where p.id = public.admin_user_ref(p_username) and p.role = 'admin';
  if them is null then raise exception 'not_an_admin_account'; end if;
  insert into public.admin_prefs (user_id, unlimited) values (them, coalesce(p_on, false))
  on conflict (user_id) do update set unlimited = excluded.unlimited;
end;
$$;

-- 操作紀錄也記下開關無限資源。
create or replace function public.admin_prefs_log()
returns trigger language plpgsql security definer set search_path = public as $$
begin
  if tg_op = 'UPDATE' and old.unlimited = new.unlimited then return null; end if;
  insert into public.admin_log (admin, action, target)
  values (auth.uid(), case when new.unlimited then '開啟無限資源' else '關閉無限資源' end,
          (select username::text from public.profiles where id = new.user_id));
  return null;
exception when others then
  return null;
end;
$$;
drop trigger if exists admin_prefs_admin_log on public.admin_prefs;
create trigger admin_prefs_admin_log after insert or update on public.admin_prefs
  for each row execute function public.admin_prefs_log();

revoke all on function public.admin_accounts() from public, anon;
revoke all on function public.admin_set_unlimited(text, boolean) from public, anon;
revoke all on function public.admin_prefs_log() from public, anon, authenticated;
grant execute on function public.admin_accounts() to authenticated;
grant execute on function public.admin_set_unlimited(text, boolean) to authenticated;

-- ---------------------------------------------------------------------------------------
-- 清掉管理員帳號在統計裡的紀錄（每次執行都會清一次；帳號、島嶼、存檔都不會動）
-- ---------------------------------------------------------------------------------------
delete from public.daily_active  where public.is_staff(user_id);
delete from public.player_stats  where public.is_staff(user_id);
delete from public.economy_daily where public.is_staff(user_id);

-- ---------------------------------------------------------------------------------------
-- 編輯、刪除（App 0.85.5 起，已經收到的玩家也會看到修改後的信和回覆）
-- ---------------------------------------------------------------------------------------
-- 改信件：標題、內容、期限都可以改；禮物只能在還沒有人領過時改。
-- 還沒到寄出時間的信，寄出時間也可以改（p_send_at 空白或已經過了 = 馬上寄出）；已經寄出的不能改。
drop function if exists public.admin_edit_mail(bigint, text, text, jsonb, timestamptz);
create or replace function public.admin_edit_mail(p_id bigint, p_title text, p_body text, p_reward jsonb, p_expire_at timestamptz,
                                                  p_send_at timestamptz)
returns void language plpgsql security definer set search_path = public as $$
declare
  m public.admin_mail;
  v_send timestamptz;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  select * into m from public.admin_mail a where a.id = p_id and a.deleted_at is null for update;
  if m.id is null then raise exception 'mail_not_found'; end if;
  if char_length(trim(coalesce(p_title, ''))) not between 1 and 40 then raise exception 'bad_title'; end if;
  if char_length(trim(coalesce(p_body, ''))) not between 1 and 2000 then raise exception 'bad_body'; end if;
  if p_reward is not null and p_reward <> '{}'::jsonb and not public.admin_gift_reward_ok(p_reward) then raise exception 'bad_reward'; end if;
  if nullif(p_reward, '{}'::jsonb) is distinct from m.reward
     and exists (select 1 from public.admin_mail_claims c where c.mail_id = m.id) then
    raise exception 'reward_claimed';
  end if;
  -- 已經寄出（沒有排程，或時間已到）就維持原本的時間。
  v_send := case when m.send_at is null or m.send_at <= now() then m.send_at
                  when p_send_at > now() then p_send_at end;
  if v_send > now() + interval '365 days' then raise exception 'bad_send_at'; end if;
  if p_expire_at is distinct from m.expire_at and p_expire_at is not null and p_expire_at <= coalesce(v_send, now()) then
    raise exception 'bad_dates';
  end if;
  update public.admin_mail
     set title = trim(p_title), body = trim(p_body), reward = nullif(p_reward, '{}'::jsonb), expire_at = p_expire_at,
         send_at = v_send, edited_at = now()
   where id = m.id;
end;
$$;

-- 刪信件：從網站的清單和每個人的信箱拿掉（已經領走的禮物不會收回）。
create or replace function public.admin_delete_mail(p_id bigint)
returns void language plpgsql security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  update public.admin_mail set deleted_at = now() where id = p_id and deleted_at is null;
  if not found then raise exception 'mail_not_found'; end if;
end;
$$;

-- 改回覆（回報／建議下面的管理員回覆）。
create or replace function public.admin_edit_feedback_reply(p_message_id bigint, p_body text)
returns void language plpgsql security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  if char_length(trim(coalesce(p_body, ''))) not between 1 and 2000 then raise exception 'empty_reply'; end if;
  update public.feedback_messages set body = trim(p_body)
   where id = p_message_id and kind = 'reply' and retracted_at is null;
  if not found then raise exception 'reply_not_found'; end if;
end;
$$;

-- 刪活動（已經結束、取消，或還沒開始的；進行中的會立刻停止）。
create or replace function public.admin_delete_live_event(p_id bigint)
returns void language plpgsql security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  delete from public.live_events where id = p_id;
  if not found then raise exception 'event_not_found'; end if;
end;
$$;

do $$
declare
  f text;
begin
  foreach f in array array[
    'admin_edit_mail(bigint, text, text, jsonb, timestamptz, timestamptz)', 'admin_delete_mail(bigint)',
    'admin_edit_feedback_reply(bigint, text)', 'admin_delete_live_event(bigint)'
  ] loop
    execute format('revoke all on function public.%s from public, anon', f);
    execute format('grant execute on function public.%s to authenticated', f);
  end loop;
end $$;

-- ---------------------------------------------------------------------------------------
-- 回報／建議的寄件人統計（0.85.9）：看出同一個帳號（或沒登入時同一支手機）一直送、一直收謝禮
-- ---------------------------------------------------------------------------------------
-- 和 admin_feedback 同一批（同樣的篩選、同樣最多 200 則），每則附上：
--   sender     沒登入時是那支手機的代號（安裝識別碼的雜湊前 6 碼）；有登入是 null（網站顯示玩家 ID）
--   sent_30d   這個帳號（或這支手機）近 30 天送了幾則回報和建議（兩種加起來）
--   thanks_30d 近 30 天收過幾次回饋謝禮
create or replace function public.admin_feedback_meta(p_kind text, p_with_done boolean default false)
returns table (id bigint, sender text, sent_30d int, thanks_30d int)
language plpgsql stable security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  return query
    with f as (
      select x.id, x.user_id, x.install_id
        from public.feedback x
       where x.kind = p_kind and (p_with_done or not x.done)
       order by x.created_at desc
       limit 200
    )
    select f.id,
           case when f.user_id is null then left(md5(f.install_id), 6) end,
           (select count(*)::int from public.feedback y
             where y.created_at > now() - interval '30 days'
               and (case when f.user_id is not null then y.user_id = f.user_id else y.user_id is null and y.install_id = f.install_id end)),
           (select count(*)::int from public.feedback_messages m
             where m.kind = 'thanks' and m.created_at > now() - interval '30 days'
               and (case when f.user_id is not null then m.user_id = f.user_id else m.user_id is null and m.install_id = f.install_id end))
      from f;
end;
$$;
revoke all on function public.admin_feedback_meta(text, boolean) from public, anon;
grant execute on function public.admin_feedback_meta(text, boolean) to authenticated;


-- #####################################################################################
-- ##### sql/admin_saves.sql
-- #####################################################################################

-- =====================================================================================
-- 孤島求生 管理後台：存檔校正與手動調整（1.0.0）
-- 在 admin_web.sql 之後執行（Supabase → SQL Editor）；可以重複執行。
-- =====================================================================================
-- 1. 管理員備份（admin_save_backups）：每次「套用校正」「手動調整」「存檔回復」之前，玩家原本的
--    雲端存檔永久存一份。save_history 只留最近 3 份，玩家多玩一陣子校正前的版本就被擠掉了；
--    這張表不會自動刪除。
-- 2. admin_write_save：校正和手動調整共用的寫入。手動調整一定要填原因；原因寫進操作紀錄。
-- 3. admin_save_versions／admin_restore_save：多了「管理員備份」這個來源。
-- 4. admin_purchases：玩家在 Google Play 的購買紀錄（伺服器驗證過的），健檢用來分辨付費取得的
--    東西，那些一律不校正。
-- =====================================================================================

do $$ begin
  if to_regclass('public.admin_log') is null then
    raise exception '請先執行 admin_web.sql';
  end if;
end $$;

-- ---- 1. 管理員備份 --------------------------------------------------------------------------
create table if not exists public.admin_save_backups (
  id          bigint generated always as identity primary key,
  user_id     uuid not null references auth.users (id) on delete cascade,
  revision    bigint not null,
  data        jsonb not null,
  app_version text,
  kind        text not null check (kind in ('fix', 'adjust', 'restore')),
  reason      text,
  admin_id    uuid,
  created_at  timestamptz not null default now()
);
create index if not exists admin_save_backups_user on public.admin_save_backups (user_id, created_at desc);
alter table public.admin_save_backups enable row level security;
revoke all on public.admin_save_backups from anon, authenticated;
-- 沒有 policy：只有下面的函式讀寫。

-- 玩家現在的雲端存檔存進管理員備份（內部用，不開放直接呼叫）。
create or replace function public.admin_backup_current(p_user uuid, p_kind text, p_reason text)
returns void language sql security definer set search_path = public as $$
  insert into public.admin_save_backups (user_id, revision, data, app_version, kind, reason, admin_id)
  select s.user_id, s.revision, s.data, s.app_version, p_kind, p_reason, auth.uid()
    from public.saves s where s.user_id = p_user;
$$;
revoke all on function public.admin_backup_current(uuid, text, text) from public, anon, authenticated;

-- ---- 2. 寫入校正或手動調整後的存檔 ---------------------------------------------------------
-- p_kind：'fix'（存檔健檢的校正）或 'adjust'（手動調整，一定要有原因）。
-- p_revision：網站讀出存檔時的版本；玩家在這之間又同步過就拒絕（save_changed），要重新讀。
create or replace function public.admin_write_save(p_username text, p_revision bigint, p_data jsonb, p_level int,
                                                   p_kind text, p_reason text)
returns bigint language plpgsql security definer set search_path = public as $$
declare
  them uuid;
  new_rev bigint;
  why text := nullif(left(trim(coalesce(p_reason, '')), 200), '');
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  if p_kind not in ('fix', 'adjust') then raise exception 'bad_kind'; end if;
  if p_kind = 'adjust' and why is null then raise exception 'reason_required'; end if;
  them := public.admin_user_ref(p_username);
  if them is null then raise exception 'user_not_found'; end if;
  if p_data ->> 'app' is distinct from 'islandsurvival' or jsonb_array_length(coalesce(p_data #> '{tables,player}', '[]')) <> 1
     or coalesce(p_data ->> 'packed', '') = '' then
    raise exception 'bad_save';
  end if;
  if not exists (select 1 from public.saves s where s.user_id = them and s.revision = p_revision) then
    raise exception 'save_changed';
  end if;
  perform public.admin_backup_current(them, p_kind, why);
  insert into public.save_history (user_id, revision, data, app_version)
    select s.user_id, s.revision, s.data, s.app_version from public.saves s where s.user_id = them;
  perform set_config('island.admin_action',
    case p_kind when 'fix' then '校正存檔' else '手動調整存檔' end || coalesce('：' || why, ''), true);
  update public.saves s
     set data = p_data, device_id = 'admin-restore',
         db_version = coalesce(public.jnum(p_data -> 'dbVersion')::int, s.db_version),
         level = greatest(1, least(100, coalesce(p_level, s.level))),
         revision = s.revision + 1, updated_at = now()
   where s.user_id = them
  returning s.revision into new_rev;
  perform set_config('island.admin_action', '', true);
  return new_rev;
end;
$$;

-- 舊網站呼叫的名稱：等於 admin_write_save(…, 'fix', null)。
create or replace function public.admin_apply_fixed_save(p_username text, p_revision bigint, p_data jsonb, p_level int)
returns bigint language sql security definer set search_path = public as $$
  select public.admin_write_save(p_username, p_revision, p_data, p_level, 'fix', null);
$$;

-- ---- 3. 存檔回復：多了管理員備份 ------------------------------------------------------------
drop function if exists public.admin_save_versions(text);
create or replace function public.admin_save_versions(p_username text)
returns table (source text, id bigint, revision bigint, at timestamptz, app_version text, bytes int,
               xp numeric, coins numeric, diamonds numeric, tiles int, buildings int, note text)
language plpgsql stable security definer set search_path = public as $$
declare
  them uuid;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  them := public.admin_user_ref(p_username);
  if them is null then raise exception 'user_not_found'; end if;
  return query
    select x.source, x.id, x.revision, x.at, x.app_version, octet_length(x.data::text),
           public.jnum(x.data #> '{tables,player,0,xp}'), public.jnum(x.data #> '{tables,player,0,coins}'),
           public.jnum(x.data #> '{tables,player,0,diamonds}'),
           jsonb_array_length(coalesce(x.data #> '{tables,tile}', '[]')), jsonb_array_length(coalesce(x.data #> '{tables,building}', '[]')),
           x.note
      from (
        select 'current'::text source, 0::bigint id, s.revision, s.updated_at at, s.app_version, s.data, null::text note
          from public.saves s where s.user_id = them
        union all
        select 'history', h.id, h.revision, h.created_at, h.app_version, h.data, null from public.save_history h where h.user_id = them
        union all
        select 'snapshot', n.id, n.revision, n.saved_at, n.app_version, n.data, null from public.save_snapshots n where n.user_id = them
        union all
        select 'backup', b.id, b.revision, b.created_at, b.app_version, b.data,
               (case b.kind when 'fix' then '校正前' when 'adjust' then '手動調整前' else '回復前' end)
                 || coalesce('：' || b.reason, '')
          from public.admin_save_backups b where b.user_id = them
      ) x
     order by x.at desc nulls last;
end;
$$;

create or replace function public.admin_restore_save(p_username text, p_source text, p_id bigint)
returns bigint language plpgsql security definer set search_path = public as $$
declare
  them uuid;
  d jsonb;
  v text;
  new_rev bigint;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  them := public.admin_user_ref(p_username);
  if them is null then raise exception 'user_not_found'; end if;
  if p_source = 'history' then
    select h.data, h.app_version into d, v from public.save_history h where h.id = p_id and h.user_id = them;
  elsif p_source = 'snapshot' then
    select n.data, n.app_version into d, v from public.save_snapshots n where n.id = p_id and n.user_id = them;
  elsif p_source = 'backup' then
    select b.data, b.app_version into d, v from public.admin_save_backups b where b.id = p_id and b.user_id = them;
  end if;
  if d is null then raise exception 'version_not_found'; end if;
  perform public.admin_backup_current(them, 'restore', null);
  insert into public.save_history (user_id, revision, data, app_version)
    select s.user_id, s.revision, s.data, s.app_version from public.saves s where s.user_id = them;
  update public.saves s
     set data = d, app_version = coalesce(v, s.app_version), device_id = 'admin-restore',
         db_version = coalesce(public.jnum(d -> 'dbVersion')::int, s.db_version),
         revision = s.revision + 1, updated_at = now()
   where s.user_id = them
  returning s.revision into new_rev;
  if new_rev is null then raise exception 'no_save'; end if;
  return new_rev;
end;
$$;

-- ---- 4. 購買紀錄 ---------------------------------------------------------------------------
-- purchases（schema.sql）只由伺服器在 Google 確認付款後寫入。退款由 play-refunds 排程標記。
do $$ begin
  if to_regclass('public.purchases') is not null then
    alter table public.purchases add column if not exists refunded_at timestamptz;
  end if;
end $$;

create or replace function public.admin_purchases(p_username text)
returns table (product_id text, price_twd int, purchase_token text, status text, created_at timestamptz, refunded_at timestamptz)
language plpgsql stable security definer set search_path = public as $$
declare
  them uuid;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  them := public.admin_user_ref(p_username);
  if them is null then raise exception 'user_not_found'; end if;
  if to_regclass('public.purchases') is null then return; end if;
  return query execute
    'select product_id, price_twd, purchase_token, status, created_at, refunded_at
       from public.purchases where user_id = $1 order by created_at'
    using them;
end;
$$;

do $$
declare
  f text;
begin
  foreach f in array array[
    'admin_write_save(text, bigint, jsonb, int, text, text)', 'admin_apply_fixed_save(text, bigint, jsonb, int)',
    'admin_save_versions(text)', 'admin_restore_save(text, text, bigint)', 'admin_purchases(text)'
  ] loop
    execute format('revoke all on function public.%s from public, anon', f);
    execute format('grant execute on function public.%s to authenticated', f);
  end loop;
end $$;


-- #####################################################################################
-- ##### sql/live_events.sql
-- #####################################################################################

-- =====================================================================================
-- 孤島求生 限時活動（1.0.0）：更多種類、給玩家看的說明、每日登入禮
-- 在 ops.sql、admin_web.sql 之後執行（Supabase → SQL Editor）；可以重複執行。
-- 之後重跑 ops.sql 或 admin_web.sql 的話，這份也要再跑一次。
-- =====================================================================================
-- 種類（kind）和 percent 的意思：
--   coins          專注金幣 +percent%（10～400）
--   xp             專注經驗 +percent%（10～400）
--   shop_sale      商店半價（percent 不用）
--   pass_points    專注拿到的通行證點數 +percent%（10～400）           1.0.0 起
--   ad_chest       廣告寶箱每天多 percent 次（1～5）                    1.0.0 起
--   diamond_bonus  儲值鑽石加贈 percent%（10～100）                     1.0.0 起
--   login_gift     活動期間每天打開 App 領一次 reward（和系統信件的禮物同格式） 1.0.0 起
-- 1.0.0 以前的 App 不認得新的種類，會直接略過，不會壞掉。
-- note：給玩家看的一句說明（可以不填，最多 100 字）。
-- =====================================================================================

do $$ begin
  if to_regclass('public.live_events') is null then raise exception '請先執行 ops.sql'; end if;
  if to_regprocedure('public.admin_gift_reward_ok(jsonb)') is null then raise exception '請先執行 admin_web.sql'; end if;
end $$;

alter table public.live_events add column if not exists reward jsonb;
alter table public.live_events add column if not exists note text;
alter table public.live_events drop constraint if exists live_events_kind_check;
alter table public.live_events drop constraint if exists live_events_percent_check;
alter table public.live_events drop constraint if exists live_events_note_check;
alter table public.live_events add constraint live_events_kind_check
  check (kind in ('coins', 'xp', 'shop_sale', 'pass_points', 'ad_chest', 'diamond_bonus', 'login_gift'));
alter table public.live_events add constraint live_events_percent_check check (percent between 0 and 400);
alter table public.live_events add constraint live_events_note_check check (note is null or char_length(note) <= 100);

-- App 讀的：現在進行中或一週內開始的活動。多了 reward、note（舊 App 不看這兩欄）。
drop function if exists public.live_events_now();
create function public.live_events_now()
returns table (id bigint, kind text, percent int, title text, starts_at timestamptz, ends_at timestamptz, reward jsonb, note text)
language sql stable security definer set search_path = public as $$
  select e.id, e.kind, e.percent, e.title, e.starts_at, e.ends_at, e.reward, e.note
    from public.live_events e
   where e.retracted_at is null and e.ends_at > now() and e.starts_at < now() + interval '7 days'
   order by e.starts_at
   limit 20;
$$;
revoke all on function public.live_events_now() from public;
grant execute on function public.live_events_now() to anon, authenticated;

drop function if exists public.admin_live_events();
create function public.admin_live_events()
returns table (id bigint, kind text, percent int, title text, starts_at timestamptz, ends_at timestamptz,
               retracted_at timestamptz, created_at timestamptz, by_username text, reward jsonb, note text)
language plpgsql stable security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  return query
    select e.id, e.kind, e.percent, e.title, e.starts_at, e.ends_at, e.retracted_at, e.created_at, p.username::text, e.reward, e.note
      from public.live_events e left join public.profiles p on p.id = e.created_by
     where e.ends_at > now() - interval '120 days'
     order by e.starts_at desc
     limit 300;
end;
$$;
revoke all on function public.admin_live_events() from public, anon;
grant execute on function public.admin_live_events() to authenticated;

-- 新增（p_id null）或編輯。
create or replace function public.admin_save_live_event(p_id bigint, p_kind text, p_percent int, p_title text,
                                                        p_starts_at timestamptz, p_ends_at timestamptz,
                                                        p_reward jsonb, p_note text)
returns bigint language plpgsql security definer set search_path = public as $$
declare
  out_id bigint;
  pct int := coalesce(p_percent, 0);
  gift jsonb := case when p_kind = 'login_gift' then p_reward end;
  why text := nullif(trim(coalesce(p_note, '')), '');
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  if p_kind not in ('coins', 'xp', 'shop_sale', 'pass_points', 'ad_chest', 'diamond_bonus', 'login_gift') then raise exception 'bad_kind'; end if;
  if (p_kind in ('coins', 'xp', 'pass_points') and pct not between 10 and 400)
     or (p_kind = 'ad_chest' and pct not between 1 and 5)
     or (p_kind = 'diamond_bonus' and pct not between 10 and 100) then
    raise exception 'bad_percent';
  end if;
  if p_kind in ('shop_sale', 'login_gift') then pct := 100; end if;
  if p_kind = 'login_gift' and (not public.admin_gift_reward_ok(gift) or gift ? 'coinMultiplier' or gift ? 'shopSaleHours') then
    raise exception 'bad_reward';
  end if;
  if char_length(trim(coalesce(p_title, ''))) not between 1 and 30 then raise exception 'bad_title'; end if;
  if why is not null and char_length(why) > 100 then raise exception 'bad_note'; end if;
  if p_starts_at is null or p_ends_at is null or p_ends_at <= p_starts_at or p_ends_at - p_starts_at > interval '31 days' then
    raise exception 'bad_dates';
  end if;
  if p_id is null then
    insert into public.live_events (kind, percent, title, starts_at, ends_at, created_by, reward, note)
    values (p_kind, pct, trim(p_title), p_starts_at, p_ends_at, auth.uid(), gift, why)
    returning id into out_id;
  else
    update public.live_events
       set kind = p_kind, percent = pct, title = trim(p_title), starts_at = p_starts_at, ends_at = p_ends_at,
           reward = gift, note = why
     where id = p_id
    returning id into out_id;
    if out_id is null then raise exception 'event_not_found'; end if;
  end if;
  return out_id;
end;
$$;
revoke all on function public.admin_save_live_event(bigint, text, int, text, timestamptz, timestamptz, jsonb, text) from public, anon;
grant execute on function public.admin_save_live_event(bigint, text, int, text, timestamptz, timestamptz, jsonb, text) to authenticated;


-- #####################################################################################
-- ##### sql/pass_themes.sql
-- #####################################################################################

-- =====================================================================================
-- 孤島求生 主題通行證（1.0.0）：每個月的主題和豪華版第 15、30、50 階的限定建築
-- 在 admin_web.sql 之後執行（Supabase → SQL Editor）；可以重複執行。
-- =====================================================================================
-- 規則：
--   * 免費線不變；豪華版的金幣、鑽石、經驗、旗子照公式（存檔健檢才算得對），只多三棟限定建築。
--   * 主題可以先存草稿，「發布」後 App 才看得到。
--   * 該月開始（台灣時間）後就鎖住，不能改也不能刪；過去的月份不能新增。
--   * 沒有發布主題的月份，App 用內建的：1 月新春、2 月情人節、3 月春日花園、4 月童趣樂園、5 月母親節、6 月畢業季、
--     7 月夏日海灘、8 月七夕、9 月中秋、10 月萬聖節、11 月秋日豐收、12 月冬日慶典。
--   * 過季後島主月卡會員可以在 App 商店用鑽石買（BUY_<建築> 帳本，100／160／240 鑽石），不用改資料庫。
--   * buildings 寫 App 裡的建築代號（PASS_ 開頭）；舊版 App 不認得的建築，那一階就不給。
--   * raid：豪華版第 40 階送的通行證副本（12 個通行證副本的代號，例如 nian）；空白就用該月內建的
--     （1 月年獸、2 月愛心怪盜 … 12 月暴風雪精靈）。過季後會員可以在會員專區用 120 鑽石買內建月份的副本。
-- =====================================================================================

do $$ begin
  if to_regprocedure('public.is_admin()') is null then raise exception '請先執行 admin_web.sql'; end if;
end $$;

create table if not exists public.pass_themes (
  month        text primary key check (month ~ '^\d{4}-(0[1-9]|1[0-2])$'),
  title_zh     text not null check (char_length(title_zh) between 1 and 20),
  title_en     text not null check (char_length(title_en) between 1 and 40),
  buildings    text[] not null check (array_length(buildings, 1) = 3),
  note         text check (note is null or char_length(note) <= 200),
  published_at timestamptz,
  updated_at   timestamptz not null default now(),
  updated_by   uuid references auth.users (id) on delete set null
);
alter table public.pass_themes add column if not exists raid text;
alter table public.pass_themes drop constraint if exists pass_themes_raid_check;
alter table public.pass_themes add constraint pass_themes_raid_check check (raid is null or raid ~ '^[a-z_]{1,40}$');
alter table public.pass_themes enable row level security;
revoke all on public.pass_themes from anon, authenticated;

create or replace function public.pass_month_now() returns text
language sql stable set search_path = public as $$
  select to_char(now() at time zone 'Asia/Taipei', 'YYYY-MM');
$$;

-- App 讀的：這個月和下個月已發布的主題。
-- 1.0.0 多回傳 raid：回傳的欄位變了要先刪掉舊的。
drop function if exists public.pass_themes_now();
create or replace function public.pass_themes_now()
returns table (month text, title_zh text, title_en text, buildings text[], raid text)
language sql stable security definer set search_path = public as $$
  select t.month, t.title_zh, t.title_en, t.buildings, t.raid
    from public.pass_themes t
   where t.published_at is not null
     and t.month in (public.pass_month_now(), to_char((now() at time zone 'Asia/Taipei') + interval '1 month', 'YYYY-MM'))
   order by t.month;
$$;
revoke all on function public.pass_themes_now() from public;
grant execute on function public.pass_themes_now() to anon, authenticated;

drop function if exists public.admin_pass_themes();
create or replace function public.admin_pass_themes()
returns table (month text, title_zh text, title_en text, buildings text[], raid text, note text,
               published_at timestamptz, updated_at timestamptz, by_username text, locked boolean)
language plpgsql stable security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  return query
    select t.month, t.title_zh, t.title_en, t.buildings, t.raid, t.note, t.published_at, t.updated_at, p.username::text,
           t.month <= public.pass_month_now()
      from public.pass_themes t left join public.profiles p on p.id = t.updated_by
     order by t.month desc
     limit 120;
end;
$$;
revoke all on function public.admin_pass_themes() from public, anon;
grant execute on function public.admin_pass_themes() to authenticated;

-- 新增或修改（同一個月份覆蓋）。p_publish：true 發布、false 存成草稿（已發布的會收回成草稿）。
drop function if exists public.admin_save_pass_theme(text, text, text, text[], text, boolean);
create or replace function public.admin_save_pass_theme(p_month text, p_title_zh text, p_title_en text,
                                                        p_buildings text[], p_note text, p_publish boolean,
                                                        p_raid text default null)
returns void language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  zh text := trim(coalesce(p_title_zh, ''));
  en text := trim(coalesce(p_title_en, ''));
  why text := nullif(trim(coalesce(p_note, '')), '');
  was public.pass_themes;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  if p_month is null or p_month !~ '^\d{4}-(0[1-9]|1[0-2])$' then raise exception 'bad_month'; end if;
  if p_month <= public.pass_month_now() then raise exception 'theme_locked'; end if;
  if char_length(zh) not between 1 and 20 or char_length(en) not between 1 and 40 then raise exception 'bad_title'; end if;
  if coalesce(array_length(p_buildings, 1), 0) <> 3
     or exists (select 1 from unnest(p_buildings) b where b is null or b !~ '^PASS_[A-Z0-9_]{1,40}$') then
    raise exception 'bad_buildings';
  end if;
  if why is not null and char_length(why) > 200 then raise exception 'bad_note'; end if;
  if nullif(trim(coalesce(p_raid, '')), '') !~ '^[a-z_]{1,40}$' then raise exception 'bad_raid'; end if;
  select * into was from public.pass_themes where month = p_month;
  insert into public.pass_themes as t (month, title_zh, title_en, buildings, raid, note, published_at, updated_at, updated_by)
  values (p_month, zh, en, p_buildings, nullif(trim(coalesce(p_raid, '')), ''), why, case when p_publish then now() end, now(), me)
  on conflict (month) do update
     set title_zh = excluded.title_zh, title_en = excluded.title_en, buildings = excluded.buildings, raid = excluded.raid, note = excluded.note,
         published_at = case when p_publish then coalesce(t.published_at, now()) end,
         updated_at = now(), updated_by = me;
  insert into public.admin_log (admin, action, target, detail)
  values (me,
          case when p_publish and was.published_at is null then '發布主題通行證'
               when not p_publish and was.published_at is not null then '收回主題通行證'
               when was.month is null then '新增主題通行證' else '編輯主題通行證' end,
          p_month || ' ' || zh,
          jsonb_build_object('buildings', to_jsonb(p_buildings), 'raid', nullif(trim(coalesce(p_raid, '')), ''), 'published', p_publish));
end;
$$;
revoke all on function public.admin_save_pass_theme(text, text, text, text[], text, boolean, text) from public, anon;
grant execute on function public.admin_save_pass_theme(text, text, text, text[], text, boolean, text) to authenticated;

create or replace function public.admin_delete_pass_theme(p_month text)
returns void language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  gone public.pass_themes;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  if p_month <= public.pass_month_now() then raise exception 'theme_locked'; end if;
  delete from public.pass_themes where month = p_month returning * into gone;
  if gone.month is null then raise exception 'not_found'; end if;
  insert into public.admin_log (admin, action, target, detail)
  values (me, '刪除主題通行證', p_month || ' ' || gone.title_zh, jsonb_build_object('buildings', to_jsonb(gone.buildings)));
end;
$$;
revoke all on function public.admin_delete_pass_theme(text) from public, anon;
grant execute on function public.admin_delete_pass_theme(text) to authenticated;


-- #####################################################################################
-- ##### sql/pass_seasons.sql
-- #####################################################################################

-- =====================================================================================
-- 孤島求生 通行證設定（1.0.0）：每個月的通行證內容、特殊通行證、點數規則
-- 在 admin_web.sql 之後執行（Supabase → SQL Editor）；可以重複執行。
-- =====================================================================================
-- 兩種通行證：
--   * 月通行證（kind = monthly，key = 'YYYY-MM'）：每月 1 號開始。沒設定的月份 App 用內建的
--     （50 階、每階 100 點、內建獎勵公式和 pass_themes 的主題、內建點數規則）。
--     可以改階數（1–200）、每階點數、每一階的獎勵、點數規則。階數不是 50 時，免費和豪華兩條線的獎勵都要填。
--   * 特殊通行證（kind = special，key = 'sp-…'）：自己訂開始和結束時間（例如一週年慶），和月通行證同時進行、
--     點數分開算。獎勵一定要填；可以有豪華版（全部共用一個 Play 商品 pass_special，NT$150），月卡不包含。
--     同一時間只能有一個特殊通行證；結束後 7 天內還能補領已達到的階級。
-- 發布後 App 才看得到。開始以後：階數、每階點數、獎勵、豪華版、開始時間都鎖住（玩家已經在領了），
-- 不能收回或刪除；點數規則、名稱、說明還可以改，特殊通行證的結束時間只能延後。
--
-- 獎勵（free／premium 每一階一個物件，順序就是第 1、2、3… 階）：
--   {"coins":100,"diamonds":5,"flags":1,"xp":200,"maxHp":1,"hungerCap":5,
--    "items":{"POTION_SMALL":2},"buildings":{"BENCH":1}}   （都可以省略；代號照 App 的道具和建築）
-- 點數規則（rules，陣列，可以多條，會疊加）：
--   {"id":"focus","kind":"focus_rate","minutes":5,"points":3,"cap":200}
--   kind：focus_rate 專注每 N 分鐘 M 點、session_bonus 單場滿 N 分鐘再 M 點、first_focus 每天第一場、
--         daily_open 每天打開 App、quest 每個每日任務、all_quests 三個任務都完成、weekly_goal 每個週目標、
--         bonus_percent 加成 percent%（all = true 時任務等點數也加）
--   條件（都可以省略）：cap 每天最多幾點、from／to 日期（YYYY-MM-DD）、days 星期（1 一 … 7 日）、
--         from_hour／to_hour 時段（0–24，可以跨午夜，例如 22 到 2）、label 給玩家看的說明
--   id 是英數小寫 1–12 字，會寫進玩家的帳本；內建規則的 id 是 focus、quest、week，沿用才不會重複給。
-- =====================================================================================

do $$ begin
  if to_regprocedure('public.is_admin()') is null then raise exception '請先執行 admin_web.sql'; end if;
end $$;

create table if not exists public.pass_seasons (
  key             text primary key check (key ~ '^(\d{4}-(0[1-9]|1[0-2])|sp-[a-z0-9-]{1,30})$'),
  kind            text not null check (kind in ('monthly', 'special')),
  title_zh        text not null check (char_length(title_zh) between 1 and 20),
  title_en        text not null check (char_length(title_en) between 1 and 40),
  starts_at       timestamptz,
  ends_at         timestamptz,
  tiers           int not null default 50 check (tiers between 1 and 200),
  points_per_tier int not null default 100 check (points_per_tier between 1 and 100000),
  free            jsonb,
  premium         jsonb,
  has_premium     boolean not null default true,
  rules           jsonb,
  note            text check (note is null or char_length(note) <= 200),
  published_at    timestamptz,
  updated_at      timestamptz not null default now(),
  updated_by      uuid references auth.users (id) on delete set null,
  check ((kind = 'monthly') = (key !~ '^sp-')),
  check (kind = 'monthly' or (starts_at is not null and ends_at is not null and ends_at > starts_at))
);
alter table public.pass_seasons enable row level security;
revoke all on public.pass_seasons from anon, authenticated;

-- 開始的時間（月通行證：台灣時間那個月 1 號）。
create or replace function public.pass_season_start(s public.pass_seasons) returns timestamptz
language sql immutable set search_path = public as $$
  select case when s.kind = 'monthly' then (s.key || '-01')::timestamp at time zone 'Asia/Taipei' else s.starts_at end;
$$;

-- 一階的獎勵對不對：只有認得的欄位、數量在範圍內。錯了回傳原因，對的回傳 null。
create or replace function public.pass_gift_problem(g jsonb) returns text
language plpgsql immutable set search_path = public as $$
declare
  k text; v jsonb;
  lim constant jsonb := '{"coins":10000000,"diamonds":100000,"flags":1000,"xp":1000000,"maxHp":20,"hungerCap":100}';
begin
  if g is null or jsonb_typeof(g) <> 'object' then return '不是物件'; end if;
  for k, v in select * from jsonb_each(g) loop
    if lim ? k then
      if jsonb_typeof(v) <> 'number' or (v #>> '{}')::numeric <> floor((v #>> '{}')::numeric)
         or (v #>> '{}')::numeric < 0 or (v #>> '{}')::numeric > (lim ->> k)::numeric then
        return k || ' 要是 0 到 ' || (lim ->> k) || ' 的整數';
      end if;
    elsif k in ('items', 'buildings') then
      if jsonb_typeof(v) <> 'object' then return k || ' 要是 {代號: 數量}'; end if;
      if exists (select 1 from jsonb_each(v) e
                  where e.key !~ '^[A-Z][A-Z0-9_]{0,40}$' or (k = 'buildings' and e.key = 'HUT')
                     or jsonb_typeof(e.value) <> 'number' or (e.value #>> '{}')::numeric <> floor((e.value #>> '{}')::numeric)
                     or (e.value #>> '{}')::numeric < 1 or (e.value #>> '{}')::numeric > (case when k = 'items' then 999 else 50 end)) then
        return k || ' 的代號或數量不對';
      end if;
    elsif k = 'raids' then
      if jsonb_typeof(v) <> 'object' then return 'raids 要是 {副本代號: 數量}'; end if;
      if exists (select 1 from jsonb_each(v) e
                  where e.key !~ '^[a-z][a-z_]{0,40}$'
                     or jsonb_typeof(e.value) <> 'number' or (e.value #>> '{}')::numeric <> floor((e.value #>> '{}')::numeric)
                     or (e.value #>> '{}')::numeric < 1 or (e.value #>> '{}')::numeric > 10) then
        return '副本的代號或數量不對（每種 1～10 個）';
      end if;
    else
      return '不認得的欄位 ' || k;
    end if;
  end loop;
  return null;
end;
$$;

create or replace function public.pass_rules_problem(r jsonb) returns text
language plpgsql immutable set search_path = public as $$
declare
  x jsonb; k text; n int := 0;
begin
  if r is null then return null; end if;
  if jsonb_typeof(r) <> 'array' or jsonb_array_length(r) > 20 then return '規則要是陣列，最多 20 條'; end if;
  for x in select * from jsonb_array_elements(r) loop
    n := n + 1;
    if jsonb_typeof(x) <> 'object' then return '第 ' || n || ' 條不是物件'; end if;
    if coalesce(x ->> 'id', '') !~ '^[a-z0-9]{1,12}$' then return '第 ' || n || ' 條的 id 要是 1–12 個英數小寫'; end if;
    if coalesce(x ->> 'kind', '') not in ('focus_rate', 'session_bonus', 'first_focus', 'daily_open', 'quest', 'all_quests', 'weekly_goal', 'bonus_percent') then
      return '第 ' || n || ' 條的種類不對';
    end if;
    for k in select * from jsonb_object_keys(x) loop
      if k not in ('id', 'kind', 'minutes', 'points', 'percent', 'cap', 'from', 'to', 'days', 'from_hour', 'to_hour', 'all', 'label') then
        return '第 ' || n || ' 條有不認得的欄位 ' || k;
      end if;
    end loop;
    if (x ? 'minutes' and coalesce((x ->> 'minutes') ~ '^\d+$' and (x ->> 'minutes')::int <= 600, false) is not true)
       or (x ? 'points' and coalesce((x ->> 'points') ~ '^\d+$' and (x ->> 'points')::int <= 10000, false) is not true)
       or (x ? 'percent' and coalesce((x ->> 'percent') ~ '^\d+$' and (x ->> 'percent')::int <= 1000, false) is not true)
       or (x ? 'cap' and coalesce((x ->> 'cap') ~ '^\d+$' and (x ->> 'cap')::int <= 100000, false) is not true) then
      return '第 ' || n || ' 條的數字超出範圍';
    end if;
    if x ->> 'kind' in ('focus_rate', 'session_bonus') and coalesce((x ->> 'minutes')::int, 0) < 1 then return '第 ' || n || ' 條要填分鐘'; end if;
    if x ->> 'kind' = 'bonus_percent' and coalesce((x ->> 'percent')::int, 0) < 1 then return '第 ' || n || ' 條要填加成百分比';
    elsif x ->> 'kind' <> 'bonus_percent' and coalesce((x ->> 'points')::int, 0) < 1 then return '第 ' || n || ' 條要填點數'; end if;
    if (x ? 'from' and coalesce(x ->> 'from', '') !~ '^\d{4}-\d{2}-\d{2}$') or (x ? 'to' and coalesce(x ->> 'to', '') !~ '^\d{4}-\d{2}-\d{2}$')
       or (x ? 'from' and x ? 'to' and x ->> 'to' < x ->> 'from') then
      return '第 ' || n || ' 條的日期不對';
    end if;
    if x ? 'days' and (jsonb_typeof(x -> 'days') <> 'array'
       or exists (select 1 from jsonb_array_elements_text(x -> 'days') d where d !~ '^[1-7]$')) then
      return '第 ' || n || ' 條的星期不對';
    end if;
    if (x ? 'from_hour') <> (x ? 'to_hour')
       or (x ? 'from_hour' and (coalesce((x ->> 'from_hour') ~ '^\d+$' and (x ->> 'from_hour')::int <= 23, false) is not true
                                or coalesce((x ->> 'to_hour') ~ '^\d+$' and (x ->> 'to_hour')::int between 1 and 24, false) is not true
                                or (x ->> 'from_hour')::int = (x ->> 'to_hour')::int)) then
      return '第 ' || n || ' 條的時段不對';
    end if;
    if x ? 'all' and jsonb_typeof(x -> 'all') <> 'boolean' then return '第 ' || n || ' 條的 all 要是 true／false'; end if;
    if x ? 'label' and (jsonb_typeof(x -> 'label') <> 'string' or char_length(x ->> 'label') > 60) then return '第 ' || n || ' 條的說明最多 60 字'; end if;
  end loop;
  return null;
end;
$$;

-- App 讀的：這個月和下個月的月通行證，以及進行中、兩週內開始、結束不到 7 天的特殊通行證（都要已發布）。
create or replace function public.pass_seasons_now()
returns table (key text, kind text, title_zh text, title_en text, starts_at timestamptz, ends_at timestamptz,
               tiers int, points_per_tier int, free jsonb, premium jsonb, has_premium boolean, rules jsonb, note text)
language sql stable security definer set search_path = public as $$
  select s.key, s.kind, s.title_zh, s.title_en, s.starts_at, s.ends_at, s.tiers, s.points_per_tier,
         s.free, s.premium, s.has_premium, s.rules, s.note
    from public.pass_seasons s
   where s.published_at is not null
     and ((s.kind = 'monthly' and s.key in (to_char(now() at time zone 'Asia/Taipei', 'YYYY-MM'),
                                             to_char((now() at time zone 'Asia/Taipei') + interval '1 month', 'YYYY-MM')))
          or (s.kind = 'special' and s.starts_at < now() + interval '14 days' and s.ends_at + interval '7 days' > now()))
   order by s.kind, s.starts_at nulls first, s.key;
$$;
revoke all on function public.pass_seasons_now() from public;
grant execute on function public.pass_seasons_now() to anon, authenticated;

create or replace function public.admin_pass_seasons()
returns table (key text, kind text, title_zh text, title_en text, starts_at timestamptz, ends_at timestamptz,
               tiers int, points_per_tier int, free jsonb, premium jsonb, has_premium boolean, rules jsonb, note text,
               published_at timestamptz, updated_at timestamptz, by_username text, started boolean)
language plpgsql stable security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  return query
    select s.key, s.kind, s.title_zh, s.title_en, s.starts_at, s.ends_at, s.tiers, s.points_per_tier,
           s.free, s.premium, s.has_premium, s.rules, s.note, s.published_at, s.updated_at, p.username::text,
           public.pass_season_start(s) <= now()
      from public.pass_seasons s left join public.profiles p on p.id = s.updated_by
     order by public.pass_season_start(s) desc
     limit 200;
end;
$$;
revoke all on function public.admin_pass_seasons() from public, anon;
grant execute on function public.admin_pass_seasons() to authenticated;

-- 新增或修改（同一個 key 覆蓋）。p：上面欄位的物件；p_publish：true 發布、false 存草稿（開始前才能收回成草稿）。
create or replace function public.admin_save_pass_season(p jsonb, p_publish boolean)
returns void language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  v public.pass_seasons;
  was public.pass_seasons;
  why text;
  i int;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  if p is null or jsonb_typeof(p) <> 'object' then raise exception 'bad_pass:資料不對'; end if;
  v.key := coalesce(p ->> 'key', '');
  if v.key !~ '^(\d{4}-(0[1-9]|1[0-2])|sp-[a-z0-9-]{1,30})$' then raise exception 'bad_pass:代號要是 YYYY-MM（月通行證）或 sp-英數（特殊通行證）'; end if;
  v.kind := case when v.key ~ '^sp-' then 'special' else 'monthly' end;
  v.title_zh := trim(coalesce(p ->> 'title_zh', ''));
  v.title_en := trim(coalesce(p ->> 'title_en', ''));
  if char_length(v.title_zh) not between 1 and 20 or char_length(v.title_en) not between 1 and 40 then raise exception 'bad_pass:名稱：中文 1–20 字、英文 1–40 字'; end if;
  v.tiers := coalesce((p ->> 'tiers')::int, 50);
  v.points_per_tier := coalesce((p ->> 'points_per_tier')::int, 100);
  if v.tiers not between 1 and 200 then raise exception 'bad_pass:階數要在 1 到 200'; end if;
  if v.points_per_tier not between 1 and 100000 then raise exception 'bad_pass:每階點數要在 1 到 100000'; end if;
  v.free := case when jsonb_typeof(p -> 'free') = 'array' then p -> 'free' end;
  v.premium := case when jsonb_typeof(p -> 'premium') = 'array' then p -> 'premium' end;
  v.has_premium := case when v.kind = 'monthly' then true else coalesce((p ->> 'has_premium')::boolean, false) end;
  v.rules := case when jsonb_typeof(p -> 'rules') = 'array' then p -> 'rules' end;
  v.note := nullif(trim(coalesce(p ->> 'note', '')), '');
  if v.note is not null and char_length(v.note) > 200 then raise exception 'bad_pass:說明最多 200 字'; end if;
  if v.kind = 'special' then
    v.starts_at := (p ->> 'starts_at')::timestamptz;
    v.ends_at := (p ->> 'ends_at')::timestamptz;
    if v.starts_at is null or v.ends_at is null or v.ends_at <= v.starts_at then raise exception 'bad_pass:結束時間要在開始之後'; end if;
    if v.ends_at - v.starts_at > interval '120 days' then raise exception 'bad_pass:特殊通行證最長 120 天'; end if;
    if v.free is null then raise exception 'bad_pass:特殊通行證要設定免費線的獎勵'; end if;
    if v.has_premium and v.premium is null then raise exception 'bad_pass:有豪華版就要設定豪華線的獎勵'; end if;
    if v.rules is null or jsonb_array_length(v.rules) = 0 then raise exception 'bad_pass:特殊通行證至少要一條點數規則'; end if;
  else
    v.starts_at := null; v.ends_at := null;
    if v.tiers <> 50 and (v.free is null or v.premium is null) then raise exception 'bad_pass:階數不是 50 時，免費和豪華兩條線的獎勵都要設定'; end if;
  end if;
  if v.free is not null and jsonb_array_length(v.free) <> v.tiers then raise exception 'bad_pass:免費線要剛好 % 階', v.tiers; end if;
  if v.premium is not null and jsonb_array_length(v.premium) <> v.tiers then raise exception 'bad_pass:豪華線要剛好 % 階', v.tiers; end if;
  for i in 0 .. v.tiers - 1 loop
    why := case when v.free is not null then public.pass_gift_problem(v.free -> i) end;
    if why is not null then raise exception 'bad_pass:免費線第 % 階：%', i + 1, why; end if;
    why := case when v.premium is not null then public.pass_gift_problem(v.premium -> i) end;
    if why is not null then raise exception 'bad_pass:豪華線第 % 階：%', i + 1, why; end if;
  end loop;
  why := public.pass_rules_problem(v.rules);
  if why is not null then raise exception 'bad_pass:點數規則%', why; end if;

  select * into was from public.pass_seasons s where s.key = v.key;
  if was.key is null and public.pass_season_start(v) <= now() then
    raise exception 'pass_locked:已經開始的通行證不能新增';
  end if;
  if was.key is not null and public.pass_season_start(was) <= now() then
    -- 開始以後：只能改點數規則、名稱、說明，特殊通行證的結束時間只能延後；也不能收回。
    if was.published_at is not null and not p_publish then raise exception 'pass_locked:已經開始，不能收回'; end if;
    if was.published_at is null then raise exception 'pass_locked:沒有發布就開始了，不能再發布（請另外新增）'; end if;
    if v.tiers <> was.tiers or v.points_per_tier <> was.points_per_tier or v.free is distinct from was.free
       or v.premium is distinct from was.premium or v.has_premium <> was.has_premium or v.starts_at is distinct from was.starts_at then
      raise exception 'pass_locked:已經開始，階數、每階點數、獎勵、豪華版和開始時間都不能改';
    end if;
    if v.kind = 'special' and v.ends_at < was.ends_at then raise exception 'pass_locked:結束時間只能延後'; end if;
  end if;
  if p_publish and v.kind = 'special' and exists (
       select 1 from public.pass_seasons s
        where s.kind = 'special' and s.key <> v.key and s.published_at is not null
          and s.starts_at < v.ends_at and v.starts_at < s.ends_at) then
    raise exception 'bad_pass:同一時間只能有一個特殊通行證，和已發布的時間重疊了';
  end if;

  insert into public.pass_seasons as s (key, kind, title_zh, title_en, starts_at, ends_at, tiers, points_per_tier,
                                        free, premium, has_premium, rules, note, published_at, updated_at, updated_by)
  values (v.key, v.kind, v.title_zh, v.title_en, v.starts_at, v.ends_at, v.tiers, v.points_per_tier,
          v.free, v.premium, v.has_premium, v.rules, v.note, case when p_publish then now() end, now(), me)
  on conflict (key) do update
     set title_zh = excluded.title_zh, title_en = excluded.title_en, starts_at = excluded.starts_at, ends_at = excluded.ends_at,
         tiers = excluded.tiers, points_per_tier = excluded.points_per_tier, free = excluded.free, premium = excluded.premium,
         has_premium = excluded.has_premium, rules = excluded.rules, note = excluded.note,
         published_at = case when p_publish then coalesce(s.published_at, now()) end,
         updated_at = now(), updated_by = me;
  insert into public.admin_log (admin, action, target, detail)
  values (me,
          case when p_publish and was.published_at is null then '發布通行證'
               when not p_publish and was.published_at is not null then '收回通行證'
               when was.key is null then '新增通行證' else '編輯通行證' end,
          v.key || ' ' || v.title_zh,
          jsonb_build_object('tiers', v.tiers, 'points_per_tier', v.points_per_tier, 'custom_rewards', v.free is not null or v.premium is not null,
                             'rules', coalesce(jsonb_array_length(v.rules), 0), 'published', p_publish));
end;
$$;
revoke all on function public.admin_save_pass_season(jsonb, boolean) from public, anon;
grant execute on function public.admin_save_pass_season(jsonb, boolean) to authenticated;

create or replace function public.admin_delete_pass_season(p_key text)
returns void language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  gone public.pass_seasons;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  select * into gone from public.pass_seasons s where s.key = p_key;
  if gone.key is null then raise exception 'not_found'; end if;
  if gone.published_at is not null and public.pass_season_start(gone) <= now() then raise exception 'pass_locked:已經開始，不能刪除'; end if;
  delete from public.pass_seasons s where s.key = p_key;
  insert into public.admin_log (admin, action, target, detail)
  values (me, '刪除通行證', p_key || ' ' || gone.title_zh, jsonb_build_object('tiers', gone.tiers));
end;
$$;
revoke all on function public.admin_delete_pass_season(text) from public, anon;
grant execute on function public.admin_delete_pass_season(text) to authenticated;


-- #####################################################################################
-- ##### sql/surveys.sql
-- #####################################################################################

-- =====================================================================================
-- 孤島求生 滿意度問卷（1.0.0）
-- 在 ops.sql、admin_web.sql 之後執行（Supabase → SQL Editor）；可以重複執行。
-- =====================================================================================
-- * 管理員在後台設定題目、獎勵、抽中比例（1～100%）和開放時間。
-- * 題型：stars（1～5 星）、single（單選）、multi（勾選，可複選）、text（簡答，最多 500 字）。
-- * 只有登入的玩家會被抽到；每份問卷各自亂數抽（同一個人在同一份問卷結果固定）。
-- * 開放期間內，抽中的玩家打開 App 會在首頁看到問卷卡片；每人只能填一次。
-- * 填完後獎勵用系統信件寄給玩家（信箱領取，存檔健檢認得）。
-- * 開放後題目就不能再改（不然答案對不起來）；名稱、說明、結束時間還可以改。
-- =====================================================================================

do $$ begin
  if to_regclass('public.admin_mail') is null then raise exception '請先執行 ops.sql'; end if;
  if to_regprocedure('public.admin_gift_reward_ok(jsonb)') is null then raise exception '請先執行 admin_web.sql'; end if;
end $$;

create table if not exists public.surveys (
  id           bigint generated always as identity primary key,
  title        text not null check (char_length(title) between 1 and 40),
  intro        text check (intro is null or char_length(intro) <= 300),
  questions    jsonb not null check (jsonb_typeof(questions) = 'array'),
  reward       jsonb check (reward is null or jsonb_typeof(reward) = 'object'),
  percent      int not null check (percent between 1 and 100),
  starts_at    timestamptz not null,
  ends_at      timestamptz not null check (ends_at > starts_at),
  salt         text not null default md5(random()::text || clock_timestamp()::text),
  created_by   uuid references auth.users (id) on delete set null,
  created_at   timestamptz not null default now(),
  retracted_at timestamptz
);
create table if not exists public.survey_responses (
  survey_id  bigint not null references public.surveys (id) on delete cascade,
  user_id    uuid   not null references auth.users (id) on delete cascade,
  answers    jsonb  not null,
  mail_id    bigint,
  created_at timestamptz not null default now(),
  primary key (survey_id, user_id)
);
alter table public.surveys enable row level security;
alter table public.survey_responses enable row level security;
revoke all on public.surveys, public.survey_responses from anon, authenticated;

-- 這個玩家有沒有被這份問卷抽中（同一份問卷、同一個人，結果固定）。
create or replace function public.survey_picked(p_salt text, p_user uuid, p_percent int)
returns boolean language sql immutable set search_path = public as $$
  select p_percent >= 100 or (('x' || substr(md5(p_salt || p_user::text), 1, 7))::bit(28)::int % 100) < p_percent;
$$;

-- 題目的格式檢查。
create or replace function public.survey_questions_ok(q jsonb)
returns boolean language plpgsql immutable set search_path = public as $$
declare
  x jsonb;
  o jsonb;
begin
  if q is null or jsonb_typeof(q) <> 'array' or jsonb_array_length(q) not between 1 and 20 then return false; end if;
  for x in select * from jsonb_array_elements(q) loop
    if jsonb_typeof(x) <> 'object' or coalesce(x->>'kind', '') not in ('stars', 'single', 'multi', 'text') then return false; end if;
    if char_length(trim(coalesce(x->>'q', ''))) not between 1 and 200 then return false; end if;
    if x->>'kind' in ('single', 'multi') then
      if jsonb_typeof(x->'options') is distinct from 'array' or jsonb_array_length(x->'options') not between 2 and 10 then return false; end if;
      for o in select * from jsonb_array_elements(x->'options') loop
        if jsonb_typeof(o) <> 'string' or char_length(trim(o #>> '{}')) not between 1 and 60 then return false; end if;
      end loop;
    end if;
  end loop;
  return true;
end;
$$;

-- 答案的格式檢查（對照題目）：必填題要有答案。
create or replace function public.survey_answers_ok(q jsonb, a jsonb)
returns boolean language plpgsql immutable set search_path = public as $$
declare
  i int;
  x jsonb;
  v jsonb;
  n int;
  e jsonb;
  seen int[];
begin
  if jsonb_typeof(a) is distinct from 'array' or jsonb_array_length(a) <> jsonb_array_length(q) then return false; end if;
  for i in 0 .. jsonb_array_length(q) - 1 loop
    x := q->i;
    v := a->i;
    if v is null or jsonb_typeof(v) = 'null' or (jsonb_typeof(v) = 'string' and trim(v #>> '{}') = '') or (jsonb_typeof(v) = 'array' and jsonb_array_length(v) = 0) then
      if coalesce((x->>'required')::boolean, false) then return false; end if;
      continue;
    end if;
    n := coalesce(jsonb_array_length(x->'options'), 0);
    case x->>'kind'
      when 'stars' then
        if jsonb_typeof(v) <> 'number' or (v #>> '{}')::numeric not in (1, 2, 3, 4, 5) then return false; end if;
      when 'single' then
        if jsonb_typeof(v) <> 'number' or (v #>> '{}')::numeric <> floor((v #>> '{}')::numeric) or (v #>> '{}')::int not between 0 and n - 1 then return false; end if;
      when 'multi' then
        if jsonb_typeof(v) <> 'array' or jsonb_array_length(v) > n then return false; end if;
        seen := '{}';
        for e in select * from jsonb_array_elements(v) loop
          if jsonb_typeof(e) <> 'number' or (e #>> '{}')::numeric <> floor((e #>> '{}')::numeric) or (e #>> '{}')::int not between 0 and n - 1
             or (e #>> '{}')::int = any (seen) then return false; end if;
          seen := seen || (e #>> '{}')::int;
        end loop;
      when 'text' then
        if jsonb_typeof(v) <> 'string' or char_length(v #>> '{}') > 500 then return false; end if;
      else return false;
    end case;
  end loop;
  return true;
end;
$$;

-- App 讀的：這個玩家現在可以填的問卷（抽中、開放中、還沒填）。
create or replace function public.my_surveys()
returns table (id bigint, title text, intro text, questions jsonb, reward jsonb, ends_at timestamptz)
language sql stable security definer set search_path = public as $$
  select s.id, s.title, s.intro, s.questions, s.reward, s.ends_at
    from public.surveys s
   where auth.uid() is not null
     and s.retracted_at is null and s.starts_at <= now() and s.ends_at > now()
     and public.survey_picked(s.salt, auth.uid(), s.percent)
     and not exists (select 1 from public.survey_responses r where r.survey_id = s.id and r.user_id = auth.uid())
   order by s.ends_at
   limit 3;
$$;
revoke all on function public.my_surveys() from public, anon;
grant execute on function public.my_surveys() to authenticated;

-- App 送出答案。成功時回傳寄出的獎勵信 id（沒有獎勵就是 0）。
create or replace function public.submit_survey(p_id bigint, p_answers jsonb)
returns bigint language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  s public.surveys;
  mid bigint := 0;
  clean jsonb;
begin
  if me is null then raise exception 'not_signed_in'; end if;
  select * into s from public.surveys where id = p_id;
  if s.id is null or s.retracted_at is not null or now() < s.starts_at then raise exception 'survey_not_found'; end if;
  if now() >= s.ends_at then raise exception 'survey_closed'; end if;
  if not public.survey_picked(s.salt, me, s.percent) then raise exception 'survey_not_found'; end if;
  if exists (select 1 from public.survey_responses where survey_id = p_id and user_id = me) then raise exception 'survey_done'; end if;
  if not public.survey_answers_ok(s.questions, p_answers) then raise exception 'bad_answers'; end if;
  -- 簡答去掉前後空白，空字串存成 null。
  select coalesce(jsonb_agg(case when jsonb_typeof(v) = 'string' then to_jsonb(nullif(trim(v #>> '{}'), '')) else v end order by i), '[]'::jsonb)
    into clean from jsonb_array_elements(p_answers) with ordinality as t(v, i);
  if s.reward is not null and s.reward <> '{}'::jsonb then
    insert into public.admin_mail (target, title, body, reward, created_by)
    values (me, '感謝填寫問卷', '謝謝你填寫「' || s.title || '」！這是給你的小小謝禮，我們會認真看每一份回覆。', s.reward, null)
    returning id into mid;
  end if;
  insert into public.survey_responses (survey_id, user_id, answers, mail_id) values (p_id, me, clean, nullif(mid, 0));
  return mid;
end;
$$;
revoke all on function public.submit_survey(bigint, jsonb) from public, anon;
grant execute on function public.submit_survey(bigint, jsonb) to authenticated;

-- ---------------------------------------------------------------------------------------
-- 後台
-- ---------------------------------------------------------------------------------------
drop function if exists public.admin_surveys();
create function public.admin_surveys()
returns table (id bigint, title text, intro text, questions jsonb, reward jsonb, percent int, starts_at timestamptz, ends_at timestamptz,
               retracted_at timestamptz, created_at timestamptz, by_username text, responses bigint, invited bigint)
language plpgsql stable security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  return query
    select s.id, s.title, s.intro, s.questions, s.reward, s.percent, s.starts_at, s.ends_at, s.retracted_at, s.created_at, p.username::text,
           (select count(*) from public.survey_responses r where r.survey_id = s.id),
           (select count(*) from public.profiles x where public.survey_picked(s.salt, x.id, s.percent))
      from public.surveys s left join public.profiles p on p.id = s.created_by
     order by s.starts_at desc
     limit 200;
end;
$$;
revoke all on function public.admin_surveys() from public, anon;
grant execute on function public.admin_surveys() to authenticated;

-- 新增（p_id null）或編輯。已經開放的問卷不能改題目和比例。
create or replace function public.admin_save_survey(p_id bigint, p_title text, p_intro text, p_questions jsonb, p_reward jsonb,
                                                    p_percent int, p_starts_at timestamptz, p_ends_at timestamptz)
returns bigint language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  t text := trim(coalesce(p_title, ''));
  v_intro text := nullif(trim(coalesce(p_intro, '')), '');
  gift jsonb := case when p_reward is null or p_reward = '{}'::jsonb then null else p_reward end;
  prev public.surveys;
  out_id bigint;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  if char_length(t) not between 1 and 40 then raise exception 'bad_title'; end if;
  if v_intro is not null and char_length(v_intro) > 300 then raise exception 'bad_note'; end if;
  if not public.survey_questions_ok(p_questions) then raise exception 'bad_questions'; end if;
  if gift is not null and not public.admin_gift_reward_ok(gift) then raise exception 'bad_reward'; end if;
  if p_percent is null or p_percent not between 1 and 100 then raise exception 'bad_percent'; end if;
  if p_starts_at is null or p_ends_at is null or p_ends_at <= p_starts_at or p_ends_at - p_starts_at > interval '60 days' then raise exception 'bad_dates'; end if;
  if p_id is null then
    insert into public.surveys (title, intro, questions, reward, percent, starts_at, ends_at, created_by)
    values (t, v_intro, p_questions, gift, p_percent, p_starts_at, p_ends_at, me) returning id into out_id;
    insert into public.admin_log (admin, action, target, detail)
    values (me, '新增問卷', t, jsonb_build_object('percent', p_percent, 'starts_at', p_starts_at, 'ends_at', p_ends_at, 'reward', gift, 'questions', jsonb_array_length(p_questions)));
    return out_id;
  end if;
  select * into prev from public.surveys where id = p_id;
  if prev.id is null then raise exception 'survey_not_found'; end if;
  if prev.starts_at <= now() and (prev.questions is distinct from p_questions or prev.percent <> p_percent or prev.starts_at <> p_starts_at
                                 or prev.reward is distinct from gift) then
    raise exception 'survey_started';
  end if;
  update public.surveys set title = t, intro = v_intro, questions = p_questions, reward = gift, percent = p_percent,
                            starts_at = p_starts_at, ends_at = p_ends_at
   where id = p_id;
  insert into public.admin_log (admin, action, target, detail)
  values (me, '編輯問卷', t, jsonb_build_object('percent', p_percent, 'starts_at', p_starts_at, 'ends_at', p_ends_at));
  return p_id;
end;
$$;
revoke all on function public.admin_save_survey(bigint, text, text, jsonb, jsonb, int, timestamptz, timestamptz) from public, anon;
grant execute on function public.admin_save_survey(bigint, text, text, jsonb, jsonb, int, timestamptz, timestamptz) to authenticated;

create or replace function public.admin_end_survey(p_id bigint)
returns void language plpgsql security definer set search_path = public as $$
declare
  s public.surveys;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  update public.surveys set retracted_at = now() where id = p_id and retracted_at is null returning * into s;
  if s.id is null then raise exception 'survey_not_found'; end if;
  insert into public.admin_log (admin, action, target, detail) values (auth.uid(), '結束問卷', s.title, null);
end;
$$;
revoke all on function public.admin_end_survey(bigint) from public, anon;
grant execute on function public.admin_end_survey(bigint) to authenticated;

-- 刪除問卷（連同所有回覆；已寄出的獎勵信不會收回）。
create or replace function public.admin_delete_survey(p_id bigint)
returns void language plpgsql security definer set search_path = public as $$
declare
  s public.surveys;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  delete from public.surveys where id = p_id returning * into s;
  if s.id is null then raise exception 'survey_not_found'; end if;
  insert into public.admin_log (admin, action, target, detail) values (auth.uid(), '刪除問卷', s.title, null);
end;
$$;
revoke all on function public.admin_delete_survey(bigint) from public, anon;
grant execute on function public.admin_delete_survey(bigint) to authenticated;

-- 某份問卷的所有回覆（後台統計、匯出用）。
create or replace function public.admin_survey_responses(p_id bigint)
returns table (username text, name text, level int, answers jsonb, created_at timestamptz)
language plpgsql stable security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  return query
    select p.username::text, public.player_name(r.user_id), sv.level, r.answers, r.created_at
      from public.survey_responses r
      left join public.profiles p on p.id = r.user_id
      left join public.saves sv on sv.user_id = r.user_id
     where r.survey_id = p_id
     order by r.created_at desc
     limit 10000;
end;
$$;
revoke all on function public.admin_survey_responses(bigint) from public, anon;
grant execute on function public.admin_survey_responses(bigint) to authenticated;


-- #####################################################################################
-- ##### sql/comeback.sql
-- #####################################################################################

-- =====================================================================================
-- 孤島求生 回歸獎勵（1.0.0）：App 問伺服器「這個帳號上次上線是哪一天」
-- 在 ops.sql、admin_web.sql 之後執行（Supabase → SQL Editor）；可以重複執行。
-- =====================================================================================
-- 規則（獎勵本身在 App 裡發，這裡只回答日期）：
--   * 上線日來自 daily_active（存檔上傳時記下，台灣時間），只算今天以前的。
--   * App 拿這一天和手機自己記的「上次打開」取比較晚的那個；度假模式的天數不算離開。
--   * 離開 20 天以上：HP 回滿、飢餓歸零、修好燒毀的土地、找回離開期間 Game Over 失去的經驗，
--     加上依等級的金幣、鑽石、休息券和 7 天專注經驗／金幣 +30%。每 60 天最多一次。
-- =====================================================================================

do $$ begin
  if to_regclass('public.daily_active') is null then raise exception '請先執行 ops.sql'; end if;
end $$;

create or replace function public.my_last_active() returns date
language sql stable security definer set search_path = public as $$
  select max(a.day) from public.daily_active a
   where a.user_id = auth.uid()
     and a.day < (now() at time zone 'Asia/Taipei')::date;
$$;
revoke all on function public.my_last_active() from public, anon;
grant execute on function public.my_last_active() to authenticated;


-- #####################################################################################
-- ##### sql/revenue.sql
-- #####################################################################################

-- =====================================================================================
-- Luarvex 營收總覽（1.0.0）：Google Play 銷售／收益報表和 AdMob 廣告收入，所有 App 一起看
-- 在 admin_web.sql 之後執行（Supabase → SQL Editor）；可以重複執行。
-- =====================================================================================
-- 資料怎麼來：
--   * Edge Function `revenue-sync`（這個 repo 的 supabase/functions/revenue-sync/）每天跑一次，
--     讀 Google Play 的報表（Cloud Storage 上的 sales／earnings 壓縮檔）和 AdMob API，
--     把「這個月和上個月」重新整理後寫進 revenue_daily（同一段日期先刪再寫，所以退款會反映）。
--   * source：play = 銷售報表（買家付的金額，含稅，每天更新）；
--             play_net = 收益報表（扣掉稅和 Google 手續費後實際入帳，月初才出上個月的）；
--             admob = AdMob 預估收入（新台幣）。
--   * revenue_apps：App 代號和 Play 套件名稱、AdMob 應用程式 ID 的對應。對不上的照原始 ID 記。
-- 只有管理員能讀；網站不會拿到任何金鑰（金鑰都在 Supabase Secrets）。
-- =====================================================================================

do $$ begin
  if to_regprocedure('public.is_admin()') is null then raise exception '請先執行 admin_web.sql'; end if;
end $$;

create table if not exists public.revenue_apps (
  app          text primary key check (app ~ '^[a-z0-9_-]{1,30}$'),
  name         text not null check (char_length(name) between 1 and 40),
  play_package text unique,
  admob_app_id text unique,
  updated_at   timestamptz not null default now()
);
alter table public.revenue_apps enable row level security;
revoke all on public.revenue_apps from anon, authenticated;
insert into public.revenue_apps (app, name, play_package)
values ('islandsurvival', '孤島求生', 'com.islandsurvival.app')
on conflict (app) do nothing;

create table if not exists public.revenue_daily (
  app           text not null,
  source        text not null check (source in ('play', 'play_net', 'admob')),
  day           date not null,
  item          text not null default '',   -- Play：商品 ID（SKU）；AdMob：空白
  currency      text not null,
  amount        numeric not null default 0, -- play：買家付的（含稅）；play_net：實際入帳；admob：預估收入
  tax           numeric not null default 0,
  units         int not null default 0,     -- play：訂單數；admob：曝光數
  refunds       int not null default 0,
  refund_amount numeric not null default 0,
  extra         jsonb,
  updated_at    timestamptz not null default now(),
  primary key (app, source, day, item, currency)
);
create index if not exists revenue_daily_day on public.revenue_daily (day);
alter table public.revenue_daily enable row level security;
revoke all on public.revenue_daily from anon, authenticated;

create table if not exists public.revenue_sync_log (
  id      bigserial primary key,
  ran_at  timestamptz not null default now(),
  source  text not null,
  ok      boolean not null,
  rows    int not null default 0,
  detail  text
);
alter table public.revenue_sync_log enable row level security;
revoke all on public.revenue_sync_log from anon, authenticated;
revoke all on sequence public.revenue_sync_log_id_seq from anon, authenticated;

-- 後台：一段日期的每日營收（每個 App、來源、商品、幣別一列）。p_app：只看這款（遊戲各自的後台用）；null＝全部（總覽首頁）。
drop function if exists public.admin_revenue(date, date);
create or replace function public.admin_revenue(p_from date, p_to date, p_app text default null)
returns table (app text, app_name text, source text, day date, item text, currency text,
               amount numeric, tax numeric, units int, refunds int, refund_amount numeric)
language plpgsql stable security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  if p_from is null or p_to is null or p_to < p_from or p_to - p_from > 400 then raise exception 'bad_dates'; end if;
  return query
    select r.app, coalesce(a.name, r.app), r.source, r.day, r.item, r.currency,
           r.amount, r.tax, r.units, r.refunds, r.refund_amount
      from public.revenue_daily r
      left join public.revenue_apps a on a.app = r.app
     where r.day between p_from and p_to and (p_app is null or r.app = p_app)
     order by r.day, r.app, r.source, r.item;
end $$;

create or replace function public.admin_revenue_status()
returns jsonb
language plpgsql stable security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  return jsonb_build_object(
    'apps', coalesce((select jsonb_agg(to_jsonb(a) order by a.app) from public.revenue_apps a), '[]'::jsonb),
    'log', coalesce((select jsonb_agg(to_jsonb(l) order by l.id desc) from
                      (select * from public.revenue_sync_log order by id desc limit 20) l), '[]'::jsonb),
    'latest', (select jsonb_object_agg(s.source, s.day) from
                (select r.source, max(r.day) as day from public.revenue_daily r group by r.source) s),
    'can_sync', to_regprocedure('net.http_post(text,jsonb,jsonb,jsonb,integer)') is not null
                and to_regclass('vault.decrypted_secrets') is not null
  );
end $$;

create or replace function public.admin_save_revenue_app(p_app text, p_name text, p_play_package text, p_admob_app_id text)
returns void
language plpgsql security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  if p_app is null or p_app !~ '^[a-z0-9_-]{1,30}$' then raise exception 'bad_app'; end if;
  if coalesce(char_length(trim(p_name)), 0) not between 1 and 40 then raise exception 'bad_name'; end if;
  if p_play_package is not null and p_play_package !~ '^[a-zA-Z][a-zA-Z0-9_]*(\.[a-zA-Z0-9_]+)+$' then raise exception 'bad_package'; end if;
  if p_admob_app_id is not null and p_admob_app_id !~ '^ca-app-pub-\d+~\d+$' then raise exception 'bad_admob_id'; end if;
  insert into public.revenue_apps (app, name, play_package, admob_app_id, updated_at)
  values (p_app, trim(p_name), nullif(trim(p_play_package), ''), nullif(trim(p_admob_app_id), ''), now())
  on conflict (app) do update set name = excluded.name, play_package = excluded.play_package,
    admob_app_id = excluded.admob_app_id, updated_at = now();
  -- 之前對不上、照原始 ID 記的那些列，改記到這個 App。
  update public.revenue_daily r set app = p_app
   where r.app in (p_play_package, p_admob_app_id) and r.app <> p_app
     and not exists (select 1 from public.revenue_daily x where x.app = p_app and x.source = r.source
                       and x.day = r.day and x.item = r.item and x.currency = r.currency);
  insert into public.admin_log (admin, action, target, detail)
  values (auth.uid(), '營收 App 設定', p_app, jsonb_build_object('name', p_name, 'play', p_play_package, 'admob', p_admob_app_id));
end $$;

-- 後台的「立即同步」：用 Vault 裡的 revenue_cron_secret 叫 Edge Function（要先照 README 設好）。
create or replace function public.admin_sync_revenue()
returns void
language plpgsql security definer set search_path = public as $$
declare
  secret text;
  base text;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  if to_regprocedure('net.http_post(text,jsonb,jsonb,jsonb,integer)') is null or to_regclass('vault.decrypted_secrets') is null then
    raise exception 'sync_not_set_up';
  end if;
  execute $q$select decrypted_secret from vault.decrypted_secrets where name = 'revenue_cron_secret'$q$ into secret;
  execute $q$select decrypted_secret from vault.decrypted_secrets where name = 'project_url'$q$ into base;
  if secret is null or base is null then raise exception 'sync_not_set_up'; end if;
  execute $q$select net.http_post(url := $1, headers := $2, body := '{}'::jsonb, timeout_milliseconds := 120000)$q$
    using rtrim(base, '/') || '/functions/v1/revenue-sync',
          jsonb_build_object('Content-Type', 'application/json', 'x-cron-secret', secret);
  insert into public.admin_log (admin, action, target, detail) values (auth.uid(), '營收立即同步', null, null);
end $$;

revoke all on function public.admin_revenue(date, date, text) from public, anon;
revoke all on function public.admin_revenue_status() from public, anon;
revoke all on function public.admin_save_revenue_app(text, text, text, text) from public, anon;
revoke all on function public.admin_sync_revenue() from public, anon;
grant execute on function public.admin_revenue(date, date, text) to authenticated;
grant execute on function public.admin_revenue_status() to authenticated;
grant execute on function public.admin_save_revenue_app(text, text, text, text) to authenticated;
grant execute on function public.admin_sync_revenue() to authenticated;


-- #####################################################################################
-- ##### sql/admin_by_id.sql
-- #####################################################################################

-- 孤島求生管理後台：沒有玩家 ID 的帳號也能管理（1.0.0）
-- 在 Supabase SQL Editor 執行；可重複執行。要先執行過 ops.sql、admin_web.sql、admin_saves.sql。
--
-- 以前管理後台所有操作都用「玩家 ID」找人，還沒設定玩家 ID 的帳號（剛登入、還沒取 ID 就離開的）
-- 點不開、也停權不了。現在玩家 ID 和帳號編號（uuid）都能用：admin_user_ref() 統一找人，
-- admin_players / admin_player / admin_bans 多回傳帳號編號，玩家列表多了「沒有玩家 ID」篩選。
-- 這份是從 ops.sql、admin_web.sql、admin_saves.sql 抽出來的同一批函式（那三份也已經改好），
-- 只跑這份就好，不用重跑那三份。

-- admin_user_ref（ops.sql）
create or replace function public.admin_user_ref(p_ref text)
returns uuid language plpgsql stable security definer set search_path = public as $$
declare
  r text := lower(trim(trim(coalesce(p_ref, '')), '@'));
  u uuid;
begin
  if r ~ '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$' then
    select p.id into u from public.profiles p where p.id = r::uuid;
  elsif r <> '' then
    select p.id into u from public.profiles p where p.username = r;
  end if;
  return u;
end;
$$;

-- admin_ban（admin_web.sql）
create or replace function public.admin_ban(p_username text, p_kind text, p_reason text, p_until timestamptz)
returns void language plpgsql security definer set search_path = public as $$
declare
  them uuid;
  was boolean;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  if p_kind not in ('social', 'full') then raise exception 'bad_kind'; end if;
  if p_until is not null and p_until <= now() then raise exception 'bad_dates'; end if;
  if char_length(coalesce(p_reason, '')) > 300 then raise exception 'bad_reason'; end if;
  them := public.admin_user_ref(p_username);
  if them is null then raise exception 'user_not_found'; end if;
  if them = auth.uid() or exists (select 1 from public.profiles p where p.id = them and p.role = 'admin') then
    raise exception 'cannot_ban_admin';
  end if;
  select s.flagged into was from public.saves s where s.user_id = them;
  insert into public.bans (user_id, kind, reason, until, flagged_before, created_by)
  values (them, p_kind, trim(coalesce(p_reason, '')), p_until, was, auth.uid())
  on conflict (user_id) do update set kind = excluded.kind, reason = excluded.reason, until = excluded.until,
    created_by = excluded.created_by, created_at = now(),
    -- Re-banning someone still banned keeps the flag they had before the first ban.
    flagged_before = case when public.bans.until is null or public.bans.until > now() then public.bans.flagged_before else excluded.flagged_before end;
  -- Off the leaderboard while banned.
  update public.saves set flagged = true where user_id = them and not flagged;
end;
$$;

-- admin_bans（admin_web.sql）
drop function if exists public.admin_bans();
create or replace function public.admin_bans()
returns table (username text, name text, kind text, reason text, until timestamptz, created_at timestamptz, by_username text, active boolean,
               user_id uuid)
language plpgsql stable security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  return query
    select p.username::text, public.player_name(b.user_id), b.kind, b.reason, b.until, b.created_at, bp.username::text,
           b.until is null or b.until > now(), b.user_id
      from public.bans b
      left join public.profiles p on p.id = b.user_id
      left join public.profiles bp on bp.id = b.created_by
     order by (b.until is null or b.until > now()) desc, b.created_at desc
     limit 500;
end;
$$;

-- admin_clear_names（admin_web.sql）
create or replace function public.admin_clear_names(p_username text, p_clear_name boolean, p_clear_island boolean)
returns void language plpgsql security definer set search_path = public as $$
declare
  them uuid;
  old_name text;
  old_island text;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  select p.id, p.display_name, coalesce(s.island_name, p.island_name) into them, old_name, old_island
    from public.profiles p left join public.saves s on s.user_id = p.id
   where p.id = public.admin_user_ref(p_username);
  if them is null then raise exception 'user_not_found'; end if;
  if p_clear_name and old_name is not null then
    insert into public.moderated_names (user_id, kind, value) values (them, 'name', old_name) on conflict do nothing;
    update public.profiles set display_name = null where id = them;
  end if;
  if p_clear_island and old_island is not null then
    insert into public.moderated_names (user_id, kind, value) values (them, 'island', old_island) on conflict do nothing;
    update public.profiles set island_name = null where id = them;
    update public.saves set island_name = null where user_id = them;
  end if;
end;
$$;

-- admin_player（admin_web.sql）
create or replace function public.admin_player(p_username text)
returns jsonb language plpgsql stable security definer set search_path = public as $$
declare
  them uuid;
  pl jsonb;
  out jsonb;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  them := public.admin_user_ref(p_username);
  if them is null then raise exception 'user_not_found'; end if;
  select s.data #> '{tables,player,0}' into pl from public.saves s where s.user_id = them;
  select jsonb_build_object(
    'id', p.id, 'username', p.username::text, 'name', p.display_name, 'island_name', coalesce(s.island_name, p.island_name),
    'role', p.role, 'created_at', p.created_at, 'email', u.email, 'last_sign_in_at', u.last_sign_in_at,
    'provider', u.raw_app_meta_data ->> 'provider',
    'referral_code', p.referral_code::text, 'referral_claimed', p.referral_claimed,
    'save', case when s.user_id is null then null else jsonb_build_object(
        'level', s.level, 'focus_minutes', s.focus_minutes, 'prosperity', s.prosperity, 'land', s.land,
        'flagged', s.flagged, 'app_version', s.app_version, 'revision', s.revision, 'updated_at', s.updated_at,
        'bytes', octet_length(s.data::text),
        'coins', pl -> 'coins', 'diamonds', pl -> 'diamonds', 'hp', pl -> 'hp', 'xp', pl -> 'xp',
        'flags', pl -> 'expansionFlags', 'streak', pl -> 'streakCount', 'best_streak', pl -> 'bestStreak',
        'buildings', jsonb_array_length(coalesce(s.data #> '{tables,building}', '[]')),
        'tiles', jsonb_array_length(coalesce(s.data #> '{tables,tile}', '[]'))) end,
    'friends', (select count(*) from public.friendships f where f.status = 'accepted' and them in (f.requester, f.addressee)),
    'referees', (select count(*) from public.referrals r where r.referrer = them),
    'referred_by', (select rp.username::text from public.referrals r join public.profiles rp on rp.id = r.referrer where r.referee = them),
    'open_reports', (select count(*) from public.player_reports r where r.target = them and r.resolved_at is null),
    'all_reports', (select count(*) from public.player_reports r where r.target = them),
    'blocked_by', (select count(*) from public.player_blocks b where b.blocked = them),
    'feedback', (select count(*) from public.feedback f where f.user_id = them),
    'tutorial_generation', coalesce((select generation from public.tutorial_reissues t where t.user_id = them), 0),
    'codes', (select coalesce(jsonb_agg(jsonb_build_object('code', r.code::text, 'at', r.redeemed_at) order by r.redeemed_at desc), '[]')
                from public.gift_code_redemptions r where r.user_id = them),
    'moderated', (select coalesce(jsonb_agg(jsonb_build_object('kind', m.kind, 'value', m.value, 'at', m.at) order by m.at desc), '[]')
                    from public.moderated_names m where m.user_id = them),
    'sessions', (select coalesce(jsonb_agg(jsonb_build_object('started_at', x.started_at,
                    'minutes', round(extract(epoch from x.ended_at - x.started_at) / 60)) order by x.started_at desc), '[]')
                   from (select * from public.focus_sessions f where f.user_id = them order by f.started_at desc limit 10) x),
    'history', (select coalesce(jsonb_agg(jsonb_build_object('revision', h.revision, 'app_version', h.app_version,
                    'at', h.created_at, 'bytes', octet_length(h.data::text)) order by h.created_at desc), '[]')
                  from (select * from public.save_history h where h.user_id = them order by h.created_at desc limit 10) h)
  ) into out
  from public.profiles p
  join auth.users u on u.id = p.id
  left join public.saves s on s.user_id = p.id
  where p.id = them;
  return out;
end;
$$;

-- admin_player_extra（admin_web.sql）
create or replace function public.admin_player_extra(p_username text)
returns jsonb language plpgsql stable security definer set search_path = public as $$
declare
  them uuid;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  them := public.admin_user_ref(p_username);
  if them is null then raise exception 'user_not_found'; end if;
  return jsonb_build_object(
    'ban', (select jsonb_build_object('kind', b.kind, 'reason', b.reason, 'until', b.until, 'at', b.created_at)
              from public.bans b where b.user_id = them and (b.until is null or b.until > now())),
    'tutorial_step', (select s.tutorial_step from public.player_stats s where s.user_id = them),
    'tutorial_done', (select s.tutorial_done from public.player_stats s where s.user_id = them),
    'active_days_30', (select count(*) from public.daily_active a where a.user_id = them and a.day > (now() at time zone 'Asia/Taipei')::date - 30),
    'mail', (select count(*) from public.admin_mail m where m.target = them
               or (m.group_mail and exists (select 1 from public.admin_mail_recipients r where r.mail_id = m.id and r.user_id = them)))
  );
end;
$$;

-- admin_players（admin_web.sql）
drop function if exists public.admin_players(text, text);
create or replace function public.admin_players(p_query text default '', p_filter text default 'all')
returns table (username text, name text, island_name text, role text, level int, focus_minutes bigint,
               prosperity int, flagged boolean, app_version text, created_at timestamptz, last_save_at timestamptz,
               id uuid)
language plpgsql stable security definer set search_path = public as $$
declare
  q text := '%' || replace(replace(replace(coalesce(trim(p_query), ''), '\', '\\'), '%', '\%'), '_', '\_') || '%';
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  return query
    select p.username::text, p.display_name, coalesce(s.island_name, p.island_name), p.role,
           coalesce(s.level, 1), coalesce(s.focus_minutes, 0), coalesce(s.prosperity, 0), coalesce(s.flagged, false),
           s.app_version, p.created_at, s.updated_at, p.id
      from public.profiles p
      left join public.saves s on s.user_id = p.id
     where (coalesce(trim(p_query), '') = ''
            or p.username::text ilike q or p.display_name ilike q or p.id::text = lower(trim(p_query))
            or s.island_name ilike q or p.island_name ilike q)
       and case coalesce(p_filter, 'all')
             when 'admin' then p.role = 'admin'
             when 'glory' then p.role = 'glory'
             when 'flagged' then coalesce(s.flagged, false)
             when 'noid' then p.username is null
             when 'new' then p.created_at > now() - interval '7 days'
             when 'bots' then public.is_test_bot(p.id)
             else true end
       -- 1.0.9：測試機器人只在「機器人」篩選或搜尋時出現。
       and (coalesce(p_filter, 'all') = 'bots' or coalesce(trim(p_query), '') <> '' or not public.is_test_bot(p.id))
     order by s.updated_at desc nulls last, p.created_at desc
     limit 200;
end;
$$;

-- admin_purchases（admin_saves.sql）
create or replace function public.admin_purchases(p_username text)
returns table (product_id text, price_twd int, purchase_token text, status text, created_at timestamptz, refunded_at timestamptz)
language plpgsql stable security definer set search_path = public as $$
declare
  them uuid;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  them := public.admin_user_ref(p_username);
  if them is null then raise exception 'user_not_found'; end if;
  if to_regclass('public.purchases') is null then return; end if;
  return query execute
    'select product_id, price_twd, purchase_token, status, created_at, refunded_at
       from public.purchases where user_id = $1 order by created_at'
    using them;
end;
$$;

-- admin_reissue_tutorial（admin_web.sql）
create or replace function public.admin_reissue_tutorial(p_usernames text[])
returns int language plpgsql security definer set search_path = public as $$
declare
  n int := 0;
  them uuid;
  name text;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  if p_usernames is null or cardinality(p_usernames) > 500 then raise exception 'bad_list'; end if;
  foreach name in array p_usernames loop
    them := public.admin_user_ref(name);
    if them is not null then
      insert into public.tutorial_reissues (user_id, generation) values (them, 1)
      on conflict (user_id) do update set generation = public.tutorial_reissues.generation + 1, reissued_at = now();
      n := n + 1;
    end if;
  end loop;
  return n;
end;
$$;

-- admin_reset_gift_code（admin_web.sql）
create or replace function public.admin_reset_gift_code(p_code text, p_username text default null)
returns int language plpgsql security definer set search_path = public as $$
declare
  n int;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  delete from public.gift_code_redemptions r
   where r.code = trim(p_code)::citext
     and (p_username is null or r.user_id = public.admin_user_ref(p_username));
  get diagnostics n = row_count;
  update public.gift_codes g
     set uses = (select count(*) from public.gift_code_redemptions r where r.code = g.code)
   where g.code = trim(p_code)::citext;
  return n;
end;
$$;

-- admin_restore_save（admin_saves.sql）
create or replace function public.admin_restore_save(p_username text, p_source text, p_id bigint)
returns bigint language plpgsql security definer set search_path = public as $$
declare
  them uuid;
  d jsonb;
  v text;
  new_rev bigint;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  them := public.admin_user_ref(p_username);
  if them is null then raise exception 'user_not_found'; end if;
  if p_source = 'history' then
    select h.data, h.app_version into d, v from public.save_history h where h.id = p_id and h.user_id = them;
  elsif p_source = 'snapshot' then
    select n.data, n.app_version into d, v from public.save_snapshots n where n.id = p_id and n.user_id = them;
  elsif p_source = 'backup' then
    select b.data, b.app_version into d, v from public.admin_save_backups b where b.id = p_id and b.user_id = them;
  end if;
  if d is null then raise exception 'version_not_found'; end if;
  perform public.admin_backup_current(them, 'restore', null);
  insert into public.save_history (user_id, revision, data, app_version)
    select s.user_id, s.revision, s.data, s.app_version from public.saves s where s.user_id = them;
  update public.saves s
     set data = d, app_version = coalesce(v, s.app_version), device_id = 'admin-restore',
         db_version = coalesce(public.jnum(d -> 'dbVersion')::int, s.db_version),
         revision = s.revision + 1, updated_at = now()
   where s.user_id = them
  returning s.revision into new_rev;
  if new_rev is null then raise exception 'no_save'; end if;
  return new_rev;
end;
$$;

-- admin_save_data（admin_web.sql）
create or replace function public.admin_save_data(p_username text)
returns table (revision bigint, app_version text, updated_at timestamptz, flagged boolean, data jsonb)
language plpgsql stable security definer set search_path = public as $$
declare
  them uuid;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  them := public.admin_user_ref(p_username);
  if them is null then raise exception 'user_not_found'; end if;
  return query select s.revision, s.app_version, s.updated_at, s.flagged, s.data from public.saves s where s.user_id = them;
end;
$$;

-- admin_save_versions（admin_saves.sql）
drop function if exists public.admin_save_versions(text);
create or replace function public.admin_save_versions(p_username text)
returns table (source text, id bigint, revision bigint, at timestamptz, app_version text, bytes int,
               xp numeric, coins numeric, diamonds numeric, tiles int, buildings int, note text)
language plpgsql stable security definer set search_path = public as $$
declare
  them uuid;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  them := public.admin_user_ref(p_username);
  if them is null then raise exception 'user_not_found'; end if;
  return query
    select x.source, x.id, x.revision, x.at, x.app_version, octet_length(x.data::text),
           public.jnum(x.data #> '{tables,player,0,xp}'), public.jnum(x.data #> '{tables,player,0,coins}'),
           public.jnum(x.data #> '{tables,player,0,diamonds}'),
           jsonb_array_length(coalesce(x.data #> '{tables,tile}', '[]')), jsonb_array_length(coalesce(x.data #> '{tables,building}', '[]')),
           x.note
      from (
        select 'current'::text source, 0::bigint id, s.revision, s.updated_at at, s.app_version, s.data, null::text note
          from public.saves s where s.user_id = them
        union all
        select 'history', h.id, h.revision, h.created_at, h.app_version, h.data, null from public.save_history h where h.user_id = them
        union all
        select 'snapshot', n.id, n.revision, n.saved_at, n.app_version, n.data, null from public.save_snapshots n where n.user_id = them
        union all
        select 'backup', b.id, b.revision, b.created_at, b.app_version, b.data,
               (case b.kind when 'fix' then '校正前' when 'adjust' then '手動調整前' else '回復前' end)
                 || coalesce('：' || b.reason, '')
          from public.admin_save_backups b where b.user_id = them
      ) x
     order by x.at desc nulls last;
end;
$$;

-- admin_send_mail（admin_web.sql）
drop function if exists public.admin_send_mail(text, text, text, jsonb, timestamptz, boolean);
create or replace function public.admin_send_mail(p_usernames text[], p_title text, p_body text, p_reward jsonb,
                                                  p_expire_at timestamptz, p_include_new boolean, p_send_at timestamptz)
returns bigint language plpgsql security definer set search_path = public as $$
declare
  names text[];
  ids uuid[];
  missing text;
  new_id bigint;
  v_send timestamptz := case when p_send_at > now() then p_send_at end;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  select coalesce(array_agg(distinct x), '{}') into names
    from (select lower(trim(trim(u), '@')) x from unnest(coalesce(p_usernames, '{}')) u) t where x <> '';
  if cardinality(names) > 500 then raise exception 'bad_list'; end if;
  select string_agg(n, '、' order by n) into missing
    from unnest(names) n where public.admin_user_ref(n) is null;
  if missing is not null then raise exception 'users_not_found:%', missing; end if;
  select coalesce(array_agg(distinct public.admin_user_ref(n)), '{}') into ids from unnest(names) n;
  if char_length(trim(coalesce(p_title, ''))) not between 1 and 40 then raise exception 'bad_title'; end if;
  if char_length(trim(coalesce(p_body, ''))) not between 1 and 2000 then raise exception 'bad_body'; end if;
  if p_reward is not null and p_reward <> '{}'::jsonb and not public.admin_gift_reward_ok(p_reward) then raise exception 'bad_reward'; end if;
  if v_send > now() + interval '365 days' then raise exception 'bad_send_at'; end if;
  if p_expire_at is not null and p_expire_at <= coalesce(v_send, now()) then raise exception 'bad_dates'; end if;
  insert into public.admin_mail (target, group_mail, title, body, reward, include_new, expire_at, send_at, created_by)
  values (case when cardinality(ids) = 1 then ids[1] end, cardinality(ids) > 1, trim(p_title), trim(p_body),
          nullif(p_reward, '{}'::jsonb), cardinality(ids) = 0 and coalesce(p_include_new, false), p_expire_at, v_send, auth.uid())
  returning id into new_id;
  if cardinality(ids) > 1 then
    insert into public.admin_mail_recipients (mail_id, user_id) select new_id, unnest(ids);
  end if;
  return new_id;
end;
$$;

-- admin_set_flag（admin_web.sql）
create or replace function public.admin_set_flag(p_username text, p_flagged boolean)
returns void language plpgsql security definer set search_path = public as $$
declare
  them uuid;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  them := public.admin_user_ref(p_username);
  if them is null then raise exception 'user_not_found'; end if;
  update public.saves set flagged = p_flagged where user_id = them;
  if not found then raise exception 'no_save'; end if;
end;
$$;

-- admin_set_role（admin_web.sql）
create or replace function public.admin_set_role(p_username text, p_role text)
returns void language plpgsql security definer set search_path = public as $$
declare
  them uuid;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  if p_role not in ('admin', 'glory', 'default') then raise exception 'bad_role'; end if;
  them := public.admin_user_ref(p_username);
  if them is null then raise exception 'user_not_found'; end if;
  if them = auth.uid() and p_role <> 'admin' then raise exception 'cannot_demote_self'; end if;
  update public.profiles set role = p_role where id = them;
end;
$$;

-- admin_set_unlimited（admin_web.sql）
create or replace function public.admin_set_unlimited(p_username text, p_on boolean)
returns void language plpgsql security definer set search_path = public as $$
declare
  them uuid;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  select p.id into them from public.profiles p where p.id = public.admin_user_ref(p_username) and p.role = 'admin';
  if them is null then raise exception 'not_an_admin_account'; end if;
  insert into public.admin_prefs (user_id, unlimited) values (them, coalesce(p_on, false))
  on conflict (user_id) do update set unlimited = excluded.unlimited;
end;
$$;

-- admin_unban（admin_web.sql）
create or replace function public.admin_unban(p_username text)
returns void language plpgsql security definer set search_path = public as $$
declare
  them uuid;
  b public.bans;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  them := public.admin_user_ref(p_username);
  if them is null then raise exception 'user_not_found'; end if;
  delete from public.bans where user_id = them returning * into b;
  if b.user_id is null then raise exception 'not_banned'; end if;
  if b.flagged_before is false then update public.saves set flagged = false where user_id = them; end if;
end;
$$;

-- admin_unmoderate_name（admin_web.sql）
create or replace function public.admin_unmoderate_name(p_username text, p_kind text, p_value text)
returns void language plpgsql security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  delete from public.moderated_names m
   where m.user_id = public.admin_user_ref(p_username)
     and m.kind = p_kind and m.value = p_value;
end;
$$;

-- admin_visit_island（ops.sql）
create or replace function public.admin_visit_island(p_username text)
returns jsonb language plpgsql stable security definer set search_path = public as $$
declare
  them uuid;
  result jsonb;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  them := public.admin_user_ref(p_username);
  if them is null then raise exception 'user_not_found'; end if;
  select jsonb_build_object(
           'username', (select username::text from public.profiles where id = them),
           'name', public.player_name(them),
           'island_name', s.island_name,
           'level', s.level,
           'updated_at', s.updated_at,
           'tile', coalesce(s.data -> 'tables' -> 'tile', '[]'::jsonb),
           'building', coalesce(s.data -> 'tables' -> 'building', '[]'::jsonb),
           'can_build', false
         )
    into result
    from public.saves s where s.user_id = them;
  if result is null then raise exception 'no_cloud_save'; end if;
  return result;
end;
$$;

-- admin_write_save（admin_saves.sql）
create or replace function public.admin_write_save(p_username text, p_revision bigint, p_data jsonb, p_level int,
                                                   p_kind text, p_reason text)
returns bigint language plpgsql security definer set search_path = public as $$
declare
  them uuid;
  new_rev bigint;
  why text := nullif(left(trim(coalesce(p_reason, '')), 200), '');
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  if p_kind not in ('fix', 'adjust') then raise exception 'bad_kind'; end if;
  if p_kind = 'adjust' and why is null then raise exception 'reason_required'; end if;
  them := public.admin_user_ref(p_username);
  if them is null then raise exception 'user_not_found'; end if;
  if p_data ->> 'app' is distinct from 'islandsurvival' or jsonb_array_length(coalesce(p_data #> '{tables,player}', '[]')) <> 1
     or coalesce(p_data ->> 'packed', '') = '' then
    raise exception 'bad_save';
  end if;
  if not exists (select 1 from public.saves s where s.user_id = them and s.revision = p_revision) then
    raise exception 'save_changed';
  end if;
  perform public.admin_backup_current(them, p_kind, why);
  insert into public.save_history (user_id, revision, data, app_version)
    select s.user_id, s.revision, s.data, s.app_version from public.saves s where s.user_id = them;
  perform set_config('island.admin_action',
    case p_kind when 'fix' then '校正存檔' else '手動調整存檔' end || coalesce('：' || why, ''), true);
  update public.saves s
     set data = p_data, device_id = 'admin-restore',
         db_version = coalesce(public.jnum(p_data -> 'dbVersion')::int, s.db_version),
         level = greatest(1, least(100, coalesce(p_level, s.level))),
         revision = s.revision + 1, updated_at = now()
   where s.user_id = them
  returning s.revision into new_rev;
  perform set_config('island.admin_action', '', true);
  return new_rev;
end;
$$;

-- 權限：admin_user_ref 只給其他函式內部用；其他的給登入的帳號（函式裡面再檢查是不是管理員）。
revoke all on function public.admin_user_ref(text) from public, anon, authenticated;
revoke all on function public.admin_ban(text, text, text, timestamptz) from public, anon;
grant execute on function public.admin_ban(text, text, text, timestamptz) to authenticated;
revoke all on function public.admin_bans() from public, anon;
grant execute on function public.admin_bans() to authenticated;
revoke all on function public.admin_clear_names(text, boolean, boolean) from public, anon;
grant execute on function public.admin_clear_names(text, boolean, boolean) to authenticated;
revoke all on function public.admin_player(text) from public, anon;
grant execute on function public.admin_player(text) to authenticated;
revoke all on function public.admin_player_extra(text) from public, anon;
grant execute on function public.admin_player_extra(text) to authenticated;
revoke all on function public.admin_players(text, text) from public, anon;
grant execute on function public.admin_players(text, text) to authenticated;
revoke all on function public.admin_purchases(text) from public, anon;
grant execute on function public.admin_purchases(text) to authenticated;
revoke all on function public.admin_reissue_tutorial(text[]) from public, anon;
grant execute on function public.admin_reissue_tutorial(text[]) to authenticated;
revoke all on function public.admin_reset_gift_code(text, text) from public, anon;
grant execute on function public.admin_reset_gift_code(text, text) to authenticated;
revoke all on function public.admin_restore_save(text, text, bigint) from public, anon;
grant execute on function public.admin_restore_save(text, text, bigint) to authenticated;
revoke all on function public.admin_save_data(text) from public, anon;
grant execute on function public.admin_save_data(text) to authenticated;
revoke all on function public.admin_save_versions(text) from public, anon;
grant execute on function public.admin_save_versions(text) to authenticated;
revoke all on function public.admin_send_mail(text[], text, text, jsonb, timestamptz, boolean, timestamptz) from public, anon;
grant execute on function public.admin_send_mail(text[], text, text, jsonb, timestamptz, boolean, timestamptz) to authenticated;
revoke all on function public.admin_set_flag(text, boolean) from public, anon;
grant execute on function public.admin_set_flag(text, boolean) to authenticated;
revoke all on function public.admin_set_role(text, text) from public, anon;
grant execute on function public.admin_set_role(text, text) to authenticated;
revoke all on function public.admin_set_unlimited(text, boolean) from public, anon;
grant execute on function public.admin_set_unlimited(text, boolean) to authenticated;
revoke all on function public.admin_unban(text) from public, anon;
grant execute on function public.admin_unban(text) to authenticated;
revoke all on function public.admin_unmoderate_name(text, text, text) from public, anon;
grant execute on function public.admin_unmoderate_name(text, text, text) to authenticated;
revoke all on function public.admin_visit_island(text) from public, anon;
grant execute on function public.admin_visit_island(text) to authenticated;
revoke all on function public.admin_write_save(text, bigint, jsonb, int, text, text) from public, anon;
grant execute on function public.admin_write_save(text, bigint, jsonb, int, text, text) to authenticated;


-- #####################################################################################
-- ##### sql/study_rooms_admin.sql
-- #####################################################################################

-- 孤島求生管理後台：讀書室和月卡訂閱（1.0.0）
-- 在 Supabase SQL Editor 執行；可重複執行。要先執行過 App repo 的 study_rooms.sql，以及這個 repo 的
-- admin_web.sql。
--
--   admin_study_rooms()                 開著的讀書室：名稱、代碼、房主、人數、正在專注的人數
--   admin_close_study_room(id, reason)  強制關閉一間（名稱不當等）：所有人被移出，記進操作紀錄
--   admin_subscriptions()               島主月卡訂閱的概況（purchases 表裡 island_membership 的紀錄）

do $$ begin
  if to_regprocedure('public.is_admin()') is null then raise exception '請先執行 admin_web.sql'; end if;
  if to_regclass('public.study_rooms') is null then raise exception '請先執行 App repo 的 docs/supabase/study_rooms.sql'; end if;
end $$;

create or replace function public.admin_study_rooms()
returns table (id bigint, code text, name text, owner_id uuid, owner_username text, owner_name text,
               members int, focusing int, created_at timestamptz)
language plpgsql stable security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  return query
    select r.id, r.code, r.name, r.owner, p.username::text, public.player_name(r.owner),
           (select count(*)::int from public.study_room_members m where m.room_id = r.id),
           (select count(*)::int from public.study_room_members m where m.room_id = r.id and m.state = 'focus' and m.focus_until > now()),
           r.created_at
      from public.study_rooms r
      left join public.profiles p on p.id = r.owner
     where r.closed_at is null
     order by r.created_at desc
     limit 500;
end;
$$;

create or replace function public.admin_close_study_room(p_id bigint, p_reason text default null)
returns void language plpgsql security definer set search_path = public as $$
declare
  r public.study_rooms;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  select * into r from public.study_rooms where id = p_id;
  if r.id is null or r.closed_at is not null then raise exception 'room_not_found'; end if;
  delete from public.study_room_members where room_id = p_id;
  update public.study_rooms set closed_at = now() where id = p_id;
  insert into public.admin_log (admin, action, target, detail)
  values (auth.uid(), '關閉讀書室', r.name, jsonb_build_object('code', r.code, 'reason', nullif(trim(coalesce(p_reason, '')), '')));
end;
$$;

-- 月卡訂閱：每筆扣款（首月、每次續訂）在 purchases 有一筆，purchase_token 是「token#訂單編號」，
-- 續訂的訂單編號結尾是「..0」「..1」…。沒有 Google 的即時通知，所以「訂閱中」是估計：
-- 最近一個月內有扣款、沒退款的人。「沒續訂」是上一期扣款在 1～2 個月前、之後沒有再扣款的人。
create or replace function public.admin_subscriptions()
returns jsonb language plpgsql stable security definer set search_path = public as $$
declare
  rows_ jsonb;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  with subs as (
    select user_id, price_twd, created_at, purchase_token ~ '\.\.[0-9]+$' as renewal
      from public.purchases
     where product_id = 'island_membership' and status = 'granted'
  ), latest as (
    select user_id, max(created_at) as last_at, min(created_at) as first_at from subs group by user_id
  ), months as (
    select to_char(date_trunc('month', created_at at time zone 'Asia/Taipei'), 'YYYY-MM') as month,
           count(*) filter (where not renewal) as new_subs,
           count(*) filter (where renewal) as renewals,
           coalesce(sum(price_twd), 0) as revenue
      from subs
     where created_at > now() - interval '6 months'
     group by 1
  )
  select jsonb_build_object(
    'active', (select count(*) from latest where last_at > now() - interval '1 month' - interval '3 days'),
    'new_30', (select count(*) from latest where first_at > now() - interval '30 days'),
    'renewals_30', (select count(*) from subs where renewal and created_at > now() - interval '30 days'),
    'revenue_30', (select coalesce(sum(price_twd), 0) from subs where created_at > now() - interval '30 days'),
    'lapsed_30', (select count(*) from latest where last_at <= now() - interval '1 month' - interval '3 days'
                                              and last_at > now() - interval '2 months' - interval '3 days'),
    'ever', (select count(*) from latest),
    'refunded', (select count(*) from public.purchases where product_id = 'island_membership' and status = 'refunded'),
    'months', coalesce((select jsonb_agg(to_jsonb(m) order by m.month desc) from months m), '[]'::jsonb)
  ) into rows_;
  return rows_;
end;
$$;

do $$
declare
  f text;
begin
  foreach f in array array['admin_study_rooms()', 'admin_close_study_room(bigint, text)', 'admin_subscriptions()'] loop
    execute format('revoke all on function public.%s from public, anon', f);
    execute format('grant execute on function public.%s to authenticated', f);
  end loop;
end $$;


-- #####################################################################################
-- ##### sql/teams_admin.sql
-- #####################################################################################

-- 孤島求生管理後台：團隊和副本（1.0.0）
-- 在 Supabase SQL Editor 執行；可重複執行。要先執行過 App repo 的 teams.sql，以及這個 repo 的
-- admin_web.sql。
--
--   admin_teams()                      還在的團隊：名稱、代碼、隊長、人數、目前的副本（準備中或進行中）
--   admin_rename_team(id, name, reason) 改團隊名稱（名稱不當時），記進操作紀錄
--   admin_close_team(id, reason)       解散一個團隊：所有人被移出、進行中的副本結束、準備中的副本刪掉，記進操作紀錄
--   admin_suspend_team(id, reason)    停權：團隊還在、成員看得到原因，但不能開副本、開讀書室、加新人、改設定；副本也不再算分
--   admin_unsuspend_team(id)          解除停權
--   admin_give_team_card(id, days, reason) 送團隊月卡（補償、活動或測試）：接在目前月卡的後面
--   admin_raids()                      最近 30 天提供的副本：哪個團隊、哪一種、狀態（準備中／進行中／打倒／逃走）、進度、怒氣、大招次數

do $$ begin
  if to_regprocedure('public.is_admin()') is null then raise exception '請先執行 admin_web.sql'; end if;
  if to_regclass('public.teams') is null then raise exception '請先執行 App repo 的 docs/supabase/teams.sql'; end if;
end $$;

-- 1.0.0 的副本改版（50 種、準備後才開始）多了欄位：回傳的欄位變了要先刪掉舊的。
drop function if exists public.admin_teams();
drop function if exists public.admin_raids();

create or replace function public.admin_teams()
returns table (id bigint, code text, name text, leader_id uuid, leader_username text, leader_name text,
               members int, raid_kind text, raid_state text, raid_hp int, raid_done int, raid_ends timestamptz, raids_won int,
               created_at timestamptz, suspended_at timestamptz, suspend_reason text, card_until timestamptz, max_members int)
language plpgsql stable security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  return query
    select t.id, t.code, t.name, t.leader, p.username::text, public.player_name(t.leader),
           (select count(*)::int from public.team_members m where m.team_id = t.id),
           r.kind, case when r.id is null then null when r.started_at is null then 'ready' else 'running' end,
           r.hp, least(r.done, r.hp), r.ends_at,
           (select count(*)::int from public.team_raids w where w.team_id = t.id and w.won_at is not null),
           t.created_at, t.suspended_at, t.suspend_reason, public.team_card_until(t.id), public.team_max(t.id)
      from public.teams t
      left join public.profiles p on p.id = t.leader
      left join lateral (
        select * from public.team_raids x where x.team_id = t.id and x.won_at is null and (x.started_at is null or x.ends_at > now())
         order by x.created_at desc limit 1
      ) r on true
     where t.closed_at is null
     order by t.created_at desc
     limit 500;
end;
$$;

create or replace function public.admin_rename_team(p_id bigint, p_name text, p_reason text default null)
returns void language plpgsql security definer set search_path = public as $$
declare
  t public.teams;
  nm text := left(trim(coalesce(p_name, '')), 12);
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  select * into t from public.teams where id = p_id;
  if t.id is null or t.closed_at is not null then raise exception 'team_not_found'; end if;
  if nm = '' then raise exception 'bad_team_name'; end if;
  update public.teams set name = nm where id = p_id;
  insert into public.admin_log (admin, action, target, detail)
  values (auth.uid(), '改團隊名稱', t.name, jsonb_build_object('code', t.code, 'to', nm, 'reason', nullif(trim(coalesce(p_reason, '')), '')));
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
  update public.teams set closed_at = now(), leader = null where id = p_id;
  -- A raid still running ends now (whoever helped can still take the consolation reward).
  update public.team_raids set ends_at = now() where team_id = p_id and won_at is null and ends_at > now();
  -- One still waiting to start is taken away (nobody fought it).
  delete from public.team_raids where team_id = p_id and started_at is null;
  insert into public.admin_log (admin, action, target, detail)
  values (auth.uid(), '解散團隊', t.name, jsonb_build_object('code', t.code, 'reason', nullif(trim(coalesce(p_reason, '')), '')));
end;
$$;

create or replace function public.admin_suspend_team(p_id bigint, p_reason text default null)
returns void language plpgsql security definer set search_path = public as $$
declare
  t public.teams;
  why text := left(nullif(trim(coalesce(p_reason, '')), ''), 200);
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  select * into t from public.teams where id = p_id;
  if t.id is null or t.closed_at is not null then raise exception 'team_not_found'; end if;
  update public.teams set suspended_at = now(), suspend_reason = why where id = p_id;
  insert into public.admin_log (admin, action, target, detail)
  values (auth.uid(), '停權團隊', t.name, jsonb_build_object('code', t.code, 'reason', why));
end;
$$;

create or replace function public.admin_unsuspend_team(p_id bigint)
returns void language plpgsql security definer set search_path = public as $$
declare
  t public.teams;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  select * into t from public.teams where id = p_id;
  if t.id is null or t.closed_at is not null then raise exception 'team_not_found'; end if;
  update public.teams set suspended_at = null, suspend_reason = null where id = p_id;
  insert into public.admin_log (admin, action, target, detail)
  values (auth.uid(), '解除團隊停權', t.name, jsonb_build_object('code', t.code));
end;
$$;

create or replace function public.admin_give_team_card(p_id bigint, p_days int default 30, p_reason text default null)
returns timestamptz language plpgsql security definer set search_path = public as $$
declare
  t public.teams;
  st timestamptz;
  d int := least(greatest(coalesce(p_days, 30), 1), 366);
  why text := left(nullif(trim(coalesce(p_reason, '')), ''), 200);
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  select * into t from public.teams where id = p_id for update;
  if t.id is null or t.closed_at is not null then raise exception 'team_not_found'; end if;
  st := greatest(now(), coalesce(public.team_card_until(t.id), now()));
  insert into public.team_cards (team_id, bought_by, purchase_token, days, starts_at, ends_at, note)
  values (t.id, null, null, d, st, st + make_interval(days => d), coalesce(why, '後台贈送'));
  insert into public.admin_log (admin, action, target, detail)
  values (auth.uid(), '送團隊月卡', t.name, jsonb_build_object('code', t.code, 'days', d, 'reason', why));
  return st + make_interval(days => d);
end;
$$;

create or replace function public.admin_raids()
returns table (id bigint, team_name text, team_code text, kind text, member boolean, state text, paid text, hp int, done int,
               helpers int, rage int, rage_max int, ults int, created_at timestamptz,
               started_at timestamptz, ends_at timestamptz, won_at timestamptz, started_by text)
language plpgsql stable security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  return query
    select r.id, t.name, t.code, r.kind, r.member,
           case when r.started_at is null then 'ready' when r.won_at is not null then 'won'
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

revoke all on function public.admin_teams() from public, anon;
revoke all on function public.admin_rename_team(bigint, text, text) from public, anon;
revoke all on function public.admin_close_team(bigint, text) from public, anon;
revoke all on function public.admin_raids() from public, anon;
revoke all on function public.admin_suspend_team(bigint, text) from public, anon;
revoke all on function public.admin_unsuspend_team(bigint) from public, anon;
revoke all on function public.admin_give_team_card(bigint, int, text) from public, anon;
grant execute on function public.admin_suspend_team(bigint, text) to authenticated;
grant execute on function public.admin_unsuspend_team(bigint) to authenticated;
grant execute on function public.admin_give_team_card(bigint, int, text) to authenticated;
grant execute on function public.admin_teams() to authenticated;
grant execute on function public.admin_rename_team(bigint, text, text) to authenticated;
grant execute on function public.admin_close_team(bigint, text) to authenticated;
grant execute on function public.admin_raids() to authenticated;


-- #####################################################################################
-- ##### sql/member_trial.sql
-- #####################################################################################

-- 孤島求生：島主月卡免費試用（1.0.0）
-- 在 Supabase SQL Editor 執行；可重複執行。要先執行過這個 repo 的 admin_web.sql。
--
-- 後台開一檔「免費試用」活動（幾天、從什麼時候到什麼時候），活動期間內：
--   · 沒買過島主月卡、也沒領過試用的帳號，在 App 的會員頁會看到「免費試用 N 天」，按一下就開通。
--   · 每個帳號一輩子只能試用一次（不管是哪一檔活動）。
--   · 試用不送開通禮包（旗子、道具、休息券），只有會員期間和福利；每天的會員禮包照常可以領。
--
--   my_member_trial()                 App：目前可以領的試用（沒有就是空的）
--   claim_member_trial(id)            App：領試用，回傳天數（重試會回傳同樣的天數，App 每檔只給一次）
--   admin_member_trials()             後台：所有試用活動和領取人數
--   admin_save_member_trial(id, days, starts, ends, note)  後台：新增（id 給 null）或修改
--   admin_stop_member_trial(id)       後台：提早結束

do $$ begin
  if to_regprocedure('public.is_admin()') is null then raise exception '請先執行 admin_web.sql'; end if;
end $$;

create table if not exists public.member_trials (
  id         bigint generated always as identity primary key,
  days       int not null check (days between 1 and 30),
  starts_at  timestamptz not null default now(),
  ends_at    timestamptz not null,
  note       text,
  created_at timestamptz not null default now(),
  stopped_at timestamptz,
  check (ends_at > starts_at)
);
create table if not exists public.member_trial_claims (
  user_id    uuid primary key references auth.users (id) on delete cascade,
  trial_id   bigint not null references public.member_trials (id) on delete cascade,
  days       int not null,
  claimed_at timestamptz not null default now()
);
create index if not exists member_trial_claims_trial on public.member_trial_claims (trial_id);
alter table public.member_trials enable row level security;
alter table public.member_trial_claims enable row level security;

-- 這個帳號買過島主月卡（Play 訂閱）嗎？
create or replace function public.member_trial_bought(u uuid)
returns boolean language sql stable security definer set search_path = public as $$
  select exists (select 1 from public.purchases p where p.user_id = u and p.product_id like 'island_membership%');
$$;
revoke all on function public.member_trial_bought(uuid) from public, anon, authenticated;

-- 目前開放、而且這個帳號可以領的試用。已經領過這一檔的也會回傳（claimed = true），讓 App 補發。
create or replace function public.my_member_trial()
returns table (id bigint, days int, ends_at timestamptz, claimed boolean)
language plpgsql stable security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  c public.member_trial_claims;
begin
  if me is null then return; end if;
  select * into c from public.member_trial_claims x where x.user_id = me;
  if c.user_id is not null then
    return query select t.id, c.days, t.ends_at, true from public.member_trials t
      where t.id = c.trial_id and c.claimed_at > now() - interval '30 days';
    return;
  end if;
  if public.member_trial_bought(me) then return; end if;
  return query
    select t.id, t.days, t.ends_at, false from public.member_trials t
     where t.stopped_at is null and t.starts_at <= now() and t.ends_at > now()
     order by t.created_at desc limit 1;
end;
$$;

create or replace function public.claim_member_trial(p_id bigint)
returns int language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  t public.member_trials;
  c public.member_trial_claims;
begin
  if me is null then raise exception 'not_signed_in'; end if;
  select * into c from public.member_trial_claims x where x.user_id = me;
  if c.user_id is not null then
    if c.trial_id = p_id then return c.days; end if;
    raise exception 'trial_already_used';
  end if;
  if public.member_trial_bought(me) then raise exception 'trial_already_member'; end if;
  select * into t from public.member_trials x where x.id = p_id;
  if t.id is null or t.stopped_at is not null or t.starts_at > now() or t.ends_at <= now() then
    raise exception 'trial_closed';
  end if;
  insert into public.member_trial_claims (user_id, trial_id, days) values (me, t.id, t.days)
    on conflict (user_id) do nothing;
  select * into c from public.member_trial_claims x where x.user_id = me;
  if c.trial_id <> t.id then raise exception 'trial_already_used'; end if;
  return c.days;
end;
$$;

revoke all on function public.my_member_trial() from public, anon;
revoke all on function public.claim_member_trial(bigint) from public, anon;
grant execute on function public.my_member_trial() to authenticated;
grant execute on function public.claim_member_trial(bigint) to authenticated;

-- ---- 後台 -----------------------------------------------------------------------------

create or replace function public.admin_member_trials()
returns table (id bigint, days int, starts_at timestamptz, ends_at timestamptz, note text,
               created_at timestamptz, stopped_at timestamptz, claims int)
language plpgsql stable security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  return query
    select t.id, t.days, t.starts_at, t.ends_at, t.note, t.created_at, t.stopped_at,
           (select count(*)::int from public.member_trial_claims c where c.trial_id = t.id)
      from public.member_trials t
     order by t.created_at desc limit 50;
end;
$$;

create or replace function public.admin_save_member_trial(p_id bigint, p_days int, p_starts timestamptz, p_ends timestamptz, p_note text default null)
returns bigint language plpgsql security definer set search_path = public as $$
declare
  d int := least(greatest(coalesce(p_days, 7), 1), 30);
  st timestamptz := coalesce(p_starts, now());
  why text := left(nullif(trim(coalesce(p_note, '')), ''), 200);
  out_id bigint;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  if p_ends is null or p_ends <= st then raise exception 'bad_time'; end if;
  if p_id is null then
    insert into public.member_trials (days, starts_at, ends_at, note) values (d, st, p_ends, why) returning id into out_id;
  else
    update public.member_trials set days = d, starts_at = st, ends_at = p_ends, note = why, stopped_at = null
     where id = p_id returning id into out_id;
    if out_id is null then raise exception 'trial_not_found'; end if;
  end if;
  insert into public.admin_log (admin, action, target, detail)
  values (auth.uid(), case when p_id is null then '開放免費試用' else '修改免費試用' end, out_id::text,
          jsonb_build_object('days', d, 'starts', st, 'ends', p_ends, 'note', why));
  return out_id;
end;
$$;

create or replace function public.admin_stop_member_trial(p_id bigint)
returns void language plpgsql security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  update public.member_trials set stopped_at = now() where id = p_id and stopped_at is null;
  insert into public.admin_log (admin, action, target, detail)
  values (auth.uid(), '結束免費試用', p_id::text, '{}'::jsonb);
end;
$$;

revoke all on function public.admin_member_trials() from public, anon;
revoke all on function public.admin_save_member_trial(bigint, int, timestamptz, timestamptz, text) from public, anon;
revoke all on function public.admin_stop_member_trial(bigint) from public, anon;
grant execute on function public.admin_member_trials() to authenticated;
grant execute on function public.admin_save_member_trial(bigint, int, timestamptz, timestamptz, text) to authenticated;
grant execute on function public.admin_stop_member_trial(bigint) to authenticated;


-- #####################################################################################
-- ##### sql/test_bots.sql
-- #####################################################################################

-- 孤島求生管理後台：分開 Google 測試機器人（1.0.9）
-- 在 Supabase SQL Editor 執行；可重複執行。要先執行過 admin_web.sql、admin_by_id.sql。
-- 玩家數據的「玩家」變成「真人 + 機器人」（例如 49+7），活躍、新玩家、等級等數字都不算機器人；
-- 玩家列表預設藏起機器人，多一個「機器人」篩選。admin_web.sql、admin_by_id.sql 也已經改好。

-- 1.0.9：可疑帳號（Google 測試機器人、審核帳號、登入一下就走的帳號）。回傳原因，不是就回 null。
-- 共同條件：不是管理員或榮譽、沒有任何付款紀錄、註冊超過 1 小時、Lv 1、專注 0 分鐘
-- （Google 測試實驗室的帳號不看等級和專注）。符合其中一種就算：
--   · 信箱 @cloudtestlabaccounts.com（Google Play 發布前報告的測試機器人）
--   · 沒設玩家 ID
--   · 信箱是「英文名.4～6 位數字@gmail.com」（Google 審核人員的帳號樣式，例如 lelathompson.49057@gmail.com）
create or replace function public.suspect_reason(p_user uuid)
returns text language sql stable security definer set search_path = public as $$
  select case
           when lower(coalesce(u.email, '')) like '%@cloudtestlabaccounts.com' then 'Google 測試機器人'
           when coalesce(s.focus_minutes, 0) > 0 or coalesce(s.level, 1) > 1 then null
           when p.username is null then '沒設玩家 ID、沒玩過'
           when lower(coalesce(u.email, '')) ~ '^[a-z]+\.[0-9]{4,6}@gmail\.com$' then 'Google 審核帳號樣式'
         end
    from public.profiles p
    left join auth.users u on u.id = p.id
    left join public.saves s on s.user_id = p.id
   where p.id = p_user
     and coalesce(p.role, 'default') not in ('admin', 'glory')
     and p.created_at < now() - interval '1 hour'
     and (to_regclass('public.purchases') is null
          or not exists (select 1 from public.purchases pu where pu.user_id = p.id));
$$;
revoke all on function public.suspect_reason(uuid) from public, anon, authenticated;

-- 玩家數據、玩家列表用的「機器人」＝ 可疑帳號。
create or replace function public.is_test_bot(p_user uuid)
returns boolean language sql stable security definer set search_path = public as $$
  select public.suspect_reason(p_user) is not null;
$$;
revoke all on function public.is_test_bot(uuid) from public, anon, authenticated;

create or replace function public.admin_stats()
returns jsonb language plpgsql stable security definer set search_path = public as $$
declare
  today date := (now() at time zone 'Asia/Taipei')::date;
  out jsonb;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  with staff as (select id from public.profiles where role = 'admin'
                 union select id from public.profiles where public.is_test_bot(id)),  -- 1.0.9：機器人也不算
  pl as (select * from public.profiles where id not in (select id from staff)),
  sv as (select * from public.saves where user_id not in (select id from staff)),
  fs as (select * from public.focus_sessions where user_id not in (select id from staff)),
  ws as (select * from public.daily_wheel_spins where user_id not in (select id from staff)),
  act as (
    select user_id, (created_at at time zone 'Asia/Taipei')::date d from public.save_history where created_at > now() - interval '31 days'
    union select user_id, (updated_at at time zone 'Asia/Taipei')::date from sv where updated_at > now() - interval '31 days'
    union select user_id, (started_at at time zone 'Asia/Taipei')::date from fs where started_at > now() - interval '31 days'
    union select user_id, day from ws where day > today - 31
    union select user_id, day from public.daily_active where day > today - 31
  ),
  real_act as (select * from act where user_id not in (select id from staff)),
  days as (select generate_series(today - 13, today, interval '1 day')::date d)
  select jsonb_build_object(
    'players',        (select count(*) from pl),
    'bots',           (select count(*) from public.profiles where public.is_test_bot(id)),
    'with_save',      (select count(*) from sv),
    'new_today',      (select count(*) from pl where (created_at at time zone 'Asia/Taipei')::date = today),
    'new_7d',         (select count(*) from pl where created_at > now() - interval '7 days'),
    'active_today',   (select count(distinct user_id) from real_act where d = today),
    'active_7d',      (select count(distinct user_id) from real_act where d > today - 7),
    'active_30d',     (select count(distinct user_id) from real_act where d > today - 30),
    'focus_minutes',  (select coalesce(sum(focus_minutes), 0) from sv),
    'focus_today',    (select coalesce(sum(extract(epoch from ended_at - started_at) / 60), 0)::bigint
                         from fs where (started_at at time zone 'Asia/Taipei')::date = today),
    'sessions_today', (select count(*) from fs where (started_at at time zone 'Asia/Taipei')::date = today),
    'avg_level',      (select coalesce(round(avg(level), 1), 0) from sv),
    'flagged',        (select count(*) from sv where flagged),
    'friendships',    (select count(*) from public.friendships f where f.status = 'accepted'
                         and f.requester not in (select id from staff) and f.addressee not in (select id from staff)),
    'gifts_7d',       (select count(*) from public.gifts g where g.created_at > now() - interval '7 days' and g.sender not in (select id from staff)),
    'cofocus_7d',     (select count(*) from public.cofocus_claims c where c.day > today - 7 and c.user_id not in (select id from staff)),
    'codes_7d',       (select count(*) from public.gift_code_redemptions r where r.redeemed_at > now() - interval '7 days' and r.user_id not in (select id from staff)),
    'wheel_today',    (select count(*) from ws where day = today),
    'roles',          (select coalesce(jsonb_object_agg(role, n), '{}') from (select role, count(*) n from public.profiles group by role) r),
    'levels',         (select coalesce(jsonb_agg(jsonb_build_object('band', band, 'n', n) order by band), '[]')
                         from (select least(level / 10, 10) * 10 band, count(*) n from sv group by 1) b),
    'versions',       (select coalesce(jsonb_agg(jsonb_build_object('version', app_version, 'n', n) order by n desc), '[]')
                         from (select app_version, count(*) n from sv
                                where updated_at > now() - interval '30 days' group by 1 order by 2 desc limit 8) v),
    'wheel_prizes',   (select coalesce(jsonb_agg(jsonb_build_object('prize', prize, 'n', n) order by n desc), '[]')
                         from (select prize, count(*) n from ws where day > today - 7 group by 1) w),
    'daily',          (select jsonb_agg(jsonb_build_object(
                          'day', days.d,
                          'active', (select count(distinct user_id) from real_act where real_act.d = days.d),
                          'new', (select count(*) from pl where (pl.created_at at time zone 'Asia/Taipei')::date = days.d),
                          'focus', (select coalesce(sum(extract(epoch from ended_at - started_at) / 60), 0)::bigint
                                      from fs where (fs.started_at at time zone 'Asia/Taipei')::date = days.d)
                        ) order by days.d) from days)
  ) into out;
  return out;
end;
$$;

create or replace function public.admin_players(p_query text default '', p_filter text default 'all')
returns table (username text, name text, island_name text, role text, level int, focus_minutes bigint,
               prosperity int, flagged boolean, app_version text, created_at timestamptz, last_save_at timestamptz,
               id uuid)
language plpgsql stable security definer set search_path = public as $$
declare
  q text := '%' || replace(replace(replace(coalesce(trim(p_query), ''), '\', '\\'), '%', '\%'), '_', '\_') || '%';
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  return query
    select p.username::text, p.display_name, coalesce(s.island_name, p.island_name), p.role,
           coalesce(s.level, 1), coalesce(s.focus_minutes, 0), coalesce(s.prosperity, 0), coalesce(s.flagged, false),
           s.app_version, p.created_at, s.updated_at, p.id
      from public.profiles p
      left join public.saves s on s.user_id = p.id
     where (coalesce(trim(p_query), '') = ''
            or p.username::text ilike q or p.display_name ilike q or p.id::text = lower(trim(p_query))
            or s.island_name ilike q or p.island_name ilike q)
       and case coalesce(p_filter, 'all')
             when 'admin' then p.role = 'admin'
             when 'glory' then p.role = 'glory'
             when 'flagged' then coalesce(s.flagged, false)
             when 'noid' then p.username is null
             when 'new' then p.created_at > now() - interval '7 days'
             when 'bots' then public.is_test_bot(p.id)
             else true end
       -- 1.0.9：測試機器人只在「機器人」篩選或搜尋時出現。
       and (coalesce(p_filter, 'all') = 'bots' or coalesce(trim(p_query), '') <> '' or not public.is_test_bot(p.id))
     order by s.updated_at desc nulls last, p.created_at desc
     limit 200;
end;
$$;



-- #####################################################################################
-- ##### sql/account_sweep.sql
-- #####################################################################################

-- 孤島求生管理後台：可疑帳號清理（1.0.9）
-- 在 Supabase SQL Editor 執行；可重複執行。要先執行過 ops.sql、admin_web.sql、admin_by_id.sql。
--
-- 後台「可疑帳號」頁：列出可疑帳號（suspect_reason），勾選後一次寄確認信（系統信件，附一點獎勵）。
-- 寄出後，在期限內有打開 App、領信件獎勵、上傳存檔或專注的帳號算「已確認是真人」，會保留；
-- 期限到了以後按「刪除沒回應的帳號」，刪掉其餘還是可疑、沒有付款紀錄的帳號（auth.users，存檔等資料跟著刪）。
--   admin_suspects()                                    可疑帳號清單
--   admin_create_sweep(ids, title, body, reward, days)  寄確認信、開一批清理，回傳編號
--   admin_sweeps()                                      每一批的狀態
--   admin_sweep_members(id)                             一批裡每個帳號的狀態
--   admin_run_sweep(id)                                 期限到後刪掉沒回應的，回傳刪了幾個

-- 1.0.9：可疑帳號（Google 測試機器人、審核帳號、登入一下就走的帳號）。回傳原因，不是就回 null。
-- 共同條件：不是管理員或榮譽、沒有任何付款紀錄、註冊超過 1 小時、Lv 1、專注 0 分鐘
-- （Google 測試實驗室的帳號不看等級和專注）。符合其中一種就算：
--   · 信箱 @cloudtestlabaccounts.com（Google Play 發布前報告的測試機器人）
--   · 沒設玩家 ID
--   · 信箱是「英文名.4～6 位數字@gmail.com」（Google 審核人員的帳號樣式，例如 lelathompson.49057@gmail.com）
create or replace function public.suspect_reason(p_user uuid)
returns text language sql stable security definer set search_path = public as $$
  select case
           when lower(coalesce(u.email, '')) like '%@cloudtestlabaccounts.com' then 'Google 測試機器人'
           when coalesce(s.focus_minutes, 0) > 0 or coalesce(s.level, 1) > 1 then null
           when p.username is null then '沒設玩家 ID、沒玩過'
           when lower(coalesce(u.email, '')) ~ '^[a-z]+\.[0-9]{4,6}@gmail\.com$' then 'Google 審核帳號樣式'
         end
    from public.profiles p
    left join auth.users u on u.id = p.id
    left join public.saves s on s.user_id = p.id
   where p.id = p_user
     and coalesce(p.role, 'default') not in ('admin', 'glory')
     and p.created_at < now() - interval '1 hour'
     and (to_regclass('public.purchases') is null
          or not exists (select 1 from public.purchases pu where pu.user_id = p.id));
$$;
revoke all on function public.suspect_reason(uuid) from public, anon, authenticated;

-- 玩家數據、玩家列表用的「機器人」＝ 可疑帳號。
create or replace function public.is_test_bot(p_user uuid)
returns boolean language sql stable security definer set search_path = public as $$
  select public.suspect_reason(p_user) is not null;
$$;
revoke all on function public.is_test_bot(uuid) from public, anon, authenticated;

create table if not exists public.account_sweeps (
  id            bigint generated always as identity primary key,
  mail_id       bigint references public.admin_mail (id) on delete set null,
  created_at    timestamptz not null default now(),
  deadline      timestamptz not null,
  deleted_at    timestamptz,
  deleted_count int,
  created_by    uuid
);
-- 帳號刪掉後紀錄還在（user_id 不連 auth.users），label 是寄信當時的名字／ID／信箱。
create table if not exists public.account_sweep_members (
  sweep_id   bigint not null references public.account_sweeps (id) on delete cascade,
  user_id    uuid   not null,
  label      text,
  reason     text,
  deleted_at timestamptz,
  primary key (sweep_id, user_id)
);
alter table public.account_sweeps enable row level security;
alter table public.account_sweep_members enable row level security;

-- 帳號 [u] 在 [since] 之後有沒有回應（打開 App、領這批的信、上傳存檔、專注）。
create or replace function public.sweep_confirmed(u uuid, since timestamptz, p_mail bigint)
returns boolean language sql stable security definer set search_path = public as $$
  select exists (select 1 from public.daily_active d where d.user_id = u and d.day > (since at time zone 'Asia/Taipei')::date)
      or exists (select 1 from public.saves s where s.user_id = u and s.updated_at > since)
      or exists (select 1 from public.admin_mail_claims c where c.user_id = u and c.mail_id = p_mail)
      or (to_regclass('public.focus_sessions') is not null
          and exists (select 1 from public.focus_sessions f where f.user_id = u and f.started_at > since));
$$;
revoke all on function public.sweep_confirmed(uuid, timestamptz, bigint) from public, anon, authenticated;

create or replace function public.admin_suspects()
returns table (id uuid, username text, name text, email text, reason text, level int, focus_minutes bigint,
               app_version text, created_at timestamptz, last_seen timestamptz, pending_sweep bigint)
language plpgsql stable security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  return query
    select p.id, p.username::text, p.display_name, u.email::text, public.suspect_reason(p.id),
           coalesce(s.level, 1), coalesce(s.focus_minutes, 0)::bigint, s.app_version, p.created_at,
           greatest(s.updated_at, u.last_sign_in_at),
           (select max(m.sweep_id) from public.account_sweep_members m join public.account_sweeps w on w.id = m.sweep_id
             where m.user_id = p.id and w.deleted_at is null)
      from public.profiles p
      left join auth.users u on u.id = p.id
      left join public.saves s on s.user_id = p.id
     where public.suspect_reason(p.id) is not null
     order by p.created_at desc
     limit 500;
end;
$$;

create or replace function public.admin_create_sweep(p_ids uuid[], p_title text, p_body text, p_reward jsonb, p_days int)
returns bigint language plpgsql security definer set search_path = public as $$
declare
  ids uuid[];
  v_mail bigint;
  v_id bigint;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  select coalesce(array_agg(distinct x), '{}') into ids from unnest(coalesce(p_ids, '{}')) x where public.suspect_reason(x) is not null;
  if cardinality(ids) = 0 then raise exception 'no_suspects'; end if;
  if cardinality(ids) > 500 then raise exception 'bad_list'; end if;
  if coalesce(p_days, 0) not between 1 and 30 then raise exception 'bad_days'; end if;
  if char_length(trim(coalesce(p_title, ''))) not between 1 and 40 then raise exception 'bad_title'; end if;
  if char_length(trim(coalesce(p_body, ''))) not between 1 and 2000 then raise exception 'bad_body'; end if;
  if p_reward is not null and p_reward <> '{}'::jsonb and not public.admin_gift_reward_ok(p_reward) then raise exception 'bad_reward'; end if;
  insert into public.admin_mail (target, group_mail, title, body, reward, include_new, expire_at, created_by)
  values (null, true, trim(p_title), trim(p_body), nullif(p_reward, '{}'::jsonb), false, now() + make_interval(days => p_days), auth.uid())
  returning admin_mail.id into v_mail;
  insert into public.admin_mail_recipients (mail_id, user_id) select v_mail, unnest(ids);
  insert into public.account_sweeps (mail_id, deadline, created_by)
  values (v_mail, now() + make_interval(days => p_days), auth.uid())
  returning account_sweeps.id into v_id;
  insert into public.account_sweep_members (sweep_id, user_id, label, reason)
  select v_id, x,
         concat_ws(' · ', nullif(p.display_name, ''), '@' || p.username::text, u.email::text),
         public.suspect_reason(x)
    from unnest(ids) x
    left join public.profiles p on p.id = x
    left join auth.users u on u.id = x;
  return v_id;
end;
$$;

create or replace function public.admin_sweeps()
returns table (id bigint, mail_id bigint, created_at timestamptz, deadline timestamptz, deleted_at timestamptz,
               deleted_count int, total int, confirmed int, waiting int)
language plpgsql stable security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  return query
    select w.id, w.mail_id, w.created_at, w.deadline, w.deleted_at, w.deleted_count,
           (select count(*)::int from public.account_sweep_members m where m.sweep_id = w.id),
           (select count(*)::int from public.account_sweep_members m
             where m.sweep_id = w.id and m.deleted_at is null and exists (select 1 from auth.users u where u.id = m.user_id)
               and (public.sweep_confirmed(m.user_id, w.created_at, w.mail_id) or public.suspect_reason(m.user_id) is null)),
           (select count(*)::int from public.account_sweep_members m
             where m.sweep_id = w.id and m.deleted_at is null and exists (select 1 from auth.users u where u.id = m.user_id)
               and not public.sweep_confirmed(m.user_id, w.created_at, w.mail_id) and public.suspect_reason(m.user_id) is not null)
      from public.account_sweeps w
     order by w.created_at desc
     limit 50;
end;
$$;

-- status：deleted（已刪除）、gone（帳號已經不在了）、confirmed（有回應，會保留）、waiting（沒回應，期限到會刪）。
create or replace function public.admin_sweep_members(p_id bigint)
returns table (user_id uuid, label text, reason text, status text, username text)
language plpgsql stable security definer set search_path = public as $$
declare
  w public.account_sweeps;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  select * into w from public.account_sweeps s where s.id = p_id;
  if w.id is null then raise exception 'sweep_not_found'; end if;
  return query
    select m.user_id, m.label, m.reason,
           case when m.deleted_at is not null then 'deleted'
                when not exists (select 1 from auth.users u where u.id = m.user_id) then 'gone'
                when public.sweep_confirmed(m.user_id, w.created_at, w.mail_id) or public.suspect_reason(m.user_id) is null then 'confirmed'
                else 'waiting' end,
           (select p.username::text from public.profiles p where p.id = m.user_id)
      from public.account_sweep_members m
     where m.sweep_id = p_id
     order by 4 desc, m.label;
end;
$$;

create or replace function public.admin_run_sweep(p_id bigint)
returns int language plpgsql security definer set search_path = public as $$
declare
  w public.account_sweeps;
  gone uuid[];
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  select * into w from public.account_sweeps s where s.id = p_id for update;
  if w.id is null then raise exception 'sweep_not_found'; end if;
  if w.deleted_at is not null then raise exception 'sweep_done'; end if;
  if w.deadline > now() then raise exception 'sweep_not_due'; end if;
  select coalesce(array_agg(m.user_id), '{}') into gone
    from public.account_sweep_members m
   where m.sweep_id = p_id and m.deleted_at is null
     and exists (select 1 from auth.users u where u.id = m.user_id)
     and public.suspect_reason(m.user_id) is not null
     and not public.sweep_confirmed(m.user_id, w.created_at, w.mail_id);
  update public.account_sweep_members set deleted_at = now() where sweep_id = p_id and user_id = any (gone);
  delete from auth.users where id = any (gone);
  update public.account_sweeps set deleted_at = now(), deleted_count = cardinality(gone) where id = p_id;
  return cardinality(gone);
end;
$$;

revoke all on function public.admin_suspects() from public, anon;
revoke all on function public.admin_create_sweep(uuid[], text, text, jsonb, int) from public, anon;
revoke all on function public.admin_sweeps() from public, anon;
revoke all on function public.admin_sweep_members(bigint) from public, anon;
revoke all on function public.admin_run_sweep(bigint) from public, anon;
grant execute on function public.admin_suspects() to authenticated;
grant execute on function public.admin_create_sweep(uuid[], text, text, jsonb, int) to authenticated;
grant execute on function public.admin_sweeps() to authenticated;
grant execute on function public.admin_sweep_members(bigint) to authenticated;
grant execute on function public.admin_run_sweep(bigint) to authenticated;


-- #####################################################################################
-- ##### supabase/gift_member_fix.sql
-- #####################################################################################

-- 1.0.1：後台「送會員／通行證」、系統信件和禮包碼可以附島主月卡（memberDays）和豪華通行證（passes）。
-- 之前伺服器不認得這兩個欄位，寄信會失敗（bad_reward）。重複執行沒關係。
create or replace function public.admin_gift_reward_ok(r jsonb)
returns boolean language plpgsql immutable set search_path = public as $$
declare
  k text;
  v jsonb;
begin
  if r is null or jsonb_typeof(r) <> 'object' or r = '{}'::jsonb then return false; end if;
  for k, v in select * from jsonb_each(r) loop
    if k in ('coins', 'diamonds', 'flags', 'shopSaleHours') then
      if jsonb_typeof(v) <> 'number' or (v #>> '{}')::numeric <> trunc((v #>> '{}')::numeric) then return false; end if;
      if (v #>> '{}')::numeric < 0
         or (k = 'coins' and (v #>> '{}')::numeric > 10000000)
         or (k = 'diamonds' and (v #>> '{}')::numeric > 100000)
         or (k = 'flags' and (v #>> '{}')::numeric > 1000)
         or (k = 'shopSaleHours' and (v #>> '{}')::numeric > 720) then return false; end if;
    elsif k = 'coinMultiplier' then
      if jsonb_typeof(v) <> 'number' or (v #>> '{}')::numeric not between 1 and 10 then return false; end if;
    elsif k in ('memberDays', 'passes') then
      -- 1.0.0：島主月卡天數（1～365）、豪華通行證個月（1～12）。
      if jsonb_typeof(v) <> 'number' or (v #>> '{}')::numeric <> trunc((v #>> '{}')::numeric) then return false; end if;
      if (v #>> '{}')::numeric < 1
         or (k = 'memberDays' and (v #>> '{}')::numeric > 365)
         or (k = 'passes' and (v #>> '{}')::numeric > 12) then return false; end if;
    elsif k in ('items', 'buildings') then
      if jsonb_typeof(v) <> 'object' then return false; end if;
      if exists (select 1 from jsonb_each(v) e
                  where e.key !~ '^[A-Z0-9_]{1,40}$' or jsonb_typeof(e.value) <> 'number'
                     or (e.value #>> '{}')::numeric not between 1 and 999
                     or (e.value #>> '{}')::numeric <> trunc((e.value #>> '{}')::numeric)) then return false; end if;
    elsif k = 'raids' then
      -- 1.0.0：副本（App 的副本代號，小寫），每種 1～10 個，放進背包。
      if jsonb_typeof(v) <> 'object' then return false; end if;
      if exists (select 1 from jsonb_each(v) e
                  where e.key !~ '^[a-z][a-z_]{0,40}$' or jsonb_typeof(e.value) <> 'number'
                     or (e.value #>> '{}')::numeric not between 1 and 10
                     or (e.value #>> '{}')::numeric <> trunc((e.value #>> '{}')::numeric)) then return false; end if;
    else
      return false;
    end if;
  end loop;
  return true;
end;
$$;


-- #####################################################################################
-- ##### supabase/glory.sql
-- #####################################################################################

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


-- #####################################################################################
-- ##### supabase/google_only.sql
-- #####################################################################################

-- 孤島求生：帳號一定要用 Google 登入（1.0.0）
-- 在 Supabase SQL Editor 執行；可重複執行。
--
-- App 從 0.49.0 起只有 Google 登入，但伺服器只看「有沒有登入」。Supabase 的 Email／匿名登入
-- 只要還開著，任何人都能拿 App 裡公開的金鑰，用程式大量註冊帳號，拿去刷送禮鑽石、推薦碼獎勵、
-- 逃避停權。這份在資料庫這一層擋住：後台設定就算忘了關，也註冊不了非 Google 的帳號。
--
-- 分三段：
--   1. 擋新帳號：不是 Google 的註冊（Email、電話、匿名、其他）一律失敗。
--   2. 查舊帳號：列出現在不是用 Google 登入的帳號（只是查詢）。
--   3. 停用舊帳號：把第 2 段列出的帳號停權並登出。先看過第 2 段的結果再跑。
--
-- 管理員也一樣：管理網站本來就只能用 Google 登入。不是 Google 的管理員帳號只能用密碼直接打
-- Supabase 的 API，密碼被猜中就等於拿到管理權限，所以第 3 段也會把它停掉。
-- 之後在 Authentication → Users 用「Add user」手動建 Email 帳號也會失敗，這是預期的。

-- ---- 1. 擋新帳號 ----------------------------------------------------------------------------
-- 每種登入方式在 auth.identities 都有一筆（provider 是 google、email、phone…），和帳號在同一個
-- 交易裡建立，所以這裡拋錯，整個註冊就不會成立。
create or replace function public.require_google_identity()
returns trigger language plpgsql security definer set search_path = public as $$
begin
  if new.provider is distinct from 'google' then
    raise exception 'google_only: % sign-in is not allowed', new.provider using errcode = 'P0001';
  end if;
  return new;
end;
$$;
revoke all on function public.require_google_identity() from public, anon, authenticated;

drop trigger if exists require_google_identity on auth.identities;
create trigger require_google_identity before insert on auth.identities
  for each row execute function public.require_google_identity();

-- 匿名帳號沒有 identities，要在 auth.users 擋。
create or replace function public.require_not_anonymous()
returns trigger language plpgsql security definer set search_path = public as $$
begin
  if coalesce(new.is_anonymous, false) then
    raise exception 'google_only: anonymous sign-in is not allowed' using errcode = 'P0001';
  end if;
  return new;
end;
$$;
revoke all on function public.require_not_anonymous() from public, anon, authenticated;

drop trigger if exists require_not_anonymous on auth.users;
create trigger require_not_anonymous before insert or update of is_anonymous on auth.users
  for each row execute function public.require_not_anonymous();

-- ---- 2. 查舊帳號（只是查詢，不會改任何東西） ------------------------------------------------
-- 沒有 Google 身分的帳號。沒有任何一列就表示全部都是 Google，第 3 段可以不用跑。
select u.id, p.username, p.role, u.email,
       coalesce((select string_agg(i.provider, ',') from auth.identities i where i.user_id = u.id), '（無）') as 登入方式,
       u.created_at as 建立時間, u.last_sign_in_at as 最後登入, u.banned_until as 停權到
  from auth.users u
  left join public.profiles p on p.id = u.id
 where not exists (select 1 from auth.identities i where i.user_id = u.id and i.provider = 'google')
 order by u.created_at desc;

-- ---- 3. 停用舊帳號（看過第 2 段再跑） --------------------------------------------------------
-- 把上面那些帳號永久停權（Supabase 不再發新的登入憑證），並刪掉它們的登入工作階段，
-- 手上的憑證最多再用 1 小時就失效。第 2 段裡如果有 role = admin 的帳號，它也會被停掉
-- （請確認你自己的管理員帳號是 Google 的，第 2 段不會列出它）。
-- 存檔和資料都還在；要恢復某個帳號，把它的 banned_until 改回 null 就好：
--   update auth.users set banned_until = null where id = '…';
--
-- 要執行時，把下面兩段前面的「-- 」拿掉再按 Run。
--
-- update auth.users u set banned_until = 'infinity'
--  where not exists (select 1 from auth.identities i where i.user_id = u.id and i.provider = 'google');
--
-- delete from auth.sessions s
--  where s.user_id in (select u.id from auth.users u where u.banned_until = 'infinity');


-- #####################################################################################
-- ##### supabase/admin_no_limits.sql
-- #####################################################################################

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


-- #####################################################################################
-- ##### supabase/focus_tags.sql
-- #####################################################################################

-- 1.0.10：管理員的專注分類（只有 admin 的 App 會上傳），讓後台一鍵清掉「其他・測試」的專注。
-- 清掉的是伺服器上的：團隊專注（team_focus）、一起專注的時段（focus_sessions），
-- 以及「還在進行中」的副本傷害（扣回副本進度）。已經打完或過期的副本不動（獎勵已經算了）。
-- 可重複執行。

create table if not exists public.focus_tags (
  user_id     uuid not null references auth.users(id) on delete cascade,
  session_key text not null check (char_length(session_key) between 1 and 64),
  started_at  timestamptz not null,
  tag         text not null check (char_length(tag) between 1 and 40),
  at          timestamptz not null default now(),
  primary key (user_id, session_key)
);
alter table public.focus_tags enable row level security;
revoke all on public.focus_tags from anon, authenticated;

-- [{s: 開始時間 ms, t: "OTHER/測試"}]，最多 200 筆。不是管理員就什麼都不存。
create or replace function public.tag_focus_sessions(p_sessions jsonb)
returns integer language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  x jsonb;
  n int := 0;
begin
  if me is null then raise exception 'not_signed_in'; end if;
  if not exists (select 1 from public.profiles where id = me and role = 'admin') then return 0; end if;
  if p_sessions is null or jsonb_typeof(p_sessions) <> 'array' or jsonb_array_length(p_sessions) > 200 then
    raise exception 'bad_sessions';
  end if;
  for x in select * from jsonb_array_elements(p_sessions) loop
    continue when jsonb_typeof(x->'s') <> 'number' or jsonb_typeof(x->'t') <> 'string';
    continue when char_length(x->>'t') not between 1 and 40;
    insert into public.focus_tags (user_id, session_key, started_at, tag)
    values (me, 's' || ((x->>'s')::numeric::bigint)::text, to_timestamp((x->>'s')::numeric / 1000), x->>'t')
    on conflict (user_id, session_key) do update set tag = excluded.tag, at = now();
    n := n + 1;
  end loop;
  delete from public.focus_tags where user_id = me and started_at < now() - interval '60 days';
  return n;
end;
$$;
revoke all on function public.tag_focus_sessions(jsonb) from public, anon;
grant execute on function public.tag_focus_sessions(jsonb) to authenticated;

-- 後台：所有管理員標成 p_tag（預設「其他・測試」）的專注。p_run = false 只看數量，true 才刪。
create or replace function public.admin_purge_test_focus(p_run boolean default false, p_tag text default 'OTHER/測試')
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  k record;
  h record;
  n_sessions int := 0;
  n_team int := 0;
  n_raid int := 0;
  n_raid_min int := 0;
  n_minutes int := 0;
begin
  if not public.is_admin() then raise exception 'not_admin'; end if;
  for k in
    select t.user_id, t.session_key, t.started_at from public.focus_tags t
      join public.profiles p on p.id = t.user_id and p.role = 'admin'
     where t.tag = p_tag or t.tag = 'MINE:' || p_tag
  loop
    n_sessions := n_sessions + 1;
    n_minutes := n_minutes + coalesce((select max(f.minutes) from public.team_focus f
                                        where f.user_id = k.user_id and f.session_key = k.session_key), 0);
    n_team := n_team + (select count(*) from public.team_focus f where f.user_id = k.user_id and f.session_key = k.session_key);
    for h in
      select x.raid_id, x.minutes from public.team_raid_hits x
        join public.team_raids r on r.id = x.raid_id and r.won_at is null and r.ends_at > now()
       where x.user_id = k.user_id and x.session_key = k.session_key
    loop
      n_raid := n_raid + 1;
      n_raid_min := n_raid_min + h.minutes;
      if p_run then
        update public.team_raids set done = greatest(0, done - h.minutes) where id = h.raid_id;
        delete from public.team_raid_hits where user_id = k.user_id and session_key = k.session_key and raid_id = h.raid_id;
      end if;
    end loop;
    if p_run then
      delete from public.team_focus where user_id = k.user_id and session_key = k.session_key;
      delete from public.focus_sessions where user_id = k.user_id and started_at = k.started_at;
      delete from public.focus_tags where user_id = k.user_id and session_key = k.session_key;
    end if;
  end loop;
  return jsonb_build_object('sessions', n_sessions, 'minutes', n_minutes, 'team_rows', n_team,
                            'raid_hits', n_raid, 'raid_minutes', n_raid_min, 'done', p_run);
end;
$$;
revoke all on function public.admin_purge_test_focus(boolean, text) from public, anon;
grant execute on function public.admin_purge_test_focus(boolean, text) to authenticated;


-- #####################################################################################
-- ##### supabase/raid_join.sql
-- #####################################################################################

-- 1.0.11：團隊副本要隊員按「加入」才算參加。
-- * 提供副本的人自動加入。其他隊員在副本卡片按「加入」或「不參加」；不參加的之後還可以改成加入。
-- * 只有加入的人，專注才會打這個副本（專注要在加入之後才結束），打贏也只有他們有獎勵（獎勵本來就照出力算）。
-- * 血量照「加入的人數」算（至少 2 人）：開始時算一次，開始後每多一個人加入就再加一人份的血量和怒氣。
-- * 已經在進行中的副本：提供的人和已經打過的人自動算加入，其他人要按加入。
-- 需要 teams.sql、multi_team.sql、raid_balance.sql 之後執行。可重複執行。

create table if not exists public.team_raid_joins (
  raid_id bigint not null references public.team_raids(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  status  text not null check (status in ('in', 'out')),
  at      timestamptz not null default now(),
  primary key (raid_id, user_id)
);
create index if not exists team_raid_joins_user on public.team_raid_joins (user_id);
alter table public.team_raid_joins enable row level security;
revoke all on public.team_raid_joins from anon, authenticated;

-- 副本還沒結束的：提供的人、已經打過的人算加入（只在第一次執行時有作用）。
insert into public.team_raid_joins (raid_id, user_id, status, at)
select r.id, r.started_by, 'in', r.created_at from public.team_raids r
 where r.started_by is not null and r.won_at is null and (r.ends_at is null or r.ends_at > now())
on conflict do nothing;
insert into public.team_raid_joins (raid_id, user_id, status, at)
select distinct h.raid_id, h.user_id, 'in', r.created_at from public.team_raid_hits h
  join public.team_raids r on r.id = h.raid_id
 where r.won_at is null and (r.ends_at is null or r.ends_at > now())
on conflict (raid_id, user_id) do update set status = 'in', at = least(public.team_raid_joins.at, excluded.at);

-- 提供副本的人自動加入。
create or replace function public.team_raid_owner_joins()
returns trigger language plpgsql security definer set search_path = public as $$
begin
  if new.started_by is not null then
    insert into public.team_raid_joins (raid_id, user_id, status, at) values (new.id, new.started_by, 'in', new.created_at)
    on conflict (raid_id, user_id) do update set status = 'in';
  end if;
  return new;
end;
$$;
drop trigger if exists team_raid_owner_joins on public.team_raids;
create trigger team_raid_owner_joins after insert on public.team_raids
  for each row execute function public.team_raid_owner_joins();

-- 加入的時間（沒加入：null）。
create or replace function public.raid_joined_at(p_raid bigint, p_user uuid)
returns timestamptz language sql stable security definer set search_path = public as $$
  select j.at from public.team_raid_joins j where j.raid_id = p_raid and j.user_id = p_user and j.status = 'in';
$$;
revoke all on function public.raid_joined_at(bigint, uuid) from public, anon, authenticated;

create or replace function public.raid_joined_count(p_raid bigint)
returns integer language sql stable security definer set search_path = public as $$
  select count(*)::int from public.team_raid_joins j
    join public.team_raids r on r.id = j.raid_id
    join public.team_members m on m.team_id = r.team_id and m.user_id = j.user_id
   where j.raid_id = p_raid and j.status = 'in';
$$;
revoke all on function public.raid_joined_count(bigint) from public, anon, authenticated;

-- 隊員按「加入」（p_in = true）或「不參加」。加入後不能退出。回傳目前的團隊。
create or replace function public.join_team_raid(p_raid bigint, p_in boolean)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  r public.team_raids;
  s record;
  was text;
  n int;
begin
  if me is null then raise exception 'not_signed_in'; end if;
  perform public.study_room_guard(me);
  select * into r from public.team_raids where id = p_raid for update;
  if r.id is null or not exists (select 1 from public.team_members m where m.team_id = r.team_id and m.user_id = me) then
    raise exception 'no_raid';
  end if;
  if r.won_at is not null or (r.ends_at is not null and r.ends_at <= now()) then raise exception 'raid_over'; end if;
  select status into was from public.team_raid_joins where raid_id = r.id and user_id = me;
  if was = 'in' then
    if p_in then return public.my_team(); end if;
    raise exception 'raid_joined';
  end if;
  if not p_in then
    insert into public.team_raid_joins (raid_id, user_id, status) values (r.id, me, 'out')
    on conflict (raid_id, user_id) do update set status = 'out', at = now();
    return public.my_team();
  end if;
  insert into public.team_raid_joins (raid_id, user_id, status) values (r.id, me, 'in')
  on conflict (raid_id, user_id) do update set status = 'in', at = now();
  -- Joined after the start: one more person's HP and rage (the first 2 are in the base).
  if r.started_at is not null then
    n := public.raid_joined_count(r.id);
    if n > 2 then
      select * into s from public.raid_spec(r.kind);
      update public.team_raids set hp = hp + s.per_member, rage_max = rage_max + s.rage_per_member where id = r.id;
    end if;
  end if;
  return public.my_team();
end;
$$;
revoke all on function public.join_team_raid(bigint, boolean) from public, anon;
grant execute on function public.join_team_raid(bigint, boolean) to authenticated;

-- 開始：血量照加入的人數；今天已經完成的專注只算加入的人、在加入之後結束的。
create or replace function public.begin_team_raid()
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  tid bigint := public.current_team(auth.uid());
  r public.team_raids;
  s record;
  n int;
  f record;
begin
  perform public.study_room_guard(me);
  if tid is null then raise exception 'not_in_team'; end if;
  select * into r from public.team_raids where team_id = tid and started_at is null order by created_at desc limit 1 for update;
  if r.id is null then raise exception 'no_raid'; end if;
  if r.started_by is distinct from me then raise exception 'not_raid_owner'; end if;
  perform public.team_guard(tid);
  select * into s from public.raid_spec(r.kind);
  n := public.raid_joined_count(r.id);
  update public.team_raids
     set hp = s.per_member * greatest(n, 2), rage_max = s.rage_per_member * greatest(n, 2),
         started_at = now(),
         -- 群島月卡: a day longer.
         ends_at = now() + make_interval(hours => s.hours + case when public.team_has_card(tid) then 24 else 0 end)
   where id = r.id;
  for f in select x.user_id, x.session_key, x.minutes, x.pct from public.team_focus x
             join public.team_raid_joins j on j.raid_id = r.id and j.user_id = x.user_id and j.status = 'in'
            where x.team_id = tid and x.started_at + make_interval(mins => x.minutes) >= public.raid_day_start()
              and x.started_at + make_interval(mins => x.minutes) >= j.at
              and not exists (select 1 from public.team_raid_hits h
                               where h.user_id = x.user_id and h.session_key = x.session_key and h.raid_id = r.id)
            order by x.started_at loop
    perform public.raid_apply_hit(r.id, f.user_id, f.session_key, public.raid_damage(f.minutes, f.pct));
  end loop;
  return public.my_team();
end;
$$;

-- 一次專注打團隊的副本：沒加入的不打（回傳 joined = false），加入前就結束的專注不算傷害。
create or replace function public.report_raid_focus_team(p_me uuid, p_team bigint, p_key text, p_started_ms bigint, p_minutes integer, p_pct integer)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  r public.team_raids;
  st timestamptz;
  en timestamptz;
  dmg int;
  before int;
  joined timestamptz;
begin
  if exists (select 1 from public.teams where id = p_team and suspended_at is not null) then return null; end if;
  if p_started_ms is not null and coalesce(p_minutes, 0) > 0 then
    st := to_timestamp(p_started_ms / 1000.0);
    if st + make_interval(mins => least(p_minutes, 240)) between now() - interval '1 day' and now() + interval '5 minutes' then
      insert into public.team_focus (user_id, session_key, team_id, minutes, started_at, pct)
      values (p_me, p_key, p_team, least(p_minutes, 240), st, p_pct) on conflict do nothing;
    end if;
  end if;
  select * into r from public.team_raids where team_id = p_team and started_at is not null and won_at is null and ends_at > now()
   order by started_at desc limit 1 for update;
  if r.id is null then return null; end if;
  perform public.raid_tick(r.id);
  joined := public.raid_joined_at(r.id, p_me);
  if joined is null then
    return jsonb_build_object('credited', 0, 'hp', r.hp, 'done', least(r.done, r.hp), 'won', false, 'rage', r.rage, 'rage_max', r.rage_max,
                              'pct', p_pct, 'joined', false);
  end if;
  if exists (select 1 from public.team_raid_hits where user_id = p_me and session_key = p_key and raid_id = r.id) then
    return jsonb_build_object('credited', 0, 'hp', r.hp, 'done', least(r.done, r.hp), 'won', false, 'rage', r.rage, 'rage_max', r.rage_max, 'pct', p_pct);
  end if;
  st := to_timestamp(coalesce(p_started_ms, 0) / 1000.0);
  en := st + make_interval(mins => least(greatest(coalesce(p_minutes, 0), 0), 240));
  if en > now() + interval '5 minutes' or en < now() - interval '1 day' or en < least(r.started_at, public.raid_day_start()) or en < joined then
    dmg := 0;
  else
    dmg := public.raid_damage(p_minutes, p_pct);
  end if;
  before := r.done;
  r := public.raid_apply_hit(r.id, p_me, p_key, dmg);
  return jsonb_build_object('credited', r.done - before, 'hp', r.hp, 'done', least(r.done, r.hp), 'won', r.won_at is not null,
                            'rage', r.rage, 'rage_max', r.rage_max, 'pct', p_pct);
end;
$$;

-- 副本資料多了 joined（我加入了沒）、declined（我按了不參加）、joined_n（加入的人數）。
create or replace function public.raid_json(r team_raids, p_me uuid)
returns jsonb language sql stable security definer set search_path = public as $$
  select jsonb_build_object(
    'id', r.id,
    'kind', r.kind,
    'state', case when r.started_at is null then 'ready' when r.won_at is not null then 'won'
                  when r.ends_at <= now() then 'lost' else 'running' end,
    'hp', r.hp,
    'done', least(r.done, r.hp),
    'created', (extract(epoch from r.created_at) * 1000)::bigint,
    'started', (extract(epoch from r.started_at) * 1000)::bigint,
    'ends', (extract(epoch from r.ends_at) * 1000)::bigint,
    'won', r.won_at is not null,
    'over', r.won_at is not null or r.ends_at <= now(),
    'need', public.raid_full_need(r.hp),
    'mine', coalesce((select sum(h.minutes)::int from public.team_raid_hits h where h.raid_id = r.id and h.user_id = p_me), 0),
    'by', coalesce(public.player_name(r.started_by), '島民'),
    'by_me', r.started_by is not distinct from p_me,
    'paid', r.paid,
    'member', r.member,
    'rage', r.rage,
    'rage_max', r.rage_max,
    'joined', exists (select 1 from public.team_raid_joins j where j.raid_id = r.id and j.user_id = p_me and j.status = 'in'),
    'declined', exists (select 1 from public.team_raid_joins j where j.raid_id = r.id and j.user_id = p_me and j.status = 'out'),
    'joined_n', public.raid_joined_count(r.id),
    'events', coalesce((
      select jsonb_agg(jsonb_build_object('id', e.id, 'kind', e.kind, 'at', (extract(epoch from e.at) * 1000)::bigint) order by e.at, e.id)
        from (select * from public.team_raid_events e
               where e.raid_id = r.id
                 and e.at >= coalesce((select m.joined_at from public.team_members m where m.user_id = p_me and m.team_id = r.team_id), '-infinity'::timestamptz)
               order by e.at desc, e.id desc limit 100) e
    ), '[]'::jsonb)
  );
$$;


-- #####################################################################################
-- ##### supabase/team_close_raids.sql
-- #####################################################################################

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
