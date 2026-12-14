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
