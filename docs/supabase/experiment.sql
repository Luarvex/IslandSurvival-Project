-- 實驗版（exp-version 分支，1.0.90 起）：代碼加入、自動分組、專注紀錄、匯出。
-- 三組：A 純計時、B 遊戲＋獎勵說法、C 遊戲＋損失說法。
-- 代碼本身不在這裡（不進 repo），由另一份只在本機的 SQL 匯入 public.exp_codes。
-- 可重複執行；不碰正式版的任何資料表。

-- 每個人各算各的時間（1.2.0 起）：送出前測問卷＝開始實驗。第 1～7 天全部純計時（基準週），
-- 第 8 天起分組（實驗期），滿 504 小時（21 天）結束，App 自動跳出後測問卷。App 的 Exp.BASELINE_MS、STUDY_MS 是同樣的數字。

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
    'group', case when p.test or now() >= t + interval '168 hours' then p.grp end,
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
       case when s.started_at >= a.answered_at + interval '504 hours' then '結束後'
            when s.started_at >= a.answered_at + interval '168 hours' then '實驗期' else '基準週' end as 階段,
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

-- 每個人一列：基準週和實驗期的場數、完成率、分鐘。沒有專注過的人也會列出來。
create or replace view public.exp_export_people with (security_invoker = true) as
with s as (
  select x.*, x.started_at >= a.answered_at + interval '168 hours' as treat
    from public.exp_sessions x join public.exp_answers a on a.person = x.person and a.kind = 'PRE'
   where x.started_at < a.answered_at + interval '504 hours'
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
       (select to_char(a.answered_at at time zone 'Asia/Taipei', 'YYYY-MM-DD HH24:MI') from public.exp_answers a where a.person = e.id and a.kind = 'PRE') as 開始實驗
  from public.exp_people e left join s on s.person = e.id
 where not e.test
 group by e.id order by e.no;

-- 1.0.92 以前全部人共用的日期，不再使用。
drop table if exists public.exp_config;

-- 目前各組人數（看分配平不平均）。
create or replace view public.exp_groups with (security_invoker = true) as
select grp as 組別, count(*) as 人數, count(withdrawn_at) as 已退出
  from public.exp_people where not test group by grp order by grp;

revoke all on public.exp_export_sessions, public.exp_export_people, public.exp_groups from anon, authenticated;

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
