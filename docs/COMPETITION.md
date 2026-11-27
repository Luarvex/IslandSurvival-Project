# 競賽版（`competition` 分支）

2026-11-10 建立。參加「2026 全國 AI 專題創意競賽」用的版本。

## 為什麼要分開

競賽須知寫明：「參賽作品達『商品化』或『量產』階段」會被取消參賽及得獎資格，參賽切結書第二點也要擔保「參賽作品未達『商品化』或『量產』階段」。所以參賽版本拿掉所有營利與上架相關的功能。比賽結束後，正式版要把營利功能留著、上架 Google Play，所以兩邊用分支分開：

| 分支 | 用途 |
| --- | --- |
| `competition` | 參賽版。比賽期間的新功能、修正都在這裡做 |
| `main` | 正式版（含付費、上架準備）。比賽期間不動 |

## 競賽版拿掉了什麼

這些改動都在訊息開頭是 **`Competition build:`** 的 commit 裡（第一個是 `5186068`），比賽後合併回 `main` 時要跳過它們（見下一節）。

| 類別 | 拿掉的東西 |
| --- | --- |
| 真錢付費 | 鑽石儲值、金幣儲值、10 種付費禮包、首購 75 折／第二次 8 折、結帳頁（`CheckoutScreen`）、模擬付款與 Google Play Billing（`Billing.kt`、`PlayBilling.kt`、`billing-ktx` 相依套件）、商品清單（`PlayProducts`）、伺服器付款驗證（`docs/supabase/functions/verify-purchase/`） |
| 島主月卡 | 月卡本身、每日會員禮包、會員加成（XP／金幣 +20%、飢餓變慢、礦坑加倍、道具 8 折、修復半價、升級禮變多、每日首次完成多回 HP）、島嶼和商店上的會員徽章 |
| 會員限定建築 | **改成一般建築**：57 款照原價用金幣購買；名稱有「會員」的 15 款改成「榮耀」（例如「會員神殿」→「榮耀神殿」）。enum 名稱沒改，存檔相容 |
| 豪華通行證 | 付費的第二軌獎勵整個拿掉，月通行證只剩一軌（原本的免費軌） |
| 付費送禮 | 送好友月卡、豪華通行證。免費送禮（金幣、鑽石、隨機禮包，每天 1 次）保留 |
| 身份組 Glory | 拿掉（它的福利就是免費豪華通行證）。伺服器回傳 `glory` 時當成一般 |
| 廣告 | 模擬的看廣告領獎勵 |
| 上架 | `store` 建置類型（AAB、上傳金鑰簽章、`src/store/AndroidManifest.xml`）、CI 的 Google Play bundle 步驟、`docs/play/`（商店資訊、隱私權政策、服務條款、商品與定價、資料安全、權限說明）、`docs/LAUNCH_PLAN.md`、README 的付款截圖 |

0.60.8 起刪除了 GitHub App 內更新（準備上架 Google Play：Play 不允許 App 自己更新），更新只走 Google Play。GitHub 上的 `competition-v…` pre-release 要手動下載安裝。

保留的：遊戲內貨幣（金幣、鑽石，都從遊戲裡賺：專注、任務、星期一礦坑、升級、通行證）、鑽石建築、帳號與雲端存檔、好友、排行榜、禮包碼、推薦碼、Google Play 應用程式內更新。

**資料庫沒有改**：Room 的 `player.subscriptionUntilMs` 欄位還在（不再讀寫），schema 版本不變，所以競賽版和正式版的存檔可以互相覆蓋安裝。Supabase 的 SQL（`docs/supabase/*.sql`）也沒改，兩個版本共用同一個後端；伺服器上的 `purchases` 表等，競賽版不會用到。

## 比賽期間在競賽版新增的功能（合併回 `main` 時要帶過去）

0.60.0（見 [`releases/competition-0.60.0.md`](releases/competition-0.60.0.md)）：系統 App 不封印、自動存檔與離線上傳（`platform/AutoSave.kt`、`CloudUploadJob`）、參觀好友有日夜布景、底部「我的」分頁、排行榜島嶼面積（**伺服器要執行 [`supabase/leaderboard_land.sql`](supabase/leaderboard_land.sql)**）、動物直接放到島上、攤位營業互動（`StallService`）、20 個新成就。

