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
