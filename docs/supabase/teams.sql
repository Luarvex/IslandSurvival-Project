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