0.60.1：攤位改成每個攤位一條進度條（`StallRules`、`StallGame`、`GameRepository.stalls()`／`runStall()`），進度從完成的專注紀錄算出來，不用改資料庫；能營業的攤位數跟土地大小走。

0.60.8：刪除 GitHub App 內更新與 `REQUEST_INSTALL_PACKAGES`（`main` 的測試版還有，合併時刪掉 `Updater.kt`、`UpdateCard.kt` 和相關程式，`store` 建置類型本來就沒有）；「先不登入」會記住（`CloudStore.playsOffline`）；玩家資料列不見時補回而不是閃退（`GameRepository.player()`）；封印畫面在小螢幕、大字體時可捲動；送審文件放回 `docs/play/`（依競賽版內容改寫，合併時以 `main` 的為準）。

0.60.9：Game Over（`domain/GameOver.kt`：HP 從 1 以上掉到 0 時等級 −1、經驗值回到該級起點；`Settlement.compute` 和 `GameRepository.applyHunger` 都會判斷，畫面是 `ui/GameOverOverlay.kt`）；商店依等級揭曉（`domain/ShopReveal.kt`：高 2 級以上顯示「？」，下一級半透明）。

0.60.10：8-bit 背景音樂與音效（`tools/chiptune.py`、`generate_music.py`、`generate_sfx.py` 產生 `res/raw/bgm_*.ogg`、`sfx_*.ogg`；播放 `platform/Music.kt`，曲目選擇 `ui/MusicChoice.kt`；每個按鈕的嗶聲 `ui/ButtonSounds.kt`，掛在主畫面和每個對話框、底部選單的 modifier 上；`UiPrefs.music` 開關）。

0.60.11～0.60.21（各版說明見 `releases/competition-0.60.*.md`，程式位置見 `HANDOFF.md` 4.6、4.7）：試聽音樂與音效（管理員）；檢舉、封鎖、名稱過濾（**伺服器要執行 [`supabase/moderation.sql`](supabase/moderation.sql)**）；隱私權政策連結與敏感權限說明；問題回報、建議回饋與管理員看閃退（**[`supabase/feedback.sql`](supabase/feedback.sql)**）；沒有 Google 服務時改用瀏覽器登入；島民依領土增加、輪流出門回家；三種桌面小工具；動物不倒退走；琥珀色為預設主題；**中英文**（`domain/I18n.kt`，0.60.21）。合併回 `main` 時，`main` 新增的文字也要寫成 `tr(...)`／`Txt(...)`。

0.80.0（見 [`releases/competition-0.80.0.md`](releases/competition-0.80.0.md)）：互動式新手教學與嚮導小燈（`ui/Tutorial.kt`、`domain/Leisure.kt` 的 `Guide`；伺服器重新下發 **[`supabase/tutorial.sql`](supabase/tutorial.sql)**）、摯友與鄰居島、幫忙蓋、島嶼留言板（`domain/Neighbors.kt`、`ui/NeighborsUi.kt`；**[`supabase/neighbors.sql`](supabase/neighbors.sql)**）、NPC 阿潮的島、釣魚、每日島上事件、島民好感度（`domain/Leisure.kt`、`ui/LeisureUi.kt`）。都不碰付費，合併回 `main` 時整包帶過去。

0.80.1～0.80.6（各版說明見 `releases/competition-0.80.*.md`，程式位置見 `HANDOFF.md` 4.16、4.17）：每日幸運轉盤（`domain/Wheel.kt`、`ui/WheelUi.kt`）、釣魚小遊戲（`FishFight`）、專注子分類（`ui/FocusPickerUi.kt`、`domain/Stats.kt`）、管理員回覆回報與處理謝禮（**[`supabase/feedback_replies.sql`](supabase/feedback_replies.sql)**，`domain/Feedback.kt`、`ui/FeedbackUi.kt`）、鄰居一次只看一座島（`IslandTab`）、10 種每日事件小遊戲（`ui/EventUi.kt`）、島民與 NPC 改名、「今日」分頁改名「任務」。全部不碰付費。

