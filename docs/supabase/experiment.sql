-- 實驗版（exp-version 分支，1.0.90 起）：代碼加入、自動分組、專注紀錄、匯出。
-- 三組：A 純計時；B、C 有遊戲和「寶庫」：B 從 0 開始，每晚加；C 從 10080 開始，每晚扣。
-- 每天最多算 90 分鐘完成的專注，每分鐘 8 鑽石，所以專注一樣久，B 和 C 最後的鑽石一定相同。
-- 代碼本身不在這裡（不進 repo），由另一份只在本機的 SQL 匯入 public.exp_codes。
-- 可重複執行；不碰正式版的任何資料表。

-- 每個人各算各的時間（1.2.0 起）：送出前測問卷＝開始實驗。第 1～7 天全部純計時（基準週），
-- 第 8～21 天分組（實驗期），之後 App 自動跳出後測問卷。
-- 1.2.3 起一天是台灣時間 0 點到 24 點，送出前測那天算第 1 天。App 的 Exp.treatMs、endMs 是同樣的算法。

create table if not exists public.exp_codes (
  code     text primary key check (code ~ '^[0-9]{6}$'),
  no       int not null unique,          -- 參加者編號（匯出用這個，不用代碼）
  test_grp text check (test_grp in ('A','B','C'))  -- 測試代碼：固定組別、可重複使用、不列入分組與匯出
);

create table if not exists public.exp_people (
  id           bigint generated always as identity primary key,
  no           int not null references public.exp_codes(no),
  device       bytea,            -- 手機隨機識別碼的 SHA-256；不登入帳號，也不存信箱。空的 = 已解除綁定
  grp          text not null check (grp in ('A','B','C')),
  test         boolean not null default false,
  joined_at    timestamptz not null default now(),
  withdrawn_at timestamptz
);
create unique index if not exists exp_people_device on public.exp_people(device);
create unique index if not exists exp_people_no on public.exp_people(no) where not test;

create table if not exists public.exp_sessions (
  person      bigint not null references public.exp_people(id) on delete cascade,
  started_at  timestamptz not null,
  ended_at    timestamptz,
  target_min  int not null check (target_min between 1 and 600),
  active_sec  int not null check (active_sec between 0 and 36000),
  status      text not null check (status in ('COMPLETED','UNVERIFIED','ABANDONED','EMERGENCY')),
  sealed_n    int not null default 0,   -- 封印了幾個 App（不存是哪些）
  blocked_n   int not null default 0,   -- 被封印畫面擋下幾次
  used_n      int not null default 0,   -- 偵測到使用封印 App 幾次
  used_forced boolean not null default false, -- 在封印畫面選「一定要使用」而失敗
  pauses      int not null default 0,
  rating      int check (rating between 1 and 5), -- 結束後自評專心程度
  ui          text not null check (ui in ('A','B','C')), -- 當時手機實際顯示的畫面
  app_version text,
  received_at timestamptz not null default now(),
  primary key (person, started_at)
);

-- 前後測問卷，每人每種一份。answers 的 key 是題目代號（App 的 domain/ExpSurvey.kt）。
create table if not exists public.exp_answers (
  person      bigint not null references public.exp_people(id) on delete cascade,
  kind        text not null check (kind in ('PRE','POST')),
  answered_at timestamptz not null,
  answers     jsonb not null,
  primary key (person, kind)
);

-- 謝禮的禮包碼（只有一列）：預設沒有；有設定的話，填完後測才告訴手機。在管理後台「科展專區」改；獎勵內容在後台「禮包碼」建立同一個碼。
create table if not exists public.exp_settings (
  id   int primary key default 1 check (id = 1),
  gift text check (gift ~ '^[A-Za-z0-9_-]{4,32}$')
);
insert into public.exp_settings (id, gift) values (1, null) on conflict do nothing;
update public.exp_settings set gift = null where gift = 'tksexp666';  -- 1.2.1 以前的佔位碼，已經不送
-- 新加入的人分到哪幾組：ABC 或只有 AB（人數不夠時）。在管理後台「科展專區」改，有人加入後就不能改。
alter table public.exp_settings add column if not exists groups text not null default 'ABC' check (groups in ('ABC','AB'));

