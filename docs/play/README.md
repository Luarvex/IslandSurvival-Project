# Google Play 上架清單

整體時程與還差的功能見 [`../LAUNCH_PLAN.md`](../LAUNCH_PLAN.md)。

這個資料夾是送審要用的所有資料。**App 這邊已經做好的**列在第 1 節；**你要在網站上做的**照第 2～6 節的順序做。

## 1. App 已經準備好的（0.49.0，0.54.0 更新）

| 項目 | 說明 |
| --- | --- |
| 商店版建置 | `./gradlew bundleStore` 產生 AAB。CI 每次都會建一份（Actions → 該次執行 → Artifacts → `island-survival-play-aab`） |
| 商店版內容 | 沒有模擬付款（儲值、禮包、月卡、豪華通行證單買都不顯示）、沒有模擬廣告、沒有測試工具、沒有 App 內更新、沒有「安裝未知 App」權限 |
| 權限 | 移除 `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`（Play 限制用途），改帶玩家到系統設定 |
| 帳號 | **只用 Google 登入**（0.49.0 起拿掉帳號密碼註冊、忘記密碼、安全提問）。登入後設定一次**玩家 ID**，好友用它找人 |
| 刪除帳號／重設遊戲資料 | 設定 → 帳號與雲端存檔：刪除帳號（帳號和雲端資料全刪），或重設遊戲資料（只清島嶼和雲端存檔，帳號、好友、推薦碼保留）。伺服器：`docs/supabase/account_delete.sql` |
| 匯出／匯入存檔 | **已移除**（存檔檔案可以被改過再匯入）。換手機改用 Google 登入取回雲端存檔 |
| 回報問題 | 設定 → 關於 → 回報問題：附上版本、機型、最近一次閃退紀錄，玩家自己選擇用什麼 App 傳 |
| 隱私權政策連結 | 設定 → 關於 → 隱私權政策（`gradle.properties` 的 `privacyPolicyUrl` 填了才會出現） |
| Android 版本 | `targetSdk`／`compileSdk` 36（Android 16），符合新 App 的目標 API 規定（0.54.0） |
| 閃退回報 | 閃退後下次開啟自動傳一份匿名紀錄到 Supabase（可在設定 → 關於關閉；`docs/supabase/crash_reports.sql`） |
| 防作弊 | 伺服器標記不合理的存檔（不上排行榜、不能送免費禮物）；免費禮物限註冊滿 3 天、Lv5 以上 |
| 服務條款 | 草稿 [`terms-of-service.md`](terms-of-service.md)，開始收費前要填資料並確認 |
| Google Play 付款 | 程式和伺服器驗證都寫好了，預設關閉；開啟步驟見 [`billing.md`](billing.md)，商品清單見 [`products.md`](products.md)（0.55.0） |
| 推薦碼 | 新的 Google 帳號第一次登入時在登入頁填邀請碼（伺服器只接受建立 1 小時內的帳號）；每個 Google 帳號只算一次、不能填自己的；滿 2 人 100 鑽石，之後每人 75，沒有上限（`docs/supabase/referral.sql`） |

測試版（GitHub pre-release 的 APK）**照舊**有模擬付款、廣告和測試工具，方便測試。

## 2. Supabase（5 分鐘）

SQL Editor 依序執行（都可以重複跑）：

1. `docs/supabase/schema.sql`（0.54.0 防作弊：存檔標記、只保留 3 個舊版本）
2. `docs/supabase/friends.sql`（0.52.0 送禮、0.54.0 免費禮物門檻）
3. `docs/supabase/social.sql`（排行榜、好友專注紀錄）
4. `docs/supabase/crash_reports.sql`（匿名閃退紀錄）
4b. `docs/supabase/gift_codes.sql`（禮包碼）
5. `docs/supabase/account_delete.sql`（刪除帳號、重設遊戲資料）
6. `docs/supabase/referral.sql`（推薦碼、玩家 ID）
7. **Authentication → Sign In / Providers → Email**：關掉（不再用帳號密碼登入）。舊的帳號密碼帳號會登入不了，要改用 Google 登入

`roles.sql` 之前跑過就不用再跑；`account.sql` 已經不需要。

## 3. 發布兩個公開網頁（Play 規定要網址）

要公開的是 [`privacy-policy.md`](privacy-policy.md) 和 [`account-deletion.md`](account-deletion.md)。

