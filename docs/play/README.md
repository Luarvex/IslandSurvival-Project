# Google Play 送審準備

這個資料夾是送審要用的文件，依目前 `competition` 分支的內容寫：沒有付款、沒有廣告、只從 Google Play 更新。
正式版（`main`）有自己的一份 `docs/play/`，比賽後合併時以 `main` 的為準，再把這裡新增的內容補過去。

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
| 付款、廣告 | 沒有 |
| 測試工具 | 只有 Admin 帳號看得到（伺服器 `profiles.role = 'admin'`，玩家改不了）。**不要提供 Admin 帳號給審查人員** |
| 帳號 | Google 登入；不登入也能完整遊玩（登入頁「先不登入，直接玩」） |
| 刪除帳號 | 我的 → 設定 → 帳號與雲端存檔 → 刪除帳號（伺服器 `account_delete.sql`） |
| 使用者產生內容 | 暱稱、島名、玩家 ID 有字詞過濾；排行榜與好友頁可以 **檢舉**、**封鎖**；Admin 在 設定 → 管理員 處理檢舉。伺服器要先跑 `docs/supabase/moderation.sql` |
| 閃退回報 | 匿名，可在 我的 → 設定 → 關於 關閉；Admin 在 設定 → 管理員 → 回報與閃退紀錄 看 |
| 問題回報、建議回饋 | 我的 → 設定 → 關於，送到伺服器（`docs/supabase/feedback.sql`），不用登入 |
| 隱私權政策連結 | 我的 → 設定 → 關於 → 隱私權政策，開啟 <https://fyi100630.github.io/dynity-legal/>（`gradle.properties` 的 `privacyPolicyUrl`） |
| 使用情況存取的揭露 | 引導頁按「前往設定」會先跳出說明（讀什麼、做什麼用、不上傳），按「同意並前往設定」才開系統設定 |
| Android 版本 | `targetSdk`／`compileSdk` 36 |

## 你要做的（依序）

1. **發布兩個公開網頁**：開發者名稱（Dynity）和聯絡信箱（cc20110630@gmail.com）已填進 `privacy-policy.md`、`account-deletion.md`，發布成網頁（最簡單是 Google 協作平台 sites.google.com）。把隱私權政策網址填進 `gradle.properties` 的 `privacyPolicyUrl=`，或告訴我，我改好再發一版。
2. **上傳金鑰**：做 AAB 時一起處理（上傳金鑰不能用 repo 裡的測試金鑰）。
3. **Play Console**：建立應用程式 → 應用程式內容（照上面的文件填）→ 商店資訊 → 封閉測試（個人開發者帳號要 12 位以上測試者、連續 14 天）→ 正式版送審。
4. **Google 登入**：Play 應用程式簽署開啟後，到 Google Cloud 用「應用程式簽署金鑰」和「上傳金鑰」的 SHA-1 各建一個 Android OAuth 用戶端（套件名稱 `com.islandsurvival.app`），不然從 Play 安裝的版本不能用 Google 登入。

## 送審前最後確認

- [ ] 從 Play（封閉測試）安裝後實際走一遍：Google 登入、先不登入直接玩、專注、封印、雲端存檔、刪除帳號。
- [ ] 至少 2～3 個不同廠牌的手機測過封印。
- [ ] 版本號：正式上架建議用 `1.0.0`。
- [ ] 比賽期間上架可能被認定「商品化」，送審時間請自己對照競賽規定。