-- 1.2.8：全部結束後，App 會顯示完整的實驗說明和抽獎結果。reveal_on＝實驗截止日（那天 0 點起所有人都看到，做到一半也一樣），reveal_now＝提早公布給做完的人，prize_note＝中獎的人看到的領獎說明。
alter table public.exp_settings add column if not exists reveal_on date not null default '2027-03-15';
alter table public.exp_settings add column if not exists reveal_now boolean not null default false;
alter table public.exp_settings add column if not exists prize_note text check (length(prize_note) <= 200);
-- 中獎的人（一人最多一個獎），在管理後台抽。刪除參加者的資料時一起刪掉。
create table if not exists public.exp_winners (
  person bigint primary key references public.exp_people(id) on delete cascade,
  place int not null,
  drawn_at timestamptz not null default now()
);
alter table public.exp_winners enable row level security;
revoke all on public.exp_winners from anon, authenticated;

-- 第幾天和分界。p_pre＝送出前測的時間。
create or replace function public.exp_day(p_at timestamptz)
returns date language sql immutable set search_path = public as $$ select (p_at at time zone 'Asia/Taipei')::date $$;
create or replace function public.exp_treat_at(p_pre timestamptz)
returns timestamptz language sql immutable set search_path = public as $$ select (public.exp_day(p_pre) + 7)::timestamp at time zone 'Asia/Taipei' $$;
create or replace function public.exp_end_at(p_pre timestamptz)
returns timestamptz language sql immutable set search_path = public as $$ select (public.exp_day(p_pre) + 21)::timestamp at time zone 'Asia/Taipei' $$;
revoke all on function public.exp_day(timestamptz), public.exp_treat_at(timestamptz), public.exp_end_at(timestamptz) from public, anon, authenticated;

create table if not exists public.exp_tries (
  device bytea not null,
  at     timestamptz not null default now()
);
create index if not exists exp_tries_at on public.exp_tries(at);

-- 1.0.92：整場都開著使用情況存取權、封印守護嗎？沒開的話「擋下 0 次」不代表很專心。空的 = 舊版 App，不知道。
alter table public.exp_sessions add column if not exists usage_ok boolean;
alter table public.exp_sessions add column if not exists guard_ok boolean;

alter table public.exp_codes    enable row level security;
alter table public.exp_people   enable row level security;
alter table public.exp_sessions enable row level security;
alter table public.exp_tries    enable row level security;
alter table public.exp_answers  enable row level security;
alter table public.exp_settings enable row level security;
revoke all on public.exp_codes, public.exp_people, public.exp_sessions, public.exp_tries, public.exp_answers, public.exp_settings from anon, authenticated;

-- 手機識別碼 → 存在伺服器上的雜湊。太短的不收（App 產生的是 64 個十六進位字）。
create or replace function public.exp_device(p_device text)
returns bytea language plpgsql immutable set search_path = public as $$
begin
  if p_device is null or p_device !~ '^[0-9a-f]{64}$' then raise exception 'exp_bad_device'; end if;
  return sha256(convert_to(p_device, 'UTF8'));
end;
$$;
revoke all on function public.exp_device(text) from public, anon, authenticated;

-- 過了截止日嗎（台灣時間 0 點起）。
create or replace function public.exp_over()
returns boolean language sql stable security definer set search_path = public as $$
  select public.exp_day(now()) >= s.reveal_on from public.exp_settings s where s.id = 1
$$;
revoke all on function public.exp_over() from public, anon, authenticated;