0.80.7～0.80.10（見 `releases/competition-0.80.*.md`）：專注通知的分鐘數對齊倒數；拿掉 Play 提醒的已淘汰無邊框設定；新手教學改成聚光燈指引（`ui/Coach.kt`）；友誼等級（`domain/Bonds.kt`、好友頁，**伺服器要執行 [`supabase/bonds.sql`](supabase/bonds.sql)**，新的收藏建築「友誼長椅」「友誼之樹」）。全部不碰付費，合併回 `main` 時整包帶過去。

合併時要特別看：攤位的 `StallRules`／`StallGame`／`runStall` 取代了正式版的 `HarvestRules`／`collectHarvest`（正式版的 `harvestCoins` 收銀台在競賽版只剩一次性的 `cashOldTill`）；`GameRepository.buyAnimal` 呼叫的 `buyBuilding` 在正式版有會員檢查；`MeTab` 的設定分組沿用 `SettingsSection`。

## 比賽後合併回 `main`

**2026-11-27 已照下面的做法合併成 `main` 的 1.0.0**（見 [`releases/1.0.0.md`](releases/1.0.0.md)）。之後 `competition` 若還有修正要帶回 `main`，直接 `git merge origin/competition` 即可（拿掉營利的 commit 已經記為合併過）。

目標：把比賽期間在 `competition` 做的**新功能和修正**合併進 `main`，但**不要**把「拿掉營利」也帶過去。

做法：先讓 `main` 把最後一個 `Competition build:` commit（以及它之前的所有 commit）記成「已合併、但內容不採用」，再正常合併 `competition`。這樣只會帶進那之後的 commit。

```bash
git fetch origin main competition
git checkout main
strip=$(git log origin/competition --grep '^Competition build:' --format=%H -1)
git merge -s ours "$strip" -m "Record the competition strip as merged without applying it"
git merge origin/competition
```

- `strip` 是最後一個拿掉營利的 commit；合併前先 `git log -1 "$strip"` 確認找對了。
- 第一個 `merge -s ours`：只記錄合併關係，`main` 的檔案一個都不變（營利功能留著）。
- 第二個 `merge`：帶進比賽期間的新 commit。改到被拿掉的程式附近（例如 `ShopTab.kt`、`GameViewModel.kt`、`PassUi.kt`）時可能會有衝突，以 `main` 的營利功能為準、把新功能加上去。
- 合併後跑完整測試（`./gradlew :app:testDebugUnitTest :app:assembleRelease`），再照 `docs/HANDOFF.md` 第 3 節發版。

比賽期間的注意事項：

- 新功能的 commit 不要和「拿掉營利」混在一起。之後如果還有營利相關的東西要拿掉，**緊接著**（在任何新功能 commit 之前）再加一個 `Competition build:` 開頭的 commit；如果已經有新功能 commit 了，合併回 `main` 時要另外把那個 commit `git revert` 掉。
- 寫新功能時避免依賴競賽版才有的改動（例如 `ItemRules.price(item)` 少了會員參數、`LevelRewards.gift(level, seed)` 少了 `member`），否則合併回 `main` 時要多改一些呼叫的地方。
- 發競賽版：改 `app/build.gradle.kts` 的 `versionName`（`versionCode` 自動算成 A×10000 + B×100 + C；A 或 B 變了的版本會強制所有人更新），新增 `docs/releases/competition-<版本>.md`，推到 `competition`。CI 會建置、測試、跑模擬器冒煙測試，然後發 `competition-v<版本>` pre-release（從推送到出現約 10 分鐘）。版本號沒變的推送不會發版。
- 合併回 `main` 時，`app/build.gradle.kts` 的版本號會衝突，以 `main` 接下來要發的版本為準（`versionCode` 要比兩邊發過的都大）。

## 參賽資料

- 報名截止：115/12/01 23:59:59（Google 表單）
- 初賽：115/12/11（作品初審、作品說明書初審、線上展示）
- 決賽：115/12/19（現場展示與評選，至少 1 名隊員到場報告）
- 要交：參賽切結書（PDF，1MB 以內）、學生證、作品說明書（官方範本）、影片連結文件（影片 2～3 分鐘）
- 作品說明書若用了生成式 AI 工具或第三方素材，要揭露使用方式與來源
- 不得使用中國或中資來源的開源模型、API、MCP
- 競賽網站：<https://phpweb4.nutn.edu.tw/ilt/wordpress/?page_id=4308>
