# Google Play 送審準備

這個資料夾是送審要用的文件。0.60.8 時依比賽版寫（沒有付款、沒有廣告）；**1.0.0 起有 Google Play 付款和 AdMob 獎勵廣告**，`store-listing.md`、`content-rating.md`、`data-safety.md` 已照 1.0.0 更新，送審前照這幾份重填 Play Console。

| 文件 | 用途 |
| --- | --- |
| [`privacy-policy.md`](privacy-policy.md) | 隱私權政策，要發布成公開網頁 |
| [`account-deletion.md`](account-deletion.md) | 刪除帳號說明，要發布成公開網頁 |
| [`data-safety.md`](data-safety.md) | 「資料安全性」表單怎麼填 |
| [`permissions.md`](permissions.md) | 權限說明、前景服務聲明與示範影片腳本、審查備註 |
| [`content-rating.md`](content-rating.md) | 內容分級問卷、目標對象、其他「應用程式內容」項目 |
| [`store-listing.md`](store-listing.md) | 商店資訊文字與圖片素材 |

## App 已經準備好的（0.60.8）

| 項目 | 狀態 |
| --- | --- |
| 更新 | **只從 Google Play 更新**（Play 應用程式內更新，A 或 B 變了強制更新）。GitHub 自動更新已刪除，也拿掉「安裝未知應用程式」權限（`REQUEST_INSTALL_PACKAGES`） |
| 付款、廣告 | 1.0.0 起：Google Play 付款（商品見 `products.md`，伺服器用 `verify-purchase` 驗證）；AdMob 獎勵廣告（`gradle.properties` 的 `admobAppId`、`admobRewardedId` 填了正式版才有） |
| 測試工具 | 只有 Admin 帳號看得到（伺服器 `profiles.role = 'admin'`，玩家改不了）。**不要提供 Admin 帳號給審查人員** |
| 帳號 | Google 登入；不登入也能完整遊玩（登入頁「先不登入，直接玩」） |
| 刪除帳號 | 我的 → 設定 → 帳號與雲端存檔 → 刪除帳號（伺服器 `account_delete.sql`） |
| 使用者產生內容 | 暱稱、島名、玩家 ID 有字詞過濾；排行榜與好友頁可以 **檢舉**、**封鎖**；Admin 在 設定 → 管理員 處理檢舉。伺服器要先跑 `docs/supabase/moderation.sql` |
| 閃退回報 | 匿名；第一次設定時詢問，同意才傳（0.70.1 起），之後可在 我的 → 設定 → 關於 更改；Admin 在 設定 → 管理員 → 回報與閃退紀錄 看 |
| 問題回報、建議回饋 | 我的 → 設定 → 關於，送到伺服器（`docs/supabase/feedback.sql`），不用登入 |
| 隱私權政策連結 | 我的 → 設定 → 關於 → 隱私權政策，開啟 <https://luarvex.com/products/islandsurvival/privacy/>（Cloudflare Pages，repo DynityTW/Luarvex-Website 的 products/islandsurvival/privacy/；第 9 節是刪除帳號說明）（`gradle.properties` 的 `privacyPolicyUrl`）。服務條款 <https://luarvex.com/products/islandsurvival/terms/>（同一個網站 repo，`termsUrl`），關於頁和登入按鈕下方都有連結（0.85.6） |
| 使用情況存取的揭露 | 引導頁按「前往設定」會先跳出說明（讀什麼、做什麼用、不上傳），按「同意並前往設定」才開系統設定 |
| Android 版本 | `targetSdk`／`compileSdk` 36 |

## 你要做的（依序）

1. ~~發布公開網頁~~ 已發布：https://luarvex.com/products/islandsurvival/privacy/（隱私權政策，第 9 節是刪除帳號說明）。Play Console 的「隱私權政策」填這個網址，「刪除帳號網址」填 https://luarvex.com/products/islandsurvival/privacy/#delete-account。網頁的內容在 DynityTW/IslandSurvival-Privacy repo 的 `index.html`（0.85.6 起以網頁為準，這裡的 `privacy-policy.md`、`account-deletion.md` 是舊稿）。
2. **上傳金鑰**：做 AAB 時一起處理（上傳金鑰不能用 repo 裡的測試金鑰）。可以讓 GitHub 包 AAB，見下一節。
3. **Play Console**：建立應用程式 → 應用程式內容（照上面的文件填）→ 商店資訊 → 封閉測試（個人開發者帳號要 12 位以上測試者、連續 14 天）→ 正式版送審。
4. **Google 登入**（見下一節）：每一把簽過 App 的金鑰都要在 Google Cloud 有一個 Android OAuth 用戶端，不然從 Play 安裝的版本不能用 Google 登入。