-- 可以公布了嗎：過了截止日、後台按了公布，或開始實驗的人全部填完後測（退出的不算）。
create or replace function public.exp_revealed()
returns boolean language sql stable security definer set search_path = public as $$
  select public.exp_over() or s.reveal_now
      or (exists (select 1 from public.exp_answers a join public.exp_people e on e.id = a.person where a.kind = 'POST' and not e.test and e.withdrawn_at is null)
          and not exists (select 1 from public.exp_answers a join public.exp_people e on e.id = a.person
                           where a.kind = 'PRE' and not e.test and e.withdrawn_at is null
                             and not exists (select 1 from public.exp_answers b where b.person = e.id and b.kind = 'POST')))
    from public.exp_settings s where s.id = 1
$$;
revoke all on function public.exp_revealed() from public, anon, authenticated;

-- 公布後給這個人看的內容：他的組別、換算鑽石和抽獎券（算法跟 exp_export_people 一樣）、有沒有中獎。
create or replace function public.exp_debrief(p_person bigint)
returns jsonb language sql stable security definer set search_path = public as $$
  select jsonb_build_object(
           'group', e.grp, 'groups', st.groups, 'gems', g.gems, 'tickets', case when post.person is null then 0 else 1 + g.gems / 1000 end,
           'drawn', exists (select 1 from public.exp_winners),
           'won', w.person is not null,
           'note', case when w.person is not null then st.prize_note end)
    from public.exp_people e
    join public.exp_settings st on st.id = 1
    left join public.exp_answers pre on pre.person = e.id and pre.kind = 'PRE'
    left join public.exp_answers post on post.person = e.id and post.kind = 'POST'
    left join public.exp_winners w on w.person = e.id
    cross join lateral (select coalesce(sum(least(x.m, 90) * 8), 0)::int as gems from (
        select sum(s.target_min) as m from public.exp_sessions s
         where s.person = e.id and s.status in ('COMPLETED','UNVERIFIED')
           and s.started_at >= public.exp_treat_at(pre.answered_at) and s.started_at < public.exp_end_at(pre.answered_at)
         group by public.exp_day(s.started_at)) x) g
   where e.id = p_person
$$;
revoke all on function public.exp_debrief(bigint) from public, anon, authenticated;

-- 這支手機的狀態。分組開始前不告訴手機是哪一組。
create or replace function public.exp_state(p_device text)
returns jsonb language plpgsql stable security definer set search_path = public as $$
declare
  me bytea := public.exp_device(p_device);
  p public.exp_people;
  t timestamptz;
  post boolean;
begin
  select * into p from public.exp_people where device = me;
  if not found then return jsonb_build_object('joined', false); end if;
  select a.answered_at into t from public.exp_answers a where a.person = p.id and a.kind = 'PRE';
  post := exists (select 1 from public.exp_answers a where a.person = p.id and a.kind = 'POST');
  return jsonb_build_object(
    'joined', true, 'no', p.no, 'test', p.test, 'withdrawn', p.withdrawn_at is not null,
    'pre_done', t is not null,
    'post_done', post,
    'gift', case when post or p.test then (select g.gift from public.exp_settings g where g.id = 1) end,
    -- 說明：填完後測或已退出的人，公布後就有；過了截止日，不管做到哪裡都有。
    'reveal_ms', case when p.withdrawn_at is null and not p.test then (select floor(extract(epoch from g.reveal_on::timestamp at time zone 'Asia/Taipei') * 1000)::bigint from public.exp_settings g where g.id = 1) end,
    'debrief', case when not p.test and (public.exp_over() or (post or p.withdrawn_at is not null) and public.exp_revealed()) then public.exp_debrief(p.id) end,
    'group', case when p.test or now() >= public.exp_treat_at(t) then p.grp end,
    -- 實驗期每天完成的分鐘（key＝1970-01-01 起第幾天）：換手機、重裝後，寶庫才算得回來。
    'focus', case when p.test then '{}'::jsonb else coalesce((select jsonb_object_agg(x.d, x.m) from (
        select public.exp_day(s.started_at) - date '1970-01-01' as d, sum(s.target_min) as m from public.exp_sessions s
         where s.person = p.id and s.status in ('COMPLETED','UNVERIFIED') and s.started_at >= public.exp_treat_at(t) and s.started_at < public.exp_end_at(t)
         group by 1) x), '{}'::jsonb) end,
    'start_ms', floor(extract(epoch from t) * 1000)::bigint);
