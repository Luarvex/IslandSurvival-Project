-- 孤島求生 · 安全修正（2026-11-12）。在 Supabase SQL Editor 貼上整份按 Run；可重複執行。
-- 需先跑過 README 列的所有 SQL（schema、account、friends、moderation、crash_reports、feedback…）。原因見 docs/HANDOFF.md 4.12。

-- 1. 存檔只能透過 save_game 寫入（它會檢查等級、標記可疑存檔）。以前玩家可以直接改
--    saves 那一列，把自己設成 Lv100、flagged = false，登上排行榜、解除送禮限制。
--    delete_account、reset_my_data 是 security definer，不受影響；save_game 要改成 definer（下面）。
revoke insert, update, delete on public.saves        from anon, authenticated;
revoke insert, update, delete on public.save_history from anon, authenticated;
grant select on public.saves, public.save_history to authenticated;
-- save_game 原本是 security invoker，收回寫入權限後它自己也寫不進去（雲端存檔全部失敗）。
-- 一定要跟上面的 revoke 一起跑。它只動 auth.uid() 自己的那一列。
alter function public.save_game(jsonb, bigint, int, text, text, int, bigint, text) security definer;

-- 2. 原始碼裡的測試兌換碼（test_codes.sql）在正式資料庫一律停用。
update public.gift_codes set active = false where code in ('test1', 'test2', 'test3');

-- 3. 忘記密碼：答錯鎖定逐級加長（15 分 → 1 小時 → 1 天 → 7 天）。
--    和 account.sql 裡的版本相同。
alter table public.account_recovery add column if not exists total_failed int not null default 0;

drop function if exists public.reset_password(text, text, text);
create or replace function public.reset_password(p_username text, p_answer text, p_new_password text)
returns text
language plpgsql
security definer
set search_path = public, extensions
as $$
declare
  uid uuid;
  rec public.account_recovery%rowtype;
  total int;
  lock_for interval;
begin
  select id into uid from public.profiles where username = lower(trim(p_username));
  if uid is null then raise exception 'no_such_user'; end if;
  select * into rec from public.account_recovery where user_id = uid for update;
  if not found then raise exception 'no_recovery'; end if;
  if rec.locked_until is not null and rec.locked_until > now() then raise exception 'recovery_locked'; end if;
  if char_length(coalesce(p_new_password, '')) < 8
     or p_new_password !~ '[A-Za-z]' or p_new_password !~ '[0-9]' then
    raise exception 'weak_password';
  end if;
  if crypt(public.normalize_answer(p_answer), rec.answer_hash) <> rec.answer_hash then
    total := rec.total_failed + 1;
    lock_for := case
      when total % 5 <> 0 then null
      when total >= 20 then interval '7 days'
      when total >= 15 then interval '1 day'
      when total >= 10 then interval '1 hour'
      else interval '15 minutes'
    end;
    update public.account_recovery
       set total_failed = total,
           failed = total % 5,
           locked_until = case when lock_for is null then null else now() + lock_for end
     where user_id = uid;
    return case when lock_for is null then 'wrong_answer' else 'recovery_locked' end;
  end if;
  update auth.users set encrypted_password = crypt(p_new_password, gen_salt('bf')), updated_at = now() where id = uid;
  update public.account_recovery set failed = 0, total_failed = 0, locked_until = null where user_id = uid;
  -- Sign out the old sessions (newer Supabase versions keep them in auth.sessions).
  begin
    execute 'delete from auth.sessions where user_id = $1' using uid;
  exception when undefined_table then null;
  end;
  return 'ok';
end;
$$;

grant execute on function public.reset_password(text, text, text) to anon, authenticated;

-- ======================================================================================
-- 第二輪（2026-11-12 完整檢查）。原因見 docs/HANDOFF.md 4.12。
-- ======================================================================================

-- 4. save_game：存檔上限 5 MB → 2 MB、文字欄位截短、土地超過 5,000 格標記為可疑
--    （土地排行榜算的是存檔裡的格子數，以前可以上傳假的大島）。和 schema.sql 相同。
create or replace function public.save_game(
  p_data jsonb,
  p_expected_revision bigint,
  p_db_version int,
  p_app_version text,
  p_device_id text default null,
  p_level int default 1,
  p_focus_minutes bigint default 0,
  p_island_name text default null
)
returns bigint
language plpgsql
security definer -- players can't write saves directly (see the revokes below); it only ever touches auth.uid()'s rows
set search_path = public
as $$
declare
  uid uuid := auth.uid();
  current_rev bigint;
  prev_minutes bigint;
  prev_at timestamptz;
  suspicious boolean;
  new_rev bigint;
