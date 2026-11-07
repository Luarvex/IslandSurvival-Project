# 開啟 Google Play 付款（0.55.0 起程式已備好，預設關閉）

App 和伺服器的程式都寫好了，但商店版預設**不賣任何東西**。照下面做完、在內部測試軌道測過，再打開。
**金鑰（服務帳戶 JSON）只放在 Supabase 的 Secrets，不要放進 repo，也不要貼給任何人。**

## 運作方式

1. 玩家按購買 → App 開 Google Play 付款畫面（購買要先登入 Google 帳號，付款綁在帳號上）。
2. 付款成功 → App 呼叫 Supabase Edge Function `verify-purchase`。
3. 它用服務帳戶問 Google 這筆付款是不是真的，再檢查折扣是否合理（首購 75 折只能第一次、第二次 8 折；島主月卡的儲值 8 折不限），記到 `purchases` 表。
4. 伺服器說 OK，App 才發東西，再告訴 Google「已發放」（consume）。
5. 中途斷線或 App 被關掉：下次打開 App 會自動補發。伺服器始終不 OK 的付款，Google 會在 3 天後自動退款。

所有商品都是**一次性、消耗型**（月卡也是：買一次 30 天，不自動續訂）。首購 75 折、第二次 8 折、會員儲值 8 折各有**獨立的商品 ID**（Play 不能依玩家改價格）。

## 步驟

### 1. Play Console 建立商品

照 [`products.md`](products.md) 逐一建立（營利 → 產品 → 應用程式內產品）。**商品 ID 和價格要完全一樣**。
如果 Play 不接受某個價格（低於最低價），告訴我，我改那個商品的折扣價。

### 2. 服務帳戶（讓伺服器能問 Google）

1. Google Cloud Console（和 Google 登入同一個專案即可）→ IAM 與管理 → 服務帳戶 → 建立服務帳戶，名稱例如 `play-verify`，不用給專案角色。
2. 進入該服務帳戶 → 金鑰 → 新增金鑰 → JSON，下載。**這個檔案就是密碼**，自己保管。
3. 同專案啟用「Google Play Android Developer API」。
4. Play Console → 使用者和權限 → 邀請新使用者 → 填服務帳戶的 email → 應用程式權限選本 App，勾「查看財務資料」與「管理訂單和訂閱」。

### 3. 部署 Edge Function

Supabase 後台 → Edge Functions：

1. **Secrets** 新增 `GOOGLE_SERVICE_ACCOUNT_JSON`，值貼上整個 JSON 檔內容。
2. 新增函式 `verify-purchase`，把 `docs/supabase/functions/verify-purchase/` 裡的 `index.ts`、`rules.ts`、`catalog.json` 三個檔案放進去，部署。
   - 用 Supabase CLI 的話：把資料夾複製到 `supabase/functions/verify-purchase/`，執行 `supabase functions deploy verify-purchase`。
3. 「Verify JWT」保持開啟（只有登入的玩家能呼叫）。

### 4. 打開開關

1. `gradle.properties` 加一行 `playBilling=true`（或告訴我，我推一版）。商店版就會用 Google Play 付款、顯示購買按鈕。
2. Supabase SQL Editor（重新跑過 `friends.sql` 之後）：

   ```sql
   update public.app_settings set value = 'on' where key = 'verify_purchases';
   ```

   之後付費送禮也必須是伺服器確認過的付款。

### 5. 內部測試

Play Console → 測試 → 內部測試：上傳 AAB、把自己加成「授權測試人員」（設定 → 授權測試），測試付款不會真的扣款。每一種商品至少買一次，確認：

- 東西有發、`purchases` 表有一筆。
- 付款中途關掉 App，再打開會補發。
- 首購 75 折只出現在第一次。

## 還沒做的（之後可以加）

- 退款同步：玩家在 Google 退款後，目前不會自動扣回。可以接 Play 的「即時開發人員通知（RTDN）」或定期查「已作廢的購買」API。
- 月卡改成真正的自動續訂訂閱。