end;
$$;

-- 用代碼加入。自動分到目前人數最少的組，同分就隨機。
-- 結果用 error 欄位回傳：錯誤用 raise 的話，試錯次數的紀錄會一起被取消。
create or replace function public.exp_join(p_device text, p_code text)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me bytea := public.exp_device(p_device);
  k public.exp_codes;
  mine public.exp_people;
  g text;
begin
  -- 一次只處理一個人，兩個人同時加入也不會分到同一個空位。
  perform pg_advisory_xact_lock(hashtext('exp_join'));
  select * into mine from public.exp_people where device = me;
  if found and not mine.test then return public.exp_state(p_device); end if;
  -- 猜代碼：同一支手機一小時錯 10 次、所有人合計一小時錯 60 次就先停。只記錯的。
  delete from public.exp_tries where at < now() - interval '1 hour';
  if (select count(*) from public.exp_tries where device = me) >= 10 or (select count(*) from public.exp_tries) >= 60 then
    return jsonb_build_object('error', 'exp_too_many_tries');
  end if;
  select * into k from public.exp_codes where code = p_code;
  if not found then
    insert into public.exp_tries (device) values (me);
    return jsonb_build_object('error', 'exp_bad_code');
  end if;
  if k.test_grp is null then
    -- 換手機或重裝：實驗人員解除綁定（exp_release）後，用原本的代碼接回原本的組。
    update public.exp_people set device = me where no = k.no and not test and device is null and mine.id is null;
    if found then return public.exp_state(p_device); end if;
    if exists (select 1 from public.exp_people where no = k.no and not test) then
      return jsonb_build_object('error', 'exp_code_used');
    end if;
  end if;
  if mine.id is not null then delete from public.exp_people where id = mine.id; end if; -- 測試者換代碼
  if k.test_grp is not null then
    g := k.test_grp;
  else
    select x.grp into g
      from (values ('A'),('B'),('C')) as x(grp)
      left join public.exp_people e on e.grp = x.grp and not e.test
     where position(x.grp in (select st.groups from public.exp_settings st where st.id = 1)) > 0
     group by x.grp
     order by count(e.id), random()
     limit 1;
  end if;
  insert into public.exp_people (no, device, grp, test) values (k.no, me, g, k.test_grp is not null);
  return public.exp_state(p_device);
end;
$$;

-- 上傳專注紀錄（一次最多 200 筆）。同一場再傳一次只會更新自評。回傳收到幾筆。
create or replace function public.exp_log(p_device text, p_sessions jsonb)
returns integer language plpgsql security definer set search_path = public as $$
declare
  me bytea := public.exp_device(p_device);
  p public.exp_people;
  x jsonb;
  n int := 0;
begin
  select * into p from public.exp_people where device = me;
  if not found then raise exception 'exp_not_joined'; end if;
  if p_sessions is null or jsonb_typeof(p_sessions) <> 'array' or jsonb_array_length(p_sessions) > 200 then
    raise exception 'bad_sessions';
  end if;
  for x in select * from jsonb_array_elements(p_sessions) loop
    n := n + 1;
    -- 退出後的專注不收。
    continue when p.withdrawn_at is not null and to_timestamp((x->>'s')::numeric / 1000) >= p.withdrawn_at;
    insert into public.exp_sessions (person, started_at, ended_at, target_min, active_sec, status, sealed_n, blocked_n, used_n, used_forced, pauses, rating, ui, app_version, usage_ok, guard_ok)
    values (p.id, to_timestamp((x->>'s')::numeric / 1000), to_timestamp((x->>'e')::numeric / 1000),
            (x->>'target')::int, (x->>'active')::int, x->>'status', coalesce((x->>'sealed')::int, 0), coalesce((x->>'blocked')::int, 0),
            coalesce((x->>'used')::int, 0), coalesce((x->>'forced')::boolean, false), coalesce((x->>'pauses')::int, 0),
            (x->>'rating')::int, x->>'ui', left(x->>'v', 20),
            (x->>'usage')::boolean, (x->>'guard')::boolean)
    on conflict (person, started_at) do update set rating = coalesce(excluded.rating, public.exp_sessions.rating);
  end loop;
  return n;
