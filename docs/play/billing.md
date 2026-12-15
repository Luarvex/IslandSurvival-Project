# 開啟 Google Play 付款（0.55.0 起程式已備好，預設關閉；1.0.0 月卡改成訂閱）

App 和伺服器的程式都寫好了，但商店版預設**不賣任何東西**。照下面做完、在內部測試軌道測過，再打開。
**金鑰（服務帳戶 JSON）只放在 Supabase 的 Secrets，不要放進 repo，也不要貼給任何人。**

## 運作方式

1. 玩家按購買 → App 開 Google Play 付款畫面（購買要先登入 Google 帳號，付款綁在帳號上）。
2. 付款成功 → App 呼叫 Supabase Edge Function `verify-purchase`。
3. 它用服務帳戶問 Google 這筆付款是不是真的，再檢查折扣是否合理（首購 75 折只能第一次、第二次 8 折；島主月卡的儲值 8 折不限），記到 `purchases` 表。
4. 伺服器說 OK，App 才發東西，再告訴 Google「已發放」（一次性商品 consume，訂閱 acknowledge）。
5. 中途斷線或 App 被關掉：下次打開 App 會自動補發。伺服器始終不 OK 的付款，Google 會在 3 天後自動退款。

除了島主月卡，所有商品都是**一次性、消耗型**。首購 75 折、第二次 8 折、會員儲值 8 折各有**獨立的商品 ID**（Play 不能依玩家改價格）。

**島主月卡（1.0.0 起）是每月自動續訂的訂閱**：

- 每月 NT$250，第一次訂閱的人第一個月 NT$188（Play 的 `welcome` 優惠，Play 自己判斷資格）。
- 每次扣款（第一個月、每次續訂）伺服器記一筆 `purchases`（`purchase_token` 是「訂閱 token#訂單編號」），App 打開時會問 Google Play 有沒有新的續訂，有就延長會員並送續訂道具，每筆訂單只發一次。
- 玩家在 Google Play 取消：會員維持到這期結束，之後不再扣款。App 的月卡頁有「管理訂閱」按鈕，直接開 Google Play 的訂閱頁。
- 送朋友月卡（`gift_membership`）仍是一次性商品：30 天、不續訂。

## 步驟

### 1. Play Console 建立商品

照 [`products.md`](products.md) 逐一建立（營利 → 產品 → 應用程式內產品）。**商品 ID 和價格要完全一樣**。
如果 Play 不接受某個價格（低於最低價），告訴我，我改那個商品的折扣價。

#### 島主月卡訂閱

營利 → 產品 → **訂閱** → 建立訂閱：

1. 產品 ID：`island_membership`，名稱「島主月卡」。
2. 新增基本方案：ID `monthly`，類型「自動續訂」，帳單週期「每月」，寬限期 7 天（預設即可），價格：台灣 NT$250（其他國家可以不開放）。啟用。
3. 在 `monthly` 底下新增優惠：ID `welcome`，資格「新客戶取得 → 從未訂閱過這個訂閱」，階段「單次付款 → 1 個月、NT$188」。啟用。
4. 「訂閱權益」可以寫：會員福利、每月豪華通行證、每日會員禮包。

#### 群島月卡訂閱（1.0.1）

營利 → 產品 → **訂閱** → 建立訂閱：

1. 產品 ID：`archipelago_card`，名稱「群島月卡」。（1.0.0 的一次性 `team_card` 不再販售，已經建立的話可以停用。）
2. 新增基本方案：ID `monthly`，類型「自動續訂」，帳單週期「每月」，寬限期用預設，價格：台灣 NT$400。啟用。
3. 不用建優惠。
4. 「訂閱權益」可以寫：全隊每月豪華通行證、團隊人數上限 20、副本金幣加成。

規則：一個人訂閱，全隊享有。付款的人離開團隊、被踢出或團隊解散時，伺服器（Edge Function `team-cards`）會向 Google 取消續訂，月卡用到他最後付費的那一期結束，不會退款，也不會算給他之後加入的團隊。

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
- 訂閱月卡：第一次是 NT$188，月卡頁顯示「下次續訂」和「管理訂閱」。測試帳號的訂閱每 5 分鐘續訂一次（Play 的測試加速），過幾分鐘重開 App 應該跳出「島主月卡續訂」並收到續訂道具；在 Play 取消後會員留到期滿。

## 還沒做的（之後可以加）

- 退款同步：玩家在 Google 退款後，目前不會自動扣回。可以接 Play 的「即時開發人員通知（RTDN）」或定期查「已作廢的購買」API。
- 訂閱的退款／撤銷也是手動處理（後台「購買紀錄」標記退款）；續訂失敗（帳戶保留、暫停）時 App 不會延長會員。