## 用 GitHub 包 AAB（0.60.22 起）

`.github/workflows/build-aab.yml` 用上傳金鑰建置 AAB，不用自己在電腦上包。

**第一次：把上傳金鑰放進 GitHub Secrets**（repo → Settings → Secrets and variables → Actions → New repository secret）：

| Secret | 內容 |
| --- | --- |
| `UPLOAD_KEYSTORE_BASE64` | 上傳金鑰檔轉成 base64：macOS／Linux `base64 -w0 upload.jks`（macOS 用 `base64 -i upload.jks`），Windows PowerShell `[Convert]::ToBase64String([IO.File]::ReadAllBytes("upload.jks"))` |
| `UPLOAD_KEYSTORE_PASSWORD` | 金鑰庫密碼 |
| `UPLOAD_KEY_ALIAS` | 金鑰別名 |
| `UPLOAD_KEY_PASSWORD` | 金鑰密碼 |

金鑰檔本身**不要提交進 repo**，原檔自己另外備份好。

**每次發版**：

1. 改 `versionName`、推到 `competition`（照 `HANDOFF.md` 第 3 節）。**Build AAB 會自己跑**，不用按按鈕（手動的 Run workflow 按鈕只會出現在預設分支 `main` 上的 workflow，競賽期間不動 `main`）。
2. GitHub → Actions → **Build AAB** → 點最新那次執行。還沒設 Secrets 時，它會顯示「No upload key」並略過，不會變紅。
3. 跑完（約 5 分鐘）在那次執行的 Artifacts 下載 `island-survival-aab-<版本>`，解壓縮得到 `.aab`。
4. Play Console → 測試與發布 → 選軌道 → 建立新版本 → 上傳 `.aab`。

workflow 會擋下用測試金鑰簽的 AAB，並在日誌印出簽章的 SHA-1，可以和 Play Console → 應用程式完整性 → 上傳金鑰憑證對照。AAB 只留在 Actions 的 Artifacts（30 天），不會出現在 Releases。

## Google 登入：要登記的三把金鑰

Google 登入會核對「這支手機上的 App 是用哪一把金鑰簽的」。只在 Google Cloud 做，Supabase 和 App 都不用改。

| 金鑰 | 什麼時候用到 | SHA-1 從哪裡拿 |
| --- | --- | --- |
| 測試金鑰 `64:46:C9:D5:D3:54:CF:27:9E:AA:FC:7A:CB:85:EC:6D:73:B5:E0:3E` | GitHub 上的 APK、Android Studio 直接按 Run | 已登記，別刪 |
| 自己的上傳金鑰 | 包 AAB 時選的那把 | Play Console → 應用程式完整性 → 上傳金鑰憑證；或 `keytool -list -v -keystore 金鑰.jks -alias 別名` |
| Play 的應用程式簽署金鑰 | 從 Play（含內部、封閉測試）安裝的版本 | Play Console → 應用程式完整性 → 應用程式簽署金鑰憑證 |

1. Google Cloud（網頁用戶端 ID 開頭是 `136994270154-` 的專案）→ API 和服務 → 憑證（新版：Google Auth Platform → 用戶端）。
2. 建立憑證 → OAuth 用戶端 ID → 類型 **Android**，套件名稱 `com.islandsurvival.app`，貼上 SHA-1。一個用戶端只能填一組 SHA-1，上傳金鑰和應用程式簽署金鑰各建一個。建好的 Client ID 不用抄：App 用的一直是網頁用戶端的 ID。
3. OAuth 同意畫面（新版：目標對象）的發布狀態如果是「測試中」，只有測試使用者能登入：按「發布應用程式」改成正式版（只要信箱和名稱，不用審查）。
4. 等 5～10 分鐘，強制停止 App 再登入。

App 裡不再顯示簽章 SHA-1（0.60.12～0.70.0 在「我的 → 設定 → 關於」最下面，0.70.1 拿掉）；要比對就看上表各金鑰的出處。登入失敗的訊息也會說明是帳號、簽章還是伺服器（Supabase）的問題。

## 送審前最後確認

- [ ] 從 Play（封閉測試）安裝後實際走一遍：Google 登入、先不登入直接玩、專注、封印、雲端存檔、刪除帳號。
- [ ] 至少 2～3 個不同廠牌的手機測過封印。
- [ ] 版本號：正式上架建議用 `1.0.0`。
- [ ] 比賽期間上架可能被認定「商品化」，送審時間請自己對照競賽規定。