end;
$$;

-- 問卷答案。已經有一份就保留第一份（網路不穩重送、重裝都不會蓋掉）。
-- 前測的時間就是這個人的開始時間：手機時鐘不準也不會早於加入、晚於現在。
create or replace function public.exp_answer(p_device text, p_kind text, p_answers jsonb, p_at bigint)
returns void language plpgsql security definer set search_path = public as $$
declare
  me bytea := public.exp_device(p_device);
  p public.exp_people;
begin
  select * into p from public.exp_people where device = me;
  if not found then raise exception 'exp_not_joined'; end if;
  if p.withdrawn_at is not null then return; end if;
  if p_answers is null or jsonb_typeof(p_answers) <> 'object' or length(p_answers::text) > 10000 then raise exception 'bad_answers'; end if;
  insert into public.exp_answers (person, kind, answered_at, answers)
  values (p.id, p_kind, greatest(p.joined_at, least(to_timestamp(p_at / 1000.0), now())), p_answers)
  on conflict (person, kind) do nothing;
end;
$$;

-- 退出實驗。已經收到的資料要不要刪，由實驗人員問過本人後用 exp_delete_person 處理。
create or replace function public.exp_leave(p_device text)
returns jsonb language plpgsql security definer set search_path = public as $$
begin
  update public.exp_people set withdrawn_at = now() where device = public.exp_device(p_device) and withdrawn_at is null;
  return public.exp_state(p_device);
end;
$$;

-- App 不登入，所以開放給 anon；沒有手機的 64 字識別碼就讀不到也改不了任何人的資料。
revoke all on function public.exp_state(text), public.exp_join(text, text), public.exp_log(text, jsonb), public.exp_leave(text), public.exp_answer(text, text, jsonb, bigint) from public;
grant execute on function public.exp_state(text), public.exp_join(text, text), public.exp_log(text, jsonb), public.exp_leave(text), public.exp_answer(text, text, jsonb, bigint) to anon, authenticated;

-- ---------------------------------------------------------------------------------------
-- 實驗人員在 SQL Editor 用（App 和網站都讀不到）
-- ---------------------------------------------------------------------------------------

-- 每一場專注，一列一場；只有編號，沒有姓名、信箱、代碼。
create or replace view public.exp_export_sessions with (security_invoker = true) as
select e.no as 編號, e.grp as 組別,
       case when s.started_at >= public.exp_end_at(a.answered_at) then '結束後'
            when s.started_at >= public.exp_treat_at(a.answered_at) then '實驗期' else '基準週' end as 階段,
       s.ui as 實際畫面,
       to_char(s.started_at at time zone 'Asia/Taipei', 'YYYY-MM-DD HH24:MI') as 開始時間,
       s.target_min as 目標分鐘, round(s.active_sec / 60.0, 1) as 專注分鐘,
       (s.status in ('COMPLETED','UNVERIFIED'))::int as 完成,
       s.status as 結果, s.sealed_n as 封印App數, s.blocked_n as 擋下次數, s.used_n as 偷用次數, s.used_forced::int as 選擇使用而失敗,
       s.pauses as 暫停次數, s.rating as 自評專心, s.app_version as 版本,
       s.usage_ok::int as 使用情況權限有開, s.guard_ok::int as 封印守護有開
  from public.exp_sessions s
  join public.exp_people e on e.id = s.person and not e.test
  left join public.exp_answers a on a.person = e.id and a.kind = 'PRE'
 order by e.no, s.started_at;