begin
  if uid is null then
    raise exception 'not_signed_in';
  end if;
  -- 2 MB: a Lv100 town with 961 tiles and 833 buildings is about 0.4 MB.
  if p_data is null or octet_length(p_data::text) > 2 * 1024 * 1024 then
    raise exception 'save_too_large';
  end if;
  p_app_version := left(coalesce(p_app_version, '?'), 40);
  p_device_id := left(p_device_id, 64);
  p_island_name := left(p_island_name, 12);

  select revision, focus_minutes, updated_at into current_rev, prev_minutes, prev_at
    from public.saves where user_id = uid for update;

  -- Numbers that can't be right: a level out of range or too high for the focus behind it, a
  -- first save with more than 30 days of non-stop focus, or more focus added since the last
  -- save than time has passed (with 10 hours of slack).
  suspicious := p_level not between 1 and 100 or p_focus_minutes < 0
    or p_level > public.level_cap(p_focus_minutes)
    or (current_rev is null and p_focus_minutes > 30 * 24 * 60)
    or (current_rev is not null and p_focus_minutes - prev_minutes > extract(epoch from now() - prev_at) / 60 + 600)
    -- An island far bigger than any honest one (the land leaderboard counts owned tiles).
    or jsonb_array_length(case when jsonb_typeof(p_data->'tables'->'tile') = 'array'
                               then p_data->'tables'->'tile' else '[]'::jsonb end) > 5000;

  if current_rev is null then
    if p_expected_revision <> 0 then
      raise exception 'save_conflict';
    end if;
    insert into public.saves (user_id, data, db_version, app_version, device_id, level, focus_minutes, island_name, revision, flagged)
    values (uid, p_data, p_db_version, p_app_version, p_device_id, p_level, p_focus_minutes, p_island_name, 1, suspicious);
    new_rev := 1;
  else
    if current_rev <> p_expected_revision then
      raise exception 'save_conflict';
    end if;
    insert into public.save_history (user_id, revision, data, app_version)
      select user_id, revision, data, app_version from public.saves where user_id = uid;
    new_rev := current_rev + 1;
    update public.saves
       set data = p_data, db_version = p_db_version, app_version = p_app_version,
           device_id = p_device_id, level = p_level, focus_minutes = p_focus_minutes,
           island_name = p_island_name, revision = new_rev, updated_at = now(),
           flagged = flagged or suspicious
     where user_id = uid;
    delete from public.save_history
     where user_id = uid
       and id not in (select id from public.save_history where user_id = uid order by created_at desc limit 3);
  end if;

  update public.profiles set island_name = p_island_name where id = uid;
  return new_rev;
end;
$$;

grant execute on function public.save_game(jsonb, bigint, int, text, text, int, bigint, text) to authenticated;
revoke all on function public.save_game(jsonb, bigint, int, text, text, int, bigint, text) from public, anon;

-- 5. 閃退紀錄和回報：手機識別碼是呼叫的人自己填的，擋不住灌資料。改成全體每小時
--    200／100 筆、最多各留 5,000 筆，資料庫不會被塞爆。和 crash_reports.sql、feedback.sql 相同。
create or replace function public.report_crash(p_install_id text, p_app_version text, p_android int, p_device text, p_report text)
returns void language plpgsql security definer set search_path = public as $$
begin
  if p_install_id is null or char_length(p_install_id) not between 1 and 64 then raise exception 'bad_report'; end if;
  if (select count(*) from public.crash_reports where install_id = p_install_id and created_at > now() - interval '1 day') >= 10 then
    return;
  end if;
  -- The install id comes from the caller, so the limits that hold are the ones for everybody:
  -- 200 an hour and 5,000 kept (about 40 MB at most), so nobody can fill the database.
  if (select count(*) from public.crash_reports where created_at > now() - interval '1 hour') >= 200
     or (select count(*) from public.crash_reports) >= 5000 then
    return;
  end if;
  insert into public.crash_reports (install_id, app_version, android, device, report)
  values (p_install_id, left(coalesce(p_app_version, '?'), 40), coalesce(p_android, 0), left(coalesce(p_device, '?'), 120), left(coalesce(p_report, ''), 8000));
end;
$$;
create or replace function public.send_feedback(
  p_kind text, p_body text, p_install_id text, p_app_version text, p_android int, p_device text, p_crash text default null
)
returns void language plpgsql security definer set search_path = public as $$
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
    raise exception 'too_many_feedback';
  end if;
  if (select count(*) from public.feedback where install_id = p_install_id and created_at > now() - interval '1 day') >= 10
     or (select count(*) from public.feedback where created_at > now() - interval '1 hour') >= 100
     or (select count(*) from public.feedback) >= 5000 then
    raise exception 'too_many_feedback';
  end if;
  insert into public.feedback (kind, body, user_id, install_id, app_version, android, device, crash)
  values (p_kind, left(body, 2000), auth.uid(), p_install_id, left(coalesce(p_app_version, '?'), 40),
          coalesce(p_android, 0), left(coalesce(p_device, '?'), 120), nullif(left(p_crash, 8000), ''));
end;
$$;

-- 6. 只給其他函式內部用的小工具，不讓外面直接呼叫（以前可以拿別人的 id 查暱稱、
--    查誰和誰是好友、誰封鎖誰）。
revoke all on function public.are_friends(uuid, uuid) from public, anon, authenticated;
revoke all on function public.is_blocked(uuid, uuid)  from public, anon, authenticated;
revoke all on function public.player_name(uuid)       from public, anon, authenticated;

-- 7. App 只用 Google 登入，帳號密碼和安全提問的函式不再開放（0.49.0 起 App 就沒在用）。
--    要恢復帳號密碼登入時，重跑 account.sql 會再開放。
revoke all on function public.recovery_question(text)          from public, anon, authenticated;
revoke all on function public.reset_password(text, text, text) from public, anon, authenticated;
revoke all on function public.set_recovery(text, text)         from public, anon, authenticated;
revoke all on function public.username_available(text)         from public, anon, authenticated;

-- 8. 玩家 ID 在建立帳號那一刻也要過濾不雅字（以前只在修改時檢查）。
create or replace function public.profiles_filter_username()
returns trigger language plpgsql security definer set search_path = public as $$
begin
  if tg_op = 'INSERT' then
    if new.username is not null and not public.name_ok(new.username::text) then new.username := null; end if;
  elsif new.username is not null and new.username is distinct from old.username
     and not public.name_ok(new.username::text) then
    raise exception 'invalid_username';
  end if;
  return new;
end;
$$;
drop trigger if exists profiles_filter_username on public.profiles;
create trigger profiles_filter_username before insert or update of username on public.profiles
  for each row execute function public.profiles_filter_username();