1. 把兩份文件裡的 **〈開發者名稱〉、〈聯絡信箱〉** 換成真的。聯絡信箱會公開，建議另開一個專用信箱。
2. 發布成網頁，最簡單的是 **Google 協作平台（sites.google.com）**：新增網站 → 兩個頁面各貼一份 → 發布，拿到兩個網址。也可以用 Notion 的「發布到網路」。
3. 把隱私權政策網址填進 `gradle.properties` 的 `privacyPolicyUrl=`，告訴我，我推一版讓 App 裡也有連結。

## 4. 上傳金鑰（只做一次，**金鑰要自己保管好，不要放進 repo**）

在自己電腦（有裝 Java 就有 keytool）：

```bash
keytool -genkeypair -v -keystore upload.jks -alias upload -keyalg RSA -keysize 2048 -validity 10000
```

然後二選一：

- **讓 CI 幫你簽**：GitHub repo → Settings → Secrets and variables → Actions → New repository secret，新增四個：
  - `UPLOAD_KEYSTORE_BASE64`：`base64 -w0 upload.jks` 的輸出（Mac 用 `base64 -i upload.jks`）
  - `UPLOAD_STORE_PASSWORD`、`UPLOAD_KEY_PASSWORD`：剛剛設的密碼
  - `UPLOAD_KEY_ALIAS`：`upload`
  之後每次 CI 的 `island-survival-play-aab` 就是簽好的。
- **自己電腦建置**：專案根目錄建 `keystore.properties`（已在 .gitignore）：
  ```
  storeFile=upload.jks
  storePassword=…
  keyAlias=upload
  keyPassword=…
  ```
  再跑 `./gradlew bundleStore`。

上傳金鑰弄丟可以向 Google 申請重設，但很麻煩，請備份到安全的地方。

## 5. Play Console（第一次約 1～2 小時）

1. 註冊開發者帳號（play.google.com/console，US$25，個人帳號要驗證身分）。
2. **建立應用程式**：名稱「孤島求生：專注養島」，預設語言「中文（台灣）」，類型「遊戲」，免費。
3. **App 完整性 → Play 應用程式簽署**：使用 Google 產生的金鑰（預設）。完成後在這一頁可以看到 **應用程式簽署金鑰的 SHA-1**：
   - 到 Google Cloud → 憑證 → 再建一個 **Android** OAuth 用戶端：套件名稱 `com.islandsurvival.app`，SHA-1 填這個。不做的話，從 Play 安裝的版本**不能用 Google 登入**。
   - 上傳金鑰的 SHA-1 也建一個，內部測試時用得到。
4. **應用程式內容**（左側選單最下面），每一項照文件填：
   - 隱私權政策：第 3 步的網址
   - 廣告：不含廣告
   - 應用程式存取權、權限：[`permissions.md`](permissions.md)（**前景服務要附影片**，腳本在裡面）
   - 內容分級、目標對象：[`content-rating.md`](content-rating.md)
   - 資料安全性：[`data-safety.md`](data-safety.md)
   - 刪除帳戶：App 內路徑＋第 3 步的網址
5. **主要商店資訊**：文字照 [`store-listing.md`](store-listing.md)，圖片素材也列在裡面。
6. **測試 → 封閉測試**：建立測試群組，加入測試者的 Google 帳號（或用 Google 群組），上傳 AAB，送審。
   - **個人開發者帳號要 12 位以上測試者、連續 14 天**，之後才能申請正式版。越早開始越好。
7. 14 天後：**正式版 → 建立新版本**，送審。第一次審查通常要幾天到一兩週。

## 6. 正式送審前最後確認

- [ ] 用封閉測試的版本（從 Play 安裝）實際走一遍：註冊、Google 登入、專注、封印、雲端存檔、刪除帳號。
- [ ] 至少 2～3 個不同廠牌的手機測過封印（三星、小米、OPPO/realme 差最多）。
- [ ] 測試者回報的閃退都看過（他們用「回報問題」傳來）。
- [ ] 版本號：正式上架建議用 `1.0.0`，跟我說一聲我改。

## 之後再做

- **Google Play 付款**：接好之後商店版才會出現儲值、月卡、豪華通行證。需要在 Play Console 建立商品，並在 Supabase 加收據驗證。上架後可以用更新加上。
- **廣告**：要接真的廣告 SDK（例如 AdMob），資料安全性表單也要改。