-- 每人每天一列（第 1～21 天，還沒到的那幾天不列）：畫每天的曲線、比較第 2 週和第 3 週用這個。沒專注的那天是 0。
-- 專注分鐘＝所有場次實際專注的時間；完成分鐘＝有完成的場次設定的時間（寶庫只算這個，一天最多算 90）。
-- 寶庫鑽石＝那天結算後的金額，A 組是空的。退出之後的日子不列。
drop view if exists public.exp_export_people;  -- 1.2.5：欄位改名，要先拿掉再建
drop view if exists public.exp_export_days;
create view public.exp_export_days with (security_invoker = true) as
select d.no as 編號, d.grp as 組別, d.k as 第幾天, to_char(d.dt, 'YYYY-MM-DD') as 日期,
       case when d.k <= 7 then '基準週' when d.k <= 14 then '第2週' else '第3週' end as 階段,
       d.n as 場數, d.done as 完成場數, d.done_min as 完成分鐘, d.act_min as 專注分鐘,
       case when d.k > 7 and d.grp in ('B','C') then
         (sum(case when d.k > 7 then least(d.done_min, 90) * 8 - case when d.grp = 'C' then 720 else 0 end else 0 end)
            over (partition by d.no order by d.k) + case when d.grp = 'C' then 10080 else 0 end)::int end as 寶庫鑽石
  from (select e.no, e.grp, g.k, public.exp_day(a.answered_at) + g.k - 1 as dt, count(s.person)::int as n,
               (count(s.person) filter (where s.status in ('COMPLETED','UNVERIFIED')))::int as done,
               coalesce(sum(s.target_min) filter (where s.status in ('COMPLETED','UNVERIFIED')), 0)::int as done_min,
               coalesce(round(sum(s.active_sec) / 60.0, 1), 0) as act_min
          from public.exp_people e
          join public.exp_answers a on a.person = e.id and a.kind = 'PRE'
          cross join generate_series(1, 21) as g(k)
          left join public.exp_sessions s on s.person = e.id and public.exp_day(s.started_at) = public.exp_day(a.answered_at) + g.k - 1
         where not e.test and public.exp_day(a.answered_at) + g.k - 1 <= public.exp_day(least(now(), e.withdrawn_at))
         group by e.id, e.no, e.grp, g.k, a.answered_at) d
 order by d.no, d.k;

