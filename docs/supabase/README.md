# Supabase 設定（帳號與雲端存檔）

這份是帳號與雲端存檔的後端設定。App 從 0.33.0 起支援 **Google** 和 **帳號密碼** 登入（電話、Facebook 之後再說）。

## 1. 建立資料庫

1. 在 [supabase.com](https://supabase.com) 建一個專案，區域選 **Northeast Asia (Tokyo)** 或 **Southeast Asia (Singapore)**，離台灣近。
2. 左側 **SQL Editor → New query**，把 [`schema.sql`](schema.sql) 整份貼上，按 **Run**。
   - 可以重複執行，不會刪掉資料。
   - 這份 SQL 已經在 PostgreSQL 16 上實際跑過兩次，也測過權限、存檔衝突和折扣計算。

建好的東西：

| 名稱 | 用途 |
| --- | --- |
| `profiles` | 每個帳號一筆：帳號名稱（帳密登入用）、顯示名稱、島名、頭像 |
| `saves` | 每個帳號一份雲端存檔；`data` 就是 App「匯出存檔」的 JSON，可以和存檔檔案互換 |
| `save_history` | 每個帳號最近 10 個舊版本，同步出錯時可以還原 |
| `purchases` | 真錢購買紀錄。**只有伺服器能寫入**（Edge Function 驗證 Google Play 收據後寫入），玩家只能讀自己的 |
| `save_game()` | 上傳存檔。帶上這支手機最後看到的版本號，別的手機在這之間存過的話會回 `save_conflict`，App 再問玩家要留哪一份 |
| `username_available()` | 註冊前檢查帳號名稱能不能用 |
| `purchase_discount_percent()` | 首購 75 折、第二次 8 折、之後原價，依 `purchases` 計算 |

所有資料表都開了 Row Level Security，每個人只看得到、改得到自己的資料。

## 2. 開啟四種登入方式

都在 **Authentication → Sign In / Providers**（舊版介面叫 Providers）。

> **1.0.0 起只能用 Google 登入。** 執行 [`google_only.sql`](google_only.sql)，資料庫會拒絕所有非 Google 的註冊（Email、電話、匿名），並可停用現有的非 Google 帳號。後台只開 Google，Email 和 Anonymous 都關掉；下面帳號密碼的段落是 0.49.0 以前的舊資料。

### Google

1. 到 [Google Cloud Console](https://console.cloud.google.com) → **APIs & Services → Credentials**：
   - 建一個 **Web application** 的 OAuth client。它的 Client ID 和 Secret 填進 Supabase 的 Google provider。
   - 再建一個 **Android** 的 OAuth client：套件名稱 `com.islandsurvival.app`，SHA-1 填下面的測試簽章。
2. 在 Supabase 的 Google provider 把 Web client ID 加進 **Authorized Client IDs**。App 用 Android 的 Credential Manager 拿到 ID token 後，用 `signInWithIdToken` 登入，不用跳瀏覽器。

測試簽章（`app/signing/test.keystore`）：

```
SHA-1:   64:46:C9:D5:D3:54:CF:27:9E:AA:FC:7A:CB:85:EC:6D:73:B5:E0:3E
SHA-256: 6F:63:42:AE:B9:9F:9E:E5:1A:7D:63:26:B2:3D:B2:16:A7:85:3F:21:C3:6E:51:63:4F:CF:98:50:F2:6E:C8:12
```

上架 Google Play 時改用正式簽章（Play Console → App 完整性 的 SHA-1），要另外加一個 Android client。

### 用瀏覽器登入（0.60.14 起，沒有 Google 服務的手機）

同一個「使用 Google 帳號登入」按鈕，在手機沒有 Google Play 服務、手機上沒有 Google 帳號，或 Google 登入視窗沒辦法登入時，自動改走瀏覽器。App 打開 Supabase 的 Google 登入頁，登入後經由 `islandsurvival://auth-callback` 回到 App（PKCE，別的 App 攔到連結也沒用）。要設定三個地方：

1. **Supabase → Authentication → URL Configuration → Redirect URLs** → **Add URL**，填：
   ```
   islandsurvival://auth-callback
   ```
   沒加的話，登入完會跳到 Site URL 的網頁，回不到 App。
2. **Supabase → Authentication → Sign In / Providers → Google**：**Client ID** 填網頁用戶端的 ID（`136994270154-…`），**Client Secret** 填同一個網頁用戶端的密鑰。只用 App 內 Google 登入時密鑰可以空著，用瀏覽器登入一定要填。
3. **Google Cloud → API 和服務 → 憑證 → 網頁用戶端** → **已授權的重新導向 URI** 要有：
   ```
   https://pwravxqccmfcrubshrhd.supabase.co/auth/v1/callback
   ```

這條路不需要 Android 用戶端和 SHA-1：登入是在瀏覽器裡用網頁用戶端完成的。

### Facebook

1. 到 [Meta for Developers](https://developers.facebook.com) 建一個 App，加入 **Facebook 登入**。
2. App ID 和 App Secret 填進 Supabase 的 Facebook provider。
3. 在 Meta 後台的 **有效的 OAuth 重新導向 URI** 填 Supabase 給的 Callback URL（`https://<專案>.supabase.co/auth/v1/callback`）。
4. Android 平台設定：套件名稱 `com.islandsurvival.app`，金鑰雜湊用上面 SHA-1 的 Base64 版本（`ZEbJ1dNUzyeeqvx6y4XsbXO14D4=`）。

### 電話號碼

1. 打開 **Phone** provider。
2. 選一家簡訊服務商（Twilio、MessageBird、Vonage 或 Textlocal），填它的帳號金鑰。台灣號碼格式是 `+886912345678`。
3. 簡訊是付費的，建議在 **Rate Limits** 調低每小時可寄的數量，避免被灌爆。

### 帳號密碼（自訂帳號）

Supabase 的密碼登入是用 Email。要讓玩家只輸入「帳號 + 密碼」，App 把帳號換成一個固定格式的假 Email：

```
帳號 alice_01  →  alice_01@users.islandsurvival.app
```

1. 打開 **Email** provider，**關掉 Confirm email**（這個假信箱收不到信）。
2. 註冊時，App 先呼叫 `username_available('alice_01')`，可以用的話再
   `signUp({ email: 'alice_01@users.islandsurvival.app', password, options: { data: { username: 'alice_01' } } })`。
   資料庫的觸發器會把 `alice_01` 寫進 `profiles.username`。
3. 登入時用同樣的換算呼叫 `signInWithPassword`。
4. 帳號規則：3～20 個英文小寫、數字或底線（大寫會自動轉小寫）。
5. 這種帳號沒有信箱，**忘記密碼沒辦法用 Email 重設**。可以在設定頁讓玩家另外綁定 Google、Facebook 或手機（Supabase 的 Identity Linking），之後用那個方式登入再改密碼。

## 3. 把專案接到 App

在 repo 根目錄的 `gradle.properties` 填三個值（Supabase 後台 **Project Settings → API**，Google 的在 Google Cloud Console）：

```properties
supabaseUrl=https://xxxxxxxx.supabase.co
supabaseAnonKey=eyJ...   # anon 或 publishable key，不是 service_role
googleWebClientId=1234567890-xxxx.apps.googleusercontent.com
```

- URL 和 anon key 本來就是公開值，資料靠 Row Level Security 保護，可以提交到 repo。**service_role / secret key 絕對不要放進來。**
- 三個都空白時，App 照常可玩，設定頁顯示「雲端功能尚未設定」；沒填 `googleWebClientId` 時，只顯示帳號密碼登入。
- App 直接呼叫 Supabase 的 REST API（`platform/Cloud.kt`），沒有引入 supabase-kt。Google 登入用 Credential Manager 拿 ID token（`platform/GoogleSignIn.kt`），再用 `grant_type=id_token` 換 Supabase 的登入。

### App 的同步規則

| 情況 | 做法 |
| --- | --- |
| 登入時雲端沒有存檔 | 把這支手機的島上傳 |
| 登入時這支手機是全新的島、雲端有存檔 | 直接載入雲端的島 |
| 兩邊都有進度、又不是同一份 | 跳出「要用哪一座島？」讓玩家選 |
| 離開 App | 已登入就自動上傳（至多每 5 分鐘一次）；別支手機在這之間存過時，下次打開會問要留哪一座 |
| 登出 | 島嶼留在這支手機上，只清掉登入資訊 |

登入資訊存在這支手機的 `cloud` SharedPreferences，不會跟著「匯出存檔」或 Android 備份帶走。

## 4. 身份組與公告（0.42.0 起）

1. **SQL Editor → New query**，把 [`roles.sql`](roles.sql) 整份貼上，按 **Run**（要先跑過 `schema.sql`；可以重複執行）。
   - 它會在 `profiles` 加上 `role`（`admin`／`glory`／`default`），並且讓玩家**不能改自己的身份組**。
   - 新增 `announcements` 公告表：所有人都能讀（沒登入也可以），只有 Admin 能發、改、刪。
   - 已經在 PostgreSQL 16 上實測：一般玩家改自己的 role 會被擋、一般玩家發公告會被擋、Admin 可以發、沒登入也讀得到。
2. 給人身份組：在 SQL Editor 執行（App 裡沒辦法改，只有你在後台能改）：

```sql
-- 用 Google 信箱
update public.profiles set role = 'admin' where id = (select id from auth.users where email = '你的信箱@gmail.com');
-- 用帳號密碼的帳號
update public.profiles set role = 'glory' where username = 'alice_01';
-- 改回一般
update public.profiles set role = 'default' where username = 'alice_01';
-- 看誰有身份組
select p.username, u.email, p.role from public.profiles p join auth.users u on u.id = p.id where p.role <> 'default';
```

3. 對方重新打開 App（或重新登入）就會生效。

| 身份組 | 權限 |
| --- | --- |
| Admin | 設定 → 管理員：發公告、刪公告；金幣、鑽石、開拓旗和道具自動補滿；每個月都有豪華通行證 |
| Glory | 每個月的豪華通行證免費 |
| 一般（default） | 一般權限 |

## 5. 帳號規則與忘記密碼（0.44.0 起）

**SQL Editor → New query**，把 [`account.sql`](account.sql) 整份貼上，按 **Run**（要先跑過 `schema.sql` 和 `roles.sql`；可以重複執行）。它會：

- 讓帳號可以有「.」（3～20 個英文小寫、數字、底線或點；點不能在頭尾，也不能連續），例如 `c.c_630`。
- **帳號註冊後不能改**：玩家只能改暱稱、島名、頭像。
- 新增 `account_recovery`（安全提問）：答案只存雜湊（pgcrypto bcrypt），沒有任何人能直接讀這張表。
- `reset_password()`：答對安全提問就設定新密碼（至少 8 個字、要有英文和數字），並登出舊的登入；**連續答錯 5 次鎖 15 分鐘**。

已經在 PostgreSQL 16 上實測：帶點的帳號可以註冊、`.bad`／`a..b` 會被擋、改帳號會被擋、表格讀不到、答案不分大小寫、重設後新密碼可用且舊登入被清掉、第 5 次答錯會鎖住、整份重跑沒問題。

忘記密碼也可以由你在後台處理：**Authentication → Users** 找到 `<帳號>@users.islandsurvival.app` → **⋯ → Reset password／Send password recovery**（假信箱收不到信，所以用「直接設定新密碼」較實際）。

## 6. 好友（0.47.0 起）

**SQL Editor → New query**，把 [`friends.sql`](friends.sql) 整份貼上，按 **Run**（要先跑過 `schema.sql`；可以重複執行）。還沒執行時，App 的好友頁會顯示「好友功能尚未啟用」，其他功能不受影響。

| 名稱 | 用途 |
| --- | --- |
| `friendships` | 好友關係，一對一筆；`pending` 等對方接受，`accepted` 是好友 |
| `build_invites` | 舊的共建權限（0.52.0 起不再使用，執行時會清空） |
| `gifts` | 送出的禮物（金幣、鑽石、隨機禮包、島主月卡、豪華通行證），收禮者的 App 領取後標記已領 |
| `build_contributions` | 好友蓋在你島上的建築，你的 App 下次開啟時套用並標記 |
| `send_friend_request(username)` | 用帳號邀請；對方早就邀請過你的話直接成為好友 |
| `respond_friend_request(from, accept)`、`remove_friend(friend)` | 接受／拒絕、解除好友（建造邀請一起取消） |
| `list_friends()` | 好友與邀請清單，含等級、島名、雙方的建造權限 |
| `visit_island(friend)` | 好友最近一次雲端存檔裡的地塊和建築（只有好友能看） |
| `send_gift(to, kind, amount, items, token)`、`free_gift_left()`、`claim_gifts()` | 送禮：免費的金幣（≤ 1,000）、鑽石（≤ 100）、隨機禮包（5 樣）每人每天 1 次（台灣日期）；付費的月卡、豪華通行證不限次數，每筆付款只能送一次。領禮：每份只能領一次 |
| `claim_contributions()` | 0.52.0 起好友只能參觀、不能共建；這支只把以前好友蓋的建築交給主人（`set_build_invite`、`contribute_building` 已移除） |

所有資料表都開了 Row Level Security，只能讀到自己相關的資料，也不能直接寫入，只能透過上面的函式。這份 SQL 在 PostgreSQL 16 上實測過：加好友（含雙方同時邀請）、非好友參觀被擋、送禮上限、每份禮只領一次、沒被邀請不能共建、解除好友時清掉建造邀請、直接寫入資料表被拒。

## 7. 只用 Google 登入、刪除帳號與推薦碼（0.48.0／0.49.0 起）

0.49.0 起 App **只提供 Google 登入**。`account.sql`（帳號密碼、安全提問）已經不需要；**Authentication → Sign In / Providers → Email** 可以關掉。

SQL Editor 依序執行（都可以重複跑）：

- [`account_delete.sql`](account_delete.sql)：`delete_account()` 刪除自己的帳號（雲端存檔、好友、推薦紀錄一起刪，外鍵 on delete cascade）；`reset_my_data()` 只清空自己的雲端存檔與歷史，帳號保留。已在 PostgreSQL 16 實測。
- [`referral.sql`](referral.sql)：玩家 ID 與推薦碼。
  - `set_username()`：Google 帳號沒有帳號名稱，玩家設定一次玩家 ID（好友用它找人），設定後不能改；`my_profile()` 一次讀回玩家 ID 和身分組。
  - 推薦碼：每個帳號自訂；新帳號第一次 Google 登入時填一次邀請碼（伺服器只接受建立 1 小時內的帳號），每個 Google 帳號算一次、不能填自己的。滿 2 人 100 鑽石，之後每人 75，沒有上限。伺服器記錄已發多少，App 只領差額。
  - 會清掉 0.48.0 版的手機識別碼表和欄位。已在 PostgreSQL 16 實測（含從 0.48.0 版升級）。

## 8. 排行榜與好友專注紀錄（0.53.0 起）

SQL Editor 執行 [`social.sql`](social.sql)（要先跑過 `schema.sql`、`roles.sql`、`friends.sql`；可以重複執行），再重新執行一次 [`account_delete.sql`](account_delete.sql)（重設遊戲資料時一起清掉專注摘要）。已在 PostgreSQL 16 實測。

| 名稱 | 用途 |
| --- | --- |
| `focus_stats` | 每個玩家給好友看的專注摘要（最近 30 天每天的分鐘與場數、總專注、連續天數、每日目標），App 每次雲端備份後上傳 |
| `share_focus(summary)` | App 上傳自己的摘要（最多 31 天、8 KB） |
| `friend_focus(friend)` | 讀好友（或自己）的摘要；不是好友會回 `not_friends` |
| `leaderboard(by)` | 前 500 名島主：`'level'`（等級，再比專注分鐘）或 `'focus'`（專注分鐘，再比等級），加上呼叫者自己的名次（`is_me`）。資料取自 `saves` 的 `level`、`focus_minutes`；**`role = 'admin'` 的帳號不列入**；同分同名次 |

還沒執行時，App 的排行榜和好友專注紀錄會顯示「好友功能尚未啟用（伺服器還沒更新）」。

## 9. 防作弊與閃退紀錄（0.54.0 起）

依序重新執行 [`schema.sql`](schema.sql)、[`friends.sql`](friends.sql)、[`social.sql`](social.sql)，再執行新的 [`crash_reports.sql`](crash_reports.sql)（都可以重複執行，已在 PostgreSQL 16 實測，含從舊版升級）。

**存檔標記（`saves.flagged`）**：`save_game` 遇到不可能的數字會把存檔標記起來（之後一直保持）：

- 等級不在 1～100，或等級高過專注時間能達到的上限（`level_cap(分鐘)`，算得很寬鬆，只抓明顯造假的）。
- 第一次上傳就有超過 30 天不間斷的專注時間。
- 距離上次上傳，專注時間增加得比實際經過的時間還多（多給 10 小時緩衝）。

被標記的帳號**不會出現在排行榜**，也**不能送免費禮物**（`gift_blocked`），其他功能照常。管理員例外，可以送（見 10a-14 的 `gift_admin.sql`），但一樣不上排行榜。誤判時手動解除：

```sql
update public.saves set flagged = false where user_id = (select id from public.profiles where username = 'alice_01');
-- 目前被標記的帳號：
select p.username, s.level, s.focus_minutes, s.updated_at from public.saves s join public.profiles p on p.id = s.user_id where s.flagged;
```

**免費禮物門檻**：帳號建立滿 3 天、雲端存檔 Lv5 以上才能送（`gift_too_new`）；付費禮物不受限。

**存檔歷史**：每個帳號只保留最近 3 個舊版本（原本 10 個），省空間。

**閃退紀錄（`crash_reports`）**：App 閃退後下次開啟會自動傳一份匿名紀錄（版本、Android 版本、機型、錯誤內容、隨機安裝識別碼），每支手機每天最多 10 筆、全部每小時最多 2,000 筆，90 天後自動刪除。只有你在後台看得到：

```sql
select created_at, app_version, android, device, left(report, 300) from public.crash_reports order by created_at desc limit 50;
```

## 10. Google Play 付款驗證（0.55.0 起，預設關閉）

完整步驟見 [`docs/play/billing.md`](../play/billing.md)。伺服器這邊：

- Edge Function [`functions/verify-purchase/`](functions/verify-purchase/)：用服務帳戶向 Google 確認付款、檢查折扣、寫進 `purchases`。1.0.0 起島主月卡是訂閱（`island_membership`）：它改問 Google 的 subscriptionsv2，每筆扣款（首月、每次續訂）記一筆，`purchase_token` 是「token#訂單編號」，回傳 `expiresAt` 讓 App 延長會員。**更新後要重新部署 verify-purchase（和 play-refunds）**，不需要新的 SQL。價格表 `catalog.json` 由 App 的測試自動產生，兩邊不一致時測試會失敗。規則的測試：`node --experimental-strip-types docs/supabase/functions/verify-purchase/rules.test.ts`。
- `friends.sql` 新增 `app_settings`：`verify_purchases` 改成 `on` 之後，付費送禮必須是伺服器確認過的付款（`purchase_unverified`）。
- App 的首購折扣在 Google Play 版改用伺服器的 `purchase_discount_percent()`，重裝 App 也不會再拿到首購價。
- 退款同步（1.0.0）：Edge Function [`functions/play-refunds/`](functions/play-refunds/index.ts) 每天向 Google 查最近 30 天被退款、拒付或取消的購買，把 `purchases` 改成 `refunded`（記下 `refunded_at`，欄位由管理後台的 `admin_saves.sql` 加上）。**不會自動收回玩家的東西**，管理後台的存檔健檢會列出來，由管理員決定。設定：
  1. Play Console → 使用者和權限 → verify-purchase 用的服務帳戶：這個 App 要有「查看財務資料」和「管理訂單和訂閱」。
  2. Edge Functions → Secrets：`GOOGLE_SERVICE_ACCOUNT_JSON`（和 verify-purchase 同一個，已經有就不用再加）、`REFUNDS_CRON_SECRET`（自己產生一串長的亂碼）。
  3. 部署：只有一個檔案，可以直接在 Supabase 後台 Edge Functions → Deploy a new function → Via Editor 貼上 `index.ts`，名稱 `play-refunds`，部署後到函式的 Details 把「Enforce JWT verification」關掉；用 CLI 的話是 `supabase functions deploy play-refunds --no-verify-jwt`。沒有正確的 `x-cron-secret` 一律回 403。
  4. 排程：SQL Editor 先把同一串亂碼存進 Vault（`select vault.create_secret('<亂碼>', 'refunds_cron_secret');`），再開 `pg_cron`、`pg_net` 兩個擴充功能，執行：
     ```sql
     select cron.schedule('play-refunds', '17 19 * * *',  -- 每天台灣時間 03:17
       $$ select net.http_post(
            url := 'https://pwravxqccmfcrubshrhd.supabase.co/functions/v1/play-refunds',
            headers := jsonb_build_object('Content-Type', 'application/json',
              'x-cron-secret', (select decrypted_secret from vault.decrypted_secrets where name = 'refunds_cron_secret')),
            body := '{}'::jsonb) $$);
     ```

- 群島月卡訂閱（1.0.1）：SQL Editor 執行 [`team_card_sub.sql`](team_card_sub.sql)（要先跑過 `teams.sql`；可重複執行，已在 PostgreSQL 16 實測）。群島月卡改成每月自動續訂的訂閱 `archipelago_card`：一個人訂閱全隊享有；付款的人離開、被踢或團隊解散時，資料庫把它排進 `team_card_cancels`，Edge Function [`functions/team-cards/`](functions/team-cards/index.ts) 每小時向 Google 取消續訂（不退款，月卡用到這期結束），也替還在續訂的月卡向 Google 查續訂（付款的人沒開 App 也會延長）。設定：
  1. 重新部署 `verify-purchase`（它要認得 `archipelago_card`，並寫入 `purchases.expires_at`，所以要先跑上面的 SQL）。
  2. 部署 `team-cards`：Edge Functions → Deploy a new function → Via Editor 貼上 `functions/team-cards/index.ts`，名稱 `team-cards`，部署後在 Details 把「Enforce JWT verification」關掉（CLI：`supabase functions deploy team-cards --no-verify-jwt`）。用的 Secrets 和 play-refunds 一樣（`GOOGLE_SERVICE_ACCOUNT_JSON`、`REFUNDS_CRON_SECRET`）。服務帳戶要有「管理訂單和訂閱」權限才能取消訂閱。
  3. 排程（每小時）：
     ```sql
     select cron.schedule('team-cards', '23 * * * *',
       $$ select net.http_post(
            url := 'https://pwravxqccmfcrubshrhd.supabase.co/functions/v1/team-cards',
            headers := jsonb_build_object('Content-Type', 'application/json',
              'x-cron-secret', (select decrypted_secret from vault.decrypted_secrets where name = 'refunds_cron_secret')),
            body := '{}'::jsonb) $$);
     ```

- 多個團隊（1.0.1）：SQL Editor 執行 [`multi_team.sql`](multi_team.sql)（要先跑過 `teams.sql` 和 `team_card_sub.sql`；可重複執行，已在 PostgreSQL 16 實測）。一個人最多 3 個團隊，App 一次顯示一個（`team_current`，`switch_team(code)` 切換）；專注對每個團隊都算（各自的專注紀錄和副本，每日 600 分上限改成每個副本各自算）。團隊讀書室只有隊員能進（`team_room_only`），不用代碼，人數上限跟團隊一樣。

## 10a. 公告用 Markdown（競賽版）

SQL Editor 執行 [`announcements_md.sql`](announcements_md.sql)，把 `announcements.body` 的上限從 1000 字放寬到 10000 字。管理員在 App 裡上傳 .md 檔或直接寫 Markdown 發布，玩家端照格式顯示。

## 10a-2. 公告排程發布（競賽版 0.71.6）

SQL Editor 執行 [`announcements_schedule.sql`](announcements_schedule.sql)（要先跑過 `roles.sql`；可重複執行，已在 PostgreSQL 16 實測）。`announcements` 多一欄 `publish_at`（發布時間），玩家（含未登入）只讀得到時間已經到的公告，排程中的只有管理員看得到；時間由伺服器判斷。舊公告的 `publish_at` 會補成建立時間。

- App：「設定 → 管理員 → 發布公告」選「**指定時間**」，挑日期和時間，按「排程發布」。時間到之後，玩家下次打開 App 就會跳出。
- 排程中的公告會列在「已發布與排程中的公告」，標著「排程中・幾點發布」，可以在發布前刪掉。
- 還沒執行這份 SQL 時，「立即發布」照常可用，「指定時間」會提示要先執行。

```sql
-- 排程中的公告
select id, title, publish_at from public.announcements where publish_at > now() order by publish_at;
-- 改發布時間
update public.announcements set publish_at = '2026-11-20 20:00+08' where id = 12;
```

## 10a-3. 公告收回、編輯、確認率（競賽版 0.71.7）

SQL Editor 執行 [`announcements_admin.sql`](announcements_admin.sql)（要先跑過 `announcements_schedule.sql`；可重複執行，已在 PostgreSQL 16 實測）。

- **收回**：`announcements.retracted_at`。收回的公告玩家讀不到，玩家下次打開 App 時信箱裡的這則也會被移除（`retracted_announcements()`）。管理員還看得到，按「恢復」就放回去。
- **編輯**：管理員改標題、內容（排程中的也能改時間），`updated_at` 自動記下；玩家下次打開 App 時信箱內容換成新的，不會再跳出一次。
- **確認率**：玩家按公告的「確認」或在信箱打開它時呼叫 `confirm_announcement()`，一個帳號（沒登入就是一支手機）只算一次，存在 `announcement_reads`（玩家讀不到這張表）。`admin_announcement_stats()` 只給管理員：確認人數、其中登入的帳號數、發布後有上線的登入玩家數（雲端存檔在發布後更新過，或確認過）。管理員帳號不算。
- App：「設定 → 管理員 → 已發布與排程中的公告」每則多了 **編輯／收回（恢復）／刪除**，和「已確認 N 人・確認率 67.67%」（百分比到小數點第 2 位）。
- 還沒執行這份 SQL 時：發布、刪除照常可用，收回會提示要先執行，確認率不顯示。
- 刪除帳號時，那個帳號的確認紀錄一起刪除（2026-11-12 起；第一版只清空 `user_id`，`reader` 欄還留著帳號 id）。重跑這份 SQL 會改好並清掉殘留。

```sql
-- 每則公告誰確認了
select a.title, count(r.*) from public.announcements a
  left join public.announcement_reads r on r.announcement_id = a.id group by a.id order by a.id desc;
```

## 10a-3a. 公告下架時間（競賽版 0.83.5）

SQL Editor 執行 [`announcements_expire.sql`](announcements_expire.sql)（要先跑過 `announcements_schedule.sql` 和 `announcements_admin.sql`；可重複執行，已在 PostgreSQL 16 實測）。

- `announcements` 多一欄 `expire_at`（下架時間，`null` = 不下架；一定要晚於 `publish_at`）。
- 時間到了：玩家（含未登入）讀不到、不會再跳出；`retracted_announcements()` 也會列出它，玩家下次打開 App 時信箱裡的這則會被移除；不再計入新的確認。時間由伺服器判斷。
- 管理員還看得到，列表標示「已下架」或「張貼到 …」；編輯時把下架時間改晚或改成「不下架」就放回去。
- App：「設定 → 管理員 → 發布公告」和編輯畫面多了「下架時間」：不下架／指定時間（預設發布後 7 天，至少要張貼 10 分鐘、最多一年）。
- 還沒執行這份 SQL 時：沒設下架時間的發布、編輯照常可用；設了下架時間會提示要先執行。

```sql
-- 張貼中、會下架的公告
select id, title, publish_at, expire_at from public.announcements where expire_at > now() order by expire_at;
-- 改下架時間／改成不下架
update public.announcements set expire_at = '2026-11-30 23:59+08' where id = 12;
update public.announcements set expire_at = null where id = 12;
```

## 10a-3b. 排行榜「繁榮度」和「本月成長」（競賽版 0.84.0）

SQL Editor 執行 [`leaderboard_prosperity.sql`](leaderboard_prosperity.sql)（要先跑過 `schema.sql`、`social.sql`、`friends.sql`、`leaderboard_land.sql`；可重複執行，已在 PostgreSQL 16 實測）。

- **繁榮度**：App 依島上建築和土地算好（`domain/Prosperity.kt`），0.84.0 起放在雲端存檔的 `data->'prosperity'`。觸發器 `saves_set_prosperity` 每次上傳時抄到 `saves.prosperity`（限制在 0～1,000,000，而且不超過存檔裡的島最多值多少：每棟建築 100、每格土地 5，只改數字衝不上榜）；還沒用 0.84.0 上傳過的存檔先以「土地格數 × 5」計算。
- **本月成長**：`prosperity_months` 記每位玩家每個月（台灣時間）第一次上傳**前**的繁榮度當起點，成長＝現在的繁榮度 − 起點（不小於 0）。舊存檔第一次帶著 `prosperity` 上傳時，起點就是那次的值，換算方式的改變不算成長。玩家讀不到這張表；刪除帳號時一起刪除。
- `leaderboard(p_by)` 多了 `'prosperity'` 和 `'month'`，每列多了 `prosperity`、`month_gain`。月榜只列出本月有成長的人（自己那列一定會回傳）。舊版 App 用的 `'level'`、`'focus'`、`'land'` 照舊。
- 還沒執行時：App 的兩個新排行榜顯示「這個排行榜還沒開放，稍後再試」。

```sql
-- 繁榮度前 10 名
select p.username, s.prosperity from public.saves s join public.profiles p on p.id = s.user_id
 order by s.prosperity desc limit 10;
-- 這個月的起點
select * from public.prosperity_months where month = date_trunc('month', now() at time zone 'Asia/Taipei')::date;
```

## 10a-3c. 雲端存檔的大小與資料庫用量（監看用，0.84.2）

不用執行任何 SQL，這裡只是查詢。存檔上限 2 MB（`save_game` 的 `save_too_large`）；0.84.2 起超過時 App 會停止重試並在「設定 → 存檔」告訴玩家。每個帳號在資料庫裡有「目前的存檔＋最近 3 份歷史」，Supabase 免費方案的資料庫是 500 MB，玩家多了以後資料庫用量會比單一存檔的 2 MB 更早成為問題。

```sql
-- 存檔大小分布（MB）：中位數、95 百分位、最大，和快到上限（1.5 MB 以上）的人數
select round((percentile_cont(0.5)  within group (order by octet_length(data::text)) / 1048576.0)::numeric, 2) as p50_mb,
       round((percentile_cont(0.95) within group (order by octet_length(data::text)) / 1048576.0)::numeric, 2) as p95_mb,
       round(max(octet_length(data::text)) / 1048576.0, 2) as max_mb,
       count(*) filter (where octet_length(data::text) > 1.5 * 1048576) as near_limit,
       count(*) as saves
  from public.saves;

-- 資料庫裡實際占用（壓縮後）：存檔和歷史各多少
select relname, pg_size_pretty(pg_total_relation_size(oid)) from pg_class
 where relname in ('saves', 'save_history') order by 1;
select pg_size_pretty(pg_database_size(current_database())) as whole_database;

-- 0.85.0 起（format 2）歷史表（focus_session、focus_event、ledger）壓縮後放在 data->>'packed'，
-- 伺服器讀不到內容、只看得到大小；tile、building 等其他表照舊放在 data->'tables'。
select round(avg(octet_length(data->>'packed')) / 1048576.0, 3) as packed_avg_mb,
       count(*) filter (where data ? 'packed') as format2_saves, count(*) as saves
  from public.saves;

-- 存檔裡哪張表最大（以最大的那份存檔為例）
select t.key as table_name, jsonb_array_length(t.value) as rows, pg_size_pretty(octet_length(t.value::text)::bigint) as size
  from (select data from public.saves order by octet_length(data::text) desc limit 1) s,
       jsonb_each(s.data->'tables') t
 order by octet_length(t.value::text) desc;
```

## 10a-4. 摯友、幫忙蓋、島嶼留言板（競賽版 0.80.0）

SQL Editor 執行 [`neighbors.sql`](neighbors.sql)（要先跑過 `schema.sql`、`roles.sql`、`friends.sql`、`moderation.sql`；可重複執行，已在 PostgreSQL 16 實測）。還沒執行時，App 的摯友按鈕和留言板會顯示「這個功能還沒開放（伺服器還沒更新）」，NPC 汐川（0.80.6 以前叫阿潮）的島照常可以玩。

| 名稱 | 用途 |
| --- | --- |
| `best_friends` | 摯友關係，一對一筆；`pending` 等對方答應。每人最多 3 筆（含還沒回覆的）。解除好友時一起刪掉（`friendships_end_best` 觸發器） |
| `request_best_friend(friend)`、`respond_best_friend(from, accept)`、`remove_best_friend(friend)`、`list_best_friends()` | 邀請、回覆、取消、列出。只能邀請好友，封鎖的人不行 |
| `help_build(owner, building, x, y)`、`help_build_left(owner)` | 在摯友的島上放一個建築：每人每天每座島 3 次（台灣日期），對方還沒處理的最多 30 個。寫進 `build_contributions`，對方的 App 用 `claim_contributions()`（`friends.sql`）領取 |
| `island_messages` | 島嶼留言板，只能透過函式讀寫 |
| `post_island_message(owner, body)` | 自己或好友留言：1～80 字，`name_ok()` 的字詞表擋髒話（`bad_words`），`message_has_contact()` 擋連結、8 位以上數字、LINE ID（`has_link`），每人每天 20 則 |
| `island_messages(owner)` | 最新 50 則；只有島主和好友能讀，封鎖的人的留言不顯示 |
| `delete_island_message(id)` | 作者或島主可以刪 |

## 10a-5. 重新下發新手教學（競賽版 0.80.0）

SQL Editor 執行 [`tutorial.sql`](tutorial.sql)。每個玩家有一個「教學版本」（預設 0），App 記得上次播過的版本；伺服器的數字比較大時，玩家下次登入打開 App 就會重新走一次新手教學（練習專注也會再給一次正常獎勵）。

```sql
select public.reissue_tutorial('玩家ID');                          -- 一位，回傳新版本；找不到回傳 null
select public.reissue_tutorial_many(array['id_a', 'id_b', 'id_c']); -- 多位，回傳成功幾位
```

這兩支函式**只能在 SQL Editor 執行**（App 呼叫不到）。沒登入的玩家收不到。查詢誰被下發過：

```sql
select p.username, t.generation, t.reissued_at from public.tutorial_reissues t
  join public.profiles p on p.id = t.user_id order by t.reissued_at desc;
```

## 10a-6. 回覆回報／建議、撤回、處理謝禮（競賽版 0.80.3）

SQL Editor 執行 [`feedback_replies.sql`](feedback_replies.sql)（要先跑過 `roles.sql`、`feedback.sql`；可重複執行，已在 PostgreSQL 16 實測）。

- **回覆**：「設定 → 管理員 → 回報與閃退紀錄」每則回報／建議多了「回覆」。回覆會出現在送出那則的玩家的 **信箱**（登入的話跟著帳號，沒登入就跟著那支手機），玩家下次打開 App 時收到。
- **撤回回覆**：送出的回覆列在那則下面，按「撤回回覆」，玩家信箱裡的那封會被移除。
- **撤回整則**：「撤回」把整則回報／建議刪掉（已送出的回覆和謝禮不受影響）。
- **謝禮**（0.85.1 起改成另外按「送謝禮」，見 10a-17）：第一次「標記已處理」時，自動送那位玩家 **100 金幣＋10 鑽石**，同一則只送一次（改回未處理再標記也不會再送）。玩家下次打開 App 時入帳，信箱也有一封感謝信；管理員看得到玩家領了沒。
- 還沒執行這份 SQL 時：標記已處理照常（但不送謝禮），回覆和撤回會提示要先執行。

```sql
-- 送出的回覆和謝禮
select m.id, f.kind, m.kind, left(m.body, 40), m.coins, m.diamonds, m.retracted_at, m.claimed_at
  from public.feedback_messages m left join public.feedback f on f.id = m.feedback_id order by m.id desc;
```

## 10a-7. 友誼等級（競賽版 0.80.10）

SQL Editor 執行 [`bonds.sql`](bonds.sql)（要先跑過 `schema.sql`、`friends.sql`、`social.sql`、`neighbors.sql`；可重複執行，已在 PostgreSQL 16 實測）。**之後如果重跑 `neighbors.sql`，要再跑一次 `bonds.sql`**（它換掉了 `help_build_left`）。還沒執行時，App 的好友頁不會顯示友誼等級，其他功能照常。

| 名稱 | 用途 |
| --- | --- |
| `friendships.bond_points` | 兩人共用的友誼值（新欄位）。解除好友就歸零 |
| `bond_events` | 每次加分一筆：誰做的、哪一種、哪一天（台灣日期）、幾點。只能透過函式寫 |
| `bond_rewards` | 誰領過和哪位好友的哪一級友誼禮 |
| 觸發器 `bond_on_gift`、`bond_on_help`、`bond_on_message` | 送免費禮物 +10、幫摯友蓋一棟 +4、在對方留言板留言 +3（每天一次），App 不用多呼叫什麼 |
| `bond_visit(friend)` | 參觀對方的島 +2（每天一次） |
| `my_bonds()` | 每位好友的友誼值、等級、今天的點數、領過的等級；順便結算過去 7 天的「一起專注」（兩人同一天都專注 25 分鐘以上，每天 +6） |
| `claim_bond_reward(friend, level)` | 領某一級的友誼禮，每人每位好友每級一次；回傳 true 時 App 才發獎勵 |
| `help_build_left(owner)` | 換成看友誼等級：每天 3 棟，Lv3 起 4 棟，Lv6 起 5 棟 |

每對好友每天最多 30 點。等級門檻 0、20、60、120、200、300、420、560、720、900（Lv1～Lv10），和 App 的 `domain/Bonds.kt` 一樣。刪除帳號時這些紀錄會一起刪掉（外鍵 `on delete cascade`）。

```sql
-- 友誼值最高的 20 對
select public.player_name(f.requester) a, public.player_name(f.addressee) b, f.bond_points, public.bond_level(f.bond_points)
  from public.friendships f where f.status = 'accepted' order by f.bond_points desc limit 20;
```

## 10a-8. 每日幸運轉盤一個帳號一天一次（競賽版 0.80.15）

SQL Editor 執行 [`daily_wheel.sql`](daily_wheel.sql)（可重複執行，已在 PostgreSQL 16 實測）。登入的玩家轉之前，App 會先向伺服器登記（`daily_wheel_spins`，一個帳號一天一筆），重設遊戲資料、換手機或從雲端載入舊存檔都不能再轉；沒登入的訪客還是記在手機上。

- 還沒執行這份 SQL 時，轉盤照舊只記在手機上（重設後可以再轉）。
- 執行之後，登入的玩家沒網路時轉盤不會跳出來（等連上伺服器再說）。

```sql
-- 今天誰轉了、轉到什麼
select p.username, s.prize, s.spun_at from public.daily_wheel_spins s join public.profiles p on p.id = s.user_id
 where s.day = current_date order by s.spun_at desc;
```

## 10a-9. 好友頭像用島主外觀（競賽版 0.80.17）

SQL Editor 執行 [`friend_avatars.sql`](friend_avatars.sql)（要先跑過 `friends.sql`；可重複執行，已在 PostgreSQL 16 實測）。`friend_avatars()` 從好友的雲端存檔讀出島主外觀（`data → prefs → ui → avatar`），只有已經是好友的人讀得到。還沒執行時，好友和隔壁摯友顯示預設的島主外觀。

## 10a-10. 取消送免費禮物的門檻（競賽版 0.80.19）

SQL Editor 執行 [`gift_no_minimum.sql`](gift_no_minimum.sql)（只換掉 `send_gift` 一個函式，不用重跑整份 `friends.sql`）。以前送免費禮物要「註冊滿 3 天、島嶼 Lv5 以上」，現在加了好友就能送；每天 1 次、被標記異常的存檔不能送，都照舊。還沒執行時，新帳號送禮會看到「伺服器還沒更新」。

## 10a-11. 一起專注（競賽版 0.81.7）

在 SQL Editor 執行 `cofocus.sql`（要先跑過 friends.sql、social.sql、neighbors.sql、bonds.sql）；可重複執行。

- App 每次專注完成、上傳雲端存檔後，會把最近 2 天完成的專注（開始時間和分鐘數）上傳到 `focus_sessions`。
- 兩位好友的專注時間重疊 **20 分鐘以上**，就算「一起專注」：兩人各領一次獎勵（每位好友每天一次，一天最多 3 位好友），友誼值 +10（每對每天一次）。
- 不需要即時連線：後上傳的人當下就會看到，先完成的人下次同步時看到。
- 沒跑這支 SQL 時，App 不會出錯，只是不會出現一起專注。

## 10a-12. 鄰居併入朋友（競賽版 0.81.8）

在 SQL Editor 執行 `friends_visit.sql`（要先跑過 friends.sql、neighbors.sql、bonds.sql）；可重複執行。

- 不再有「摯友」：**所有朋友**都能到你的島上幫忙蓋建築（每天每位 3 棟，友誼 Lv3、Lv6 再多 1、2 棟，照 bonds.sql），留言板本來就是朋友都能用。
- `best_friends` 資料表留著不動（App 已經不讀它）。
- 沒跑這支 SQL 時，只有原本的摯友能幫忙蓋，其他朋友按「幫忙蓋」會失敗。

## 10a-13. 幫忙蓋要先經過島主同意（競賽版 0.81.9）

在 SQL Editor 執行 `build_requests.sql`（要先跑過 friends_visit.sql）；可重複執行。

- 朋友要到你的島上幫忙蓋，得先「申請幫忙蓋」，你在朋友頁按「同意」後才能蓋；你也可以直接「允許」某位朋友，或隨時「取消權限」。
- 資料在新的 `build_permissions` 表（不用舊的 build_invites：重跑 friends.sql 會清空它）。
- 這支 SQL 會換掉 `help_build`：跑完之後，沒經過同意的朋友就不能幫忙蓋。

## 10a-14. 管理員送免費禮物（競賽版 0.82.2）

SQL Editor 執行 [`gift_admin.sql`](gift_admin.sql)（要先跑過 `friends.sql`、`roles.sql`；只換掉 `send_gift` 一個函式，可重複執行，已在 PostgreSQL 16 實測）。

- 管理員用測試工具調等級，存檔一定會被標記（`flagged`），以前因此送不了免費禮物（`gift_blocked`）。跑完之後 `role = 'admin'` 的帳號不受這項限制，**每天 1 次的上限照舊**。
- **排行榜不變**：`leaderboard()` 本來就排除 `role = 'admin'`；管理員的存檔也仍然保持標記，就算身份組改回 `default` 也不會上榜。
- 其他被標記的帳號（不是管理員）照樣不能送。
- 之後如果重跑 `friends.sql` 或 `gift_no_minimum.sql`，要再跑一次 `gift_admin.sql`（它們會把 `send_gift` 換回沒有管理員例外的版本）。

## 10a-15. 幫忙蓋可以按「上一步」（競賽版 0.82.3）

SQL Editor 執行 [`help_build_undo.sql`](help_build_undo.sql)（要先跑過 `friends.sql`、`build_requests.sql`；有 `bonds.sql` 的話友誼值也會一起扣回；可重複執行，已在 PostgreSQL 16 實測）。

- `undo_help_build(id)`：收回自己放在朋友島上、對方還沒收下（`applied_at is null`）的建築，`id` 是 `help_build()` 回傳的值。刪掉那筆 `build_contributions`，今天的幫忙次數（`help_build_left`）自然加回 1；那次加的友誼值（同一個交易寫進 `bond_events`）也扣回。
- 對方已經收下 → `help_already_taken`；不是自己放的或找不到 → `help_not_found`。
- 建築退回背包、金幣謝禮扣回都在 App 裡做。還沒執行時，App 按上一步會顯示「伺服器還沒更新」。

## 10a-16. 島上的天氣：中央氣象署資料（競賽版 0.83.1）

0.83.1 起，App 的天氣不再直接連 Open-Meteo（免費版不能商用），改成向自己的 Supabase 拿中央氣象署的資料。**先做完下面三步再發布 0.83.1**；沒做的話，新版的天氣按鈕不會出現（不會壞，只是沒天氣）。

1. **建快取表**：SQL Editor 執行 [`weather.sql`](weather.sql)（可重複執行）。
2. **部署 Edge Function**：Supabase 後台 → **Edge Functions** → **Deploy a new function** → **Via Editor**，名稱填 `weather`，把 [`functions/weather/index.ts`](functions/weather/index.ts) 整份貼上取代範例，按 Deploy。部署後到這個 function 的 **Details**，把 **Enforce JWT verification（Verify JWT）關掉**（這是公開、唯讀的天氣，App 不帶登入也要能讀）。
3. **存授權碼**：Edge Functions → **Secrets** → 新增 `CWA_API_KEY`，值是中央氣象署開放資料平台的授權碼（`CWA-` 開頭）。`SUPABASE_URL`、`SUPABASE_SERVICE_ROLE_KEY` 是 Supabase 自動提供的，不用設。

驗證：瀏覽器打開 `https://<你的專案>.supabase.co/functions/v1/weather`，應該看到 `{"updatedAt":…,"cities":{"基隆市":{…},…}}`，22 個縣市。看到 `no_cwa_key` 是第 3 步沒做；`cwa_unavailable` 是授權碼錯或氣象署暫時連不上。

- 資料：`F-C0032-001` 今明 36 小時預報（晴、雲、霧、雷、雪）＋ `O-A0002-001` 自動雨量站（過去 10 分鐘、1 小時雨量，取每個縣市政府附近 10 公里內雨量站的中位數，不夠 3 站就取 25 公里內最近的 3 站）。怎麼合併成 App 的天氣在 `domain/Weather.kt` 的 `WeatherRules.combine`：雨量站正在下雨就下雨，沒下就看預報。
- 最多 10 分鐘向氣象署查一次（快取在 `weather_cache`），玩家再多，氣象署一天也只被查大約 300 次。App 每 15 分鐘問一次 function，一次拿 22 個縣市，自己挑玩家選的那個，所以**伺服器不知道玩家選了哪個城市**。
- Edge Function 的呼叫次數算在 Supabase 方案的額度裡（免費方案每月 50 萬次）。
- 授權：政府資料開放授權條款，可商用，要註明出處；App 在 設定 → 外觀與音效 → 島上的天氣 標示「天氣資料來源：中央氣象署」。
- 本機測試：`node --experimental-strip-types docs/supabase/functions/weather/test.ts`（Node 22 以上；用 `fixtures/` 裡 2026-11-14 實際查到的兩份回傳）。

## 10a-17. 「標記已處理」和「送謝禮」分開（競賽版 0.85.1）

SQL Editor 執行 [`feedback_thanks.sql`](feedback_thanks.sql)（要先跑過 `feedback_replies.sql`；可重複執行，已在 PostgreSQL 16 實測）。

- **標記已處理**：只改狀態，不再自動送東西。
- **送謝禮**：每則回報／建議多一個「送謝禮」按鈕（100 金幣＋10 鑽石，每則只能送一次）。管理後台網站可以自訂金額。
- **不寄感謝信**：謝禮在玩家下次打開 App 時入帳（畫面上方跳一行「收到回饋謝禮」），信箱不會多一封信；要說明原因請用「回覆」。這份 SQL 也讓伺服器只把「回覆」送進信箱，所以舊版 App 也不會再出現感謝信。
- 還沒執行這份 SQL 時：「送謝禮」會提示要先執行；「標記已處理」仍會照舊自動送謝禮。

## 10a-18. 系統信件、限時活動、停權、管理員看玩家的島（競賽版 0.85.2）

SQL Editor 執行 [`ops.sql`](ops.sql)（要先跑過 `schema.sql`、`roles.sql`、`friends.sql`、`moderation.sql`；可重複執行，已在 PostgreSQL 16 實測）。1.0.0 的限時活動新種類（通行證點數加成、廣告寶箱加碼、儲值鑽石加贈、每日登入禮）和給玩家看的說明在管理後台 repo 的 `sql/live_events.sql`，要在這份和 `admin_web.sql` 之後執行；重跑這份之後要再跑一次 `live_events.sql`。

- **系統信件** `admin_mail`：寄給一位玩家或全部玩家，可附禮物（格式和禮包碼一樣）。玩家打開 App 時收到、自動領禮物（每個帳號一次）。撤回後還沒收到的人不會收到。
- **限時活動** `live_events`：`coins`（專注金幣 +percent%）、`xp`（專注經驗 +percent%）、`shop_sale`（商店半價）。App 每次打開會讀。
- **停權** `bans`：`social` 擋掉加好友、送禮、留言、檢舉、幫忙蓋、一起專注（用資料表觸發器擋，所有相關函式都算）；`full` 連雲端存檔都不能上傳，App 只顯示停權說明。停權期間不上排行榜。
- **每日上線** `daily_active`：App 每次打開時（`my_status`）記下今天有上線，給管理後台算留存率。
- **無限資源** `admin_prefs`：管理員帳號試玩用，在管理後台「App 設定」打開或關掉；關掉時 App 會把金幣、鑽石、開拓旗、道具恢復成打開前的數量。
- **管理員看玩家的島** `admin_visit_island(玩家 ID)`：只有管理員能用。
- 寄信、開活動、停權、存檔回復、操作紀錄、留存率、教學完成率、經濟監控都在管理後台網站做（它的 `admin_web.sql` 要在這份之後執行）。

## 10b. 排行榜：島嶼面積（競賽版）

SQL Editor 執行 [`leaderboard_land.sql`](leaderboard_land.sql)（可重複執行，已在 PostgreSQL 16 實測）。`saves` 多一欄 `land`（擁有的地格數），由觸發器從每份雲端存檔自動算，舊存檔執行時一次補上；`leaderboard()` 多一種排序 `land`，每列也多回傳 `land`。`save_game` 不用改，正式版 App 照常上傳。還沒執行時，App 的「島嶼面積」分頁會顯示「這個排行榜還沒開放」。

## 10c. 強制更新（Google Play 應用程式內更新）

SQL Editor 執行 [`app_update.sql`](app_update.sql)（可重複執行）。App 每次打開都會讀 `app_update_policy()`（不用登入），versionCode 低於 `min_version_code` 的 App 會被擋住直到更新：

```sql
update public.app_settings set value = '96' where key = 'min_version_code';   -- 要求 96 以上
update public.app_settings set value = '修正存檔問題，請更新' where key = 'update_message';
update public.app_settings set value = '0' where key = 'min_version_code';    -- 取消
```

App 斷線時沿用上次讀到的設定。**競賽版 0.85.3 起，只有這個最低版本會強制更新**：版本號的 A 或 B 改變、或 Google Play 的 in-app update priority，都不再強制（0.85.2 以前的 App 仍照舊規則）。平常用管理後台網站「App 設定 → 強制更新」輸入版本號（例如 0.85.3）就好，不用寫 SQL。正式版和競賽版共用這個後端，設定前確認兩邊的 versionCode。

## 11. 禮包碼（0.56.0 起）

SQL Editor 執行 [`gift_codes.sql`](gift_codes.sql)（可重複執行，已在 PostgreSQL 16 實測）。玩家在 **設定 → 帳號與雲端存檔 → 兌換禮包碼** 輸入，每個帳號每個碼只能用一次；猜錯每小時最多 10 次。

新增一個禮包碼：

```sql
insert into public.gift_codes (code, reward, max_uses, starts_at, ends_at, note) values
  ('WELCOME2026', '{"coins": 500, "diamonds": 30, "flags": 2, "items": {"POTION_SMALL": 3}, "buildings": {"PALM": 1}}',
   null, null, '2026-12-31 23:59+08', '上架慶祝');
```

- `reward` 可以放：`coins`、`diamonds`、`flags`、`items`（道具英文名稱：數量）、`buildings`（建築英文名稱：數量）。名稱照 App 程式裡的英文名稱（例如 `POTION_SMALL`、`PALM`）。
- `max_uses`：全部最多幾個帳號能用（`null` 不限）；`starts_at`／`ends_at`：使用期間（`null` 不限）。
- 停用：`update public.gift_codes set active = false where code = 'WELCOME2026';`
- 誰用過：`select * from public.gift_code_redemptions where code = 'WELCOME2026';`

也可以在 **Table Editor → gift_codes** 直接新增一列。

## 12. 檢舉、封鎖與名稱過濾（上架前必跑）

SQL Editor 執行 [`moderation.sql`](moderation.sql)（要先跑過 `schema.sql`、`roles.sql`、`friends.sql`；可重複執行，已在 PostgreSQL 16 實測）。這是 Google Play「使用者產生內容」政策要求的三件事：

| 功能 | 玩家在哪裡用 | 伺服器做什麼 |
| --- | --- | --- |
| 名稱過濾 | 改島名時 App 先擋；暱稱來自 Google 帳號 | `name_ok()`：不當的暱稱、島名存檔時直接清空（存檔照常成功），不當的玩家 ID 拒絕設定 |
| 檢舉 | 排行榜點別人、好友列的「檢舉」 | `report_player()`：每人每天最多 20 次，同一人同一原因只算一筆 |
| 封鎖 | 同一個對話框的「封鎖」；好友頁最下方「封鎖名單」可解除 | `block_player()`：解除好友、雙方都不能再送好友邀請；App 把對方從排行榜藏起來 |

**處理檢舉**：Admin 帳號在 **設定 → 管理員** 最上面的「玩家檢舉」按「載入」。每一位被檢舉的玩家可以「清除暱稱」「清除島名」或「略過」。清除的名字對那位玩家永久不能再用（存在 `moderated_names`），重新上傳同一個名字會被清空。

**增加過濾字詞**：

```sql
insert into public.banned_words (word) values ('新的字') on conflict do nothing;
```

App 裡也有一份同樣的清單（`domain/Moderation.kt` 的 `NameFilter`），讓玩家改島名時馬上知道不能用；兩邊不一致時以伺服器為準，單元測試會檢查伺服器的字 App 也擋得到。

## 13. 問題回報、建議回饋、在 App 裡看閃退紀錄（0.60.13 起）

SQL Editor 執行 [`feedback.sql`](feedback.sql)（要先跑過 `schema.sql`、`roles.sql`、`crash_reports.sql`；可重複執行，已在 PostgreSQL 16 實測）。

| 誰 | 在哪裡 | 做什麼 |
| --- | --- | --- |
| 玩家（登不登入都可以） | **設定 → 關於 → 問題回報／建議回饋** | `send_feedback()`：每支手機每天最多 10 則，全體每小時 500 則；問題回報可以附上最近一次閃退紀錄 |
| Admin | **設定 → 管理員 → 回報與閃退紀錄** | `admin_feedback()` 看回報、`admin_set_feedback_done()` 標記已處理；`admin_crashes()` 看最近 90 天的閃退紀錄，同一種閃退合併計數 |

回報存在 `feedback` 表，保留一年；有登入的玩家刪除帳號時一起刪除。

**線上的表跟這份檔案不一樣時**（2026-11-12 發生過：線上的 `feedback` 少了 `android`、`done` 等欄位，管理員頁面顯示「column f.android does not exist」）：`create table if not exists` 遇到已經存在的表會整段跳過，所以 `feedback.sql` 和 `crash_reports.sql` 在建表後面加了一串 `add column if not exists`，重跑就會補上缺的欄位，已有的不動。查目前的欄位：

```sql
select table_name, column_name, data_type from information_schema.columns
 where table_schema = 'public' and table_name in ('feedback', 'crash_reports') order by table_name, ordinal_position;
```直接用 SQL 看也可以：

```sql
select created_at, kind, body, app_version, device, done from public.feedback order by created_at desc limit 50;
```

## 13a. 安全修正（2026-11-12，必跑）

跑 [`security_fixes.sql`](security_fixes.sql)（可重複執行）：

1. 收回 `saves`、`save_history` 的直接寫入權限，存檔只能走 `save_game`。以前可以直接把自己的存檔改成 Lv100、`flagged = false`。
2. 停用 `test1`～`test3` 測試兌換碼（`test_codes.sql` 現在插入時就是停用的）。
3. 忘記密碼答錯鎖定逐級加長：每連續錯 5 次鎖一次，依序 15 分鐘、1 小時、1 天，第 20 次起 7 天；答對才歸零。玩家真的忘記答案時，要手動解鎖：`update public.account_recovery set failed = 0, total_failed = 0, locked_until = null where user_id = (select id from public.profiles where username = '帳號');`

使用者在 2026-11-12 跑過第 1、2 點；第 3 點要另外跑（整份重跑也可以）。

## 14. 之後要做的事

- 付款：Google Play Billing 拿到 purchase token → 呼叫一個 Edge Function → Function 用 Google Play Developer API 驗證，寫進 `purchases`，回傳要發的東西。App 的首購折扣（`FirstPurchase`）改用 `purchase_discount_percent()` 的結果，才不會換手機就重新享有首購價。


## 主題通行證（1.0.0）

App 讀 `pass_themes_now()`（這個月和下個月已發布的主題）。SQL 在管理後台的 repo：`Luarvex-Admin/sql/pass_themes.sql`，在 `admin_web.sql` 之後執行。沒執行的話 App 用內建主題（`domain/PassThemes.kt`，每個月一個）。過季限定建築的會員購買在 App 本機記帳（`BUY_<建築>`，扣鑽石），不需要新的 SQL。

## 滿意度問卷（1.0.0）

App 讀 `my_surveys()`、送 `submit_survey(id, answers)`。SQL 在 `Luarvex-Admin/sql/surveys.sql`（`ops.sql`、`admin_web.sql` 之後）。沒執行的話 App 不顯示問卷。

## 讀書室（1.0.0）

SQL Editor 執行 [`study_rooms.sql`](study_rooms.sql)（要先跑過 schema.sql、moderation.sql、ops.sql）；可重複執行。

- 任何登入的玩家都能開讀書室（每天最多 10 間），拿到 6 碼代碼（可以用「分享代碼」傳給朋友）；最多 8 人，不用是好友。每個人同時只在一間，最後一個人離開時讀書室關閉。
- App 開著時每 30 秒（讀書室頁面上每 10 秒）回報自己在專注、暫停還是休息，同時讀回房間；被停權的人會被移出。互相封鎖的人看不到對方。
- 完成專注時，其他人一起專注的時間超過一半：經驗 +10%（App 端計算）。
- 房主可以請人離開（對方之後仍可用代碼再加入）。
- 沒跑這支 SQL 時，開或加入讀書室會顯示錯誤，其他功能不受影響。

沒有邀請連結或 QR code：讀書室、團隊用 6 碼代碼加入，好友用玩家 ID。
- 副本平衡（1.0.6）：SQL Editor 執行 [`raid_balance.sql`](raid_balance.sql)，再執行一次 [`team_card_sub.sql`](team_card_sub.sql)（要先跑過 `teams.sql`；兩份都可重複執行，已在 PostgreSQL 16 實測）。副本血量約為原本的 1.75 倍（`raid_spec`，和 App 的 `RaidCatalog.kt` 一樣由 `tools/raids/gen_raids.py` 產生）；打倒後自己要打出總血量 5%（`raid_full_need`）才拿完整獎勵，不到的拿安慰獎。
- Admin 無限資源附群島月卡（1.0.8）：SQL Editor 執行 [`admin_unlimited_card.sql`](admin_unlimited_card.sql)（要先跑過 `teams.sql`、`ops.sql`；可重複執行，已在 PostgreSQL 16 實測）。管理後台替 admin 開「無限資源」時，他所在的團隊也有群島月卡（關掉就沒了）；島主月卡和豪華通行證由 App 自己給。