-- 每個人一列：基準週和實驗期的場數、完成率、分鐘。沒有專注過的人也會列出來。
drop view if exists public.exp_export_people;
create view public.exp_export_people with (security_invoker = true) as
with s as (
  select x.*, x.started_at >= public.exp_treat_at(a.answered_at) as treat
    from public.exp_sessions x join public.exp_answers a on a.person = x.person and a.kind = 'PRE'
   where x.started_at < public.exp_end_at(a.answered_at)
), k as materialized (  -- 每天的資料只算一次；每個人各查一次的話，180 人會慢到逾時
  select d.*, d.日期 < to_char(public.exp_day(now()), 'YYYY-MM-DD') as ended from public.exp_export_days d
), d as (
  select 編號,
         round(avg(專注分鐘) filter (where ended and 第幾天 between 2 and 7), 1) as base_min,
         round(avg(專注分鐘) filter (where ended and 階段 = '第2週'), 1) as w2_min,
         round(avg(專注分鐘) filter (where ended and 階段 = '第3週'), 1) as w3_min,
         count(*) filter (where 第幾天 between 2 and 7 and 場數 > 0) as base_days,
         count(*) filter (where 第幾天 > 7 and 場數 > 0) as treat_days,
         (array_agg(寶庫鑽石 order by 第幾天 desc) filter (where ended))[1] as vault,
         coalesce(sum(least(完成分鐘, 90) * 8) filter (where 第幾天 > 7), 0)::int as gems
    from k group by 編號
)
select e.no as 編號, e.grp as 組別,
       to_char(e.joined_at at time zone 'Asia/Taipei', 'YYYY-MM-DD') as 加入日,
       to_char(e.withdrawn_at at time zone 'Asia/Taipei', 'YYYY-MM-DD') as 退出日,
       count(s.person) filter (where not treat) as 基準_場數,
       round(100.0 * avg((s.status in ('COMPLETED','UNVERIFIED'))::int) filter (where not treat), 1) as 基準_完成率,
       coalesce(round(sum(s.active_sec) filter (where not treat) / 60.0, 1), 0) as 基準_分鐘,
       count(s.person) filter (where treat) as 實驗_場數,
       round(100.0 * avg((s.status in ('COMPLETED','UNVERIFIED'))::int) filter (where treat), 1) as 實驗_完成率,
       coalesce(round(sum(s.active_sec) filter (where treat) / 60.0, 1), 0) as 實驗_分鐘,
       round(avg(s.rating) filter (where treat), 2) as 實驗_自評平均,
       -- 每天平均（沒專注的那天算 0）：基準週只算第 2～7 天，因為第 1 天不是完整的一天。還沒過完的今天也不算。
       d.base_min as 基準_每天分鐘, d.w2_min as 第2週_每天分鐘, d.w3_min as 第3週_每天分鐘,
       coalesce(d.base_days, 0) as 基準_有專注天數, coalesce(d.treat_days, 0) as 實驗_有專注天數, d.vault as 寶庫鑽石,
       -- 抽獎（結束後才公布）：三組同一個公式，A 組雖然沒有寶庫也照樣換算。填完後測 1 張，每滿 1,000 再加 1 張，最多 11 張。
       coalesce(d.gems, 0) as 換算鑽石,
       case when exists (select 1 from public.exp_answers a where a.person = e.id and a.kind = 'POST') then 1 + coalesce(d.gems, 0) / 1000 else 0 end as 抽獎券,
       (select to_char(a.answered_at at time zone 'Asia/Taipei', 'YYYY-MM-DD HH24:MI') from public.exp_answers a where a.person = e.id and a.kind = 'PRE') as 開始實驗
  from public.exp_people e left join s on s.person = e.id left join d on d.編號 = e.no
 where not e.test
 group by e.id, d.編號, d.base_min, d.w2_min, d.w3_min, d.base_days, d.treat_days, d.vault, d.gems order by e.no;

-- 1.0.92 以前全部人共用的日期，不再使用。
drop table if exists public.exp_config;

-- 目前各組人數（看分配平不平均）。
create or replace view public.exp_groups with (security_invoker = true) as
select grp as 組別, count(*) as 人數, count(withdrawn_at) as 已退出
  from public.exp_people where not test group by grp order by grp;

revoke all on public.exp_export_sessions, public.exp_export_people, public.exp_export_days, public.exp_groups from anon, authenticated;

-- 有人要求刪除資料：select exp_delete_person(編號);  刪掉他的紀錄與分組，回傳刪了幾場專注。
create or replace function public.exp_delete_person(p_no int)
returns integer language plpgsql set search_path = public as $$
declare n int;
begin
  select count(*) into n from public.exp_sessions s join public.exp_people e on e.id = s.person where e.no = p_no and not e.test;
  delete from public.exp_people where no = p_no and not test;
  return n;
end;
$$;
revoke all on function public.exp_delete_person(int) from public, anon, authenticated;

-- 參加者換手機或重裝 App：select exp_release(編號);  之後在新手機輸入原本的代碼就能接回（組別和舊紀錄都在）。
create or replace function public.exp_release(p_no int)
returns boolean language plpgsql set search_path = public as $$
begin
  update public.exp_people set device = null where no = p_no and not test;
  return found;
end;
$$;
revoke all on function public.exp_release(int) from public, anon, authenticated;
