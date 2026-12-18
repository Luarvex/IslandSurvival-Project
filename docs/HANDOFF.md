# 交接筆記

2026-12-14 更新（第 1 節；其他段落多半寫於 0.71.x，以程式碼為準） · 寫給接手的開發者或 Agent。產品規格看 [`PLAN.md`](PLAN.md)，介面規範看 [`DESIGN.md`](DESIGN.md)，每版改了什麼看 [`releases/`](releases/)。這份只寫接手需要知道、但其他文件沒寫或已經過時的事。

## 1. 現況

| 項目 | 狀態 |
| --- | --- |
| 版本 | `1.0.15`（versionCode 10015；2026-12-18 加了 2027 新年動畫，見 4.3 和 [`releases/1.0.0.md`](releases/1.0.0.md) 的 1.0.15）。底下寫的是 1.0.0 正式版（versionCode 10000）的內容：正式版有付費：月卡（自動續訂的 Play 訂閱 `island_membership`，續訂由 App 打開時向伺服器查詢、每筆訂單發一次）、豪華通行證、特別通行證、鑽石（Play Billing 8，伺服器 `verify-purchase` 驗單）；原本排 1.1.0 的讀書室（`study_rooms.sql`）、封印加成、每週回顧、節日問候、Play 評分、訪客備份提醒、66 個成就也都在 1.0.0（見 [`releases/1.0.0.md`](releases/1.0.0.md)）；可選的獎勵廣告（AdMob，玩家自己按才看）；每月主題通行證和 2027 全年 36 款月份限定建築（過季後只有月卡會員能用鑽石買，100／160／240 鑽）。上架步驟見 [`play/`](play/) 和 [`LAUNCH_PLAN.md`](LAUNCH_PLAN.md)。以前的 0.71.x 是 `competition` 分支的競賽版（沒有付費、沒有廣告），見 [`COMPETITION.md`](COMPETITION.md) |
| 發布 | **repo**：程式在 `main`（GitHub 上已改名為 `Luarvex/IslandSurvival-Project`，舊網址 `DynityTW/island-survival` 會轉過去，這個容器的 git 只認舊網址）。管理網站在 `Luarvex-Admin`，官網在 `Luarvex-Website`。推之前一定先 `git pull --rebase`。**Google Play**：1.0.0 要用上傳金鑰簽 AAB（第 3 節）；上架前還要在 Play Console 重填資料安全、內容分級、廣告和廣告 ID 聲明，建立應用程式內商品（含 `pass_special`），填 `admobAppId`／`admobRewardedId`，重新部署 `verify-purchase`。以前：封閉測試軌道「Alpha」（台灣）上過 0.60.x |
| 測試 | 2026-12-14（月卡訂閱、讀書室、成就之後）在 1.0.0 本機實測：133 個測試類別、546 個測試全過，略過 8 個（要設 `ASSET_OUT`、`TOWN_SAVE_OUT` 這類環境變數的產生器）；`lintDebug` 0 個錯誤；`assembleRelease`（含 R8）成功，APK 約 6.7 MB。測試不會連到正式的 Supabase（`CloudConfig.url` 在 Robolectric 裡指向 `offline.invalid`，所以 proxy 會記到連線被拒，正常）。需要 Compose 畫面的流程測試要加 `@RunWith(RobolectricTestRunner::class)` 和 `@Config(qualifiers = "w411dp-h891dp-xxhdpi")`；跟日期有關的用 `PassThemes.testToday` 固定日期 |
| 名稱 | 孤島求生（Island Survival；0.36.0 曾短暫叫「孤島生存」，0.36.1 改回求生）。0.36.0 起套件名稱也從 `com.islandrebirth.app` 改成 `com.islandsurvival.app`，所以 0.36.0 會裝成新的 App；舊存檔檔案（`"app": "islandrebirth"`）仍可匯入，舊帳號密碼帳號（`@users.islandrebirth.app`）登入時會自動改試。Google 登入要在 Google Cloud 為新套件名稱建一個 Android OAuth 用戶端（SHA-1 不變）。簽章金鑰的別名和密碼 `islandrebirth-test` 保留不改，換了 SHA-1 就會變 |
| 真機驗收 | **部分完成**。使用者在 OxygenOS 14（OnePlus）上確認封印可用，並用它錄了前景服務的示範影片；常駐通知一開始看不到，是那支手機的設定問題（使用者自己解決）。0.60.22～0.71.7 大多**還沒在真機上逐項驗**。使用者在真機上看過：0.70.0 的版本號、0.71.x 的專注通知（覺得醜，0.71.2 改）、專注計時圈（開頭結尾 2% 是平的，見 4.14）、小工具（0.71.5 改）、管理員的回報頁（線上資料表少欄位，見 4.14），見第 6 節。以前：使用者在 ColorOS 17 上實測 0.29.0 的封印守護，回報「沒啥毛病」。App 內更新已驗收：使用者用自己的 token 從 0.33.0 在 App 裡更新到 0.33.1，回報成功。PLAN 第 13 節的真機清單還沒逐項勾，其他廠牌、平板和動畫都還沒在真機上看過（見第 6 節） |

開發經過四個 session，彼此沒有同步過筆記：0.11.0～0.15.2、0.16.0～0.28.0、0.28.1～0.30.2，以及 0.31.0～0.32.1（和 0.28.1～0.30.2 同時進行，後來合併：升級動畫用 0.30.0 的版本、HP 用 50 起）。0.33.0～0.33.1（App 內更新）由 0.28.1～0.30.2 那個 session 接著做；原本在分支上編號 0.31.0，推 `main` 時才發現撞號，改從最新 `main` 重新套用。**開工前和推送前都要先 `git fetch origin main`。**

## 2. 在雲端容器裡建置與測試

容器裡沒有 Android SDK，Maven Central 也常回 429（被限流）。每次開新容器都要做一次：

```bash
# 1. Android SDK（compileSdk 是 36，要裝 platform 36；build-tools 35）
mkdir -p /root/android-sdk/cmdline-tools && cd /root/android-sdk/cmdline-tools
curl -sSfLo ct.zip https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip
unzip -q ct.zip && mv cmdline-tools latest && rm ct.zip
yes | latest/bin/sdkmanager --sdk_root=/root/android-sdk "platforms;android-36" "platforms;android-35" "build-tools;35.0.0" "platform-tools"
echo "sdk.dir=/root/android-sdk" > /home/user/game/local.properties   # 已在 .gitignore

# 2. 讓 Gradle 先走 Google 的 Maven Central 鏡像（只放在本機，不要提交）
mkdir -p ~/.gradle/init.d && cat > ~/.gradle/init.d/mirror.gradle <<'EOF'
def mirror = "https://maven-central.storage-download.googleapis.com/maven2/"
beforeSettings { settings ->
    settings.pluginManagement.repositories { maven { url mirror } }
    settings.dependencyResolutionManagement.repositories { maven { url mirror } }
}
EOF

# 3. 測試（Robolectric 的 android-all 也走鏡像）＋截圖
cd /home/user/game
ROBOLECTRIC_REPO_URL=https://maven-central.storage-download.googleapis.com/maven2/ \
SCREENSHOT_DIR=$PWD/build/screenshots ./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease
```

- SDK 安裝約 1～2 分鐘，完整測試加 release 建置約 3～5 分鐘。
- 只跑部分測試：加 `--tests '*TabletScreensTest*'` 這類參數。
- 截圖會輸出到 `SCREENSHOT_DIR`。CI 每次也會把截圖上傳成 `screenshots` artifact（Actions → 該次執行 → Artifacts），可以直接看現在的畫面。README 用的手機截圖縮成 360 px 寬，平板橫放截圖縮成 720 px 寬，放進 `docs/screenshots/`。
- 建置日誌裡會出現一段 ASM 的 `java.lang.NegativeArraySizeException`（`Frame.merge`），不影響結果，結束碼仍是 0，可以忽略。
- GitHub CI 不需要這些設定，它直接連 Maven Central。

## 3. 發布流程

1. 改 `app/build.gradle.kts` 的 `versionName`（競賽版的 `versionCode` 會自動由它算出，見 4.5a）。
2. 新增 `docs/releases/<版本>.md`，CI 會拿它當 release 說明。
3. 更新 `README.md` 的版本行、`docs/PLAN.md` 開頭的版本表，以及這份文件第 1 節。
4. **競賽期間只推 `competition` 分支**（使用者指示，其他分支不要動）；`versionName` 是新的，CI 就發 `competition-v<版本>` pre-release。另一個 session 也會推 `competition`，推之前 `git fetch origin competition`，確認 `origin/competition` 是 HEAD 的祖先，不是就先合併，絕不強制推送。正式版才推 `main`。CI（`.github/workflows/build-apk.yml`）會建置 release APK、跑單元測試、在模擬器跑冒煙測試。`versionName` 是新的才會發 `v<版本>` pre-release，從推送到出現在 Releases 大約 8～12 分鐘。

注意：

- 只改文件、沒改 `versionName` 的推送，CI 照樣會跑，但不會發新版。
- workflow 沒有設 `concurrency`。連續推兩個版本時，兩次 CI 會各自跑完、各自發版，不會互相取消。
- 使用者常在 CI 跑完前就去看 Releases。回報「已推送」和「已發布」要分開說。
- 容器裡沒有 `gh` CLI 可以查 CI。要確認有沒有發版，用 GitHub MCP 的 `actions_list`（`list_workflow_runs`，branch 填 `main`）看 `conclusion`，再用 `list_releases` 看 tag 有沒有出現。
- 推送可能回 `fatal error in commit_refs_rules` 之類的伺服器錯誤，重試後成功，但**那次推送不一定會觸發 CI**（0.45.0 就是：`main` 已更新，Actions 卻沒有新的執行）。推完一定用 `actions_list` 確認有一筆 `head_sha` 是自己 commit 的執行；沒有的話，用 GitHub MCP 的 `actions_run_trigger`（`run_workflow`、`build-apk.yml`、ref `main`）手動觸發，它一樣會發 pre-release。用 `git ls-remote origin refs/heads/main` 確認遠端真的更新了。
- 推送偶爾會遇到 GitHub 回 `Internal Server Error`，退避重試就好。寫重試迴圈時要看 `git push` 的結束碼，不要用 grep 判斷：`[remote rejected] main -> main` 這行也含有「main -> main」。
- 平常只推自己的開發分支。使用者明確說「推 main」時，先 `git fetch origin main` 確認可以 fast-forward；不行的話，表示另一個 session 也在推，先從 `origin/main` 重新套用自己的改動、重新編版本號、重跑測試，再推。
- 強制推送（`--force`、`--force-with-lease`）會被這個環境的權限擋下。開發分支跟遠端分岔時，用 `git merge -s ours origin/<分支>` 把遠端舊歷史接進來（內容以本地為準），就能一般推送。0.33.0 重新套用後就是這樣處理的。
- Build APK 在推 `main`、`competition`、`claude/**` 分支和 `v*` tag 時觸發（只有 `competition` 會發 pre-release）。`ccr-*` 開發分支不會跑 CI，要靠本機測試。查 CI 時 `actions_list` 的 branch 填 `competition`。
- **版本號推出去就算用掉**，不要想著「取消 CI 再沿用同一個版本號」。0.60.23 就是這樣：取消時 CI 已經在發布那一步，`competition-v0.60.23` 照樣發了出去，後面的改動只好改叫 0.60.24。改了內容就換新版本號。

### 3a. Google Play 的 AAB

Play 只收用**上傳金鑰**簽的 AAB，repo 裡的 `test.keystore` 不能用。上傳金鑰在使用者電腦上（`Documents\dynity\key`，PKCS12，別名 **`key0`**，Android Studio 建金鑰時的預設名稱；以前這裡寫 `key` 是錯的，2026-11-14 從 Build AAB 的別名清單確認）。

| 方式 | 現況 |
| --- | --- |
| **Android Studio**（目前用這個） | Build → Generate Signed App Bundle → 選那把金鑰；Android Studio 記得密碼，所以不用知道密碼也能包。產出 `app\release\app-release.aab`，到 Play Console 上傳。2026-11-12 用這個方式上傳 6022 成功，代表這把就是 Play 認得的上傳金鑰 |
| **GitHub Actions「Build AAB」**（`.github/workflows/build-aab.yml`，0.60.22 起） | **0.83.0 起由 Build APK 呼叫（`workflow_call`），不再自己觸發**；同一次執行做出 APK 和 AAB，`competition` 的 pre-release 會同時掛 APK 和 AAB（AAB 失敗或沒有金鑰時只發 APK，並出警告；已發布的版本只會補上缺的 AAB，不會換掉 APK）。推 `competition` 或 `claude/**` 時自動跑：從 Secrets 還原金鑰、先用 Java 檢查三個密碼和別名（約 30 秒，錯了用中文說是哪一格）、再 `bundleRelease`、擋掉測試金鑰簽的 AAB、印出簽章 SHA-1，AAB 放在該次執行的 Artifacts（30 天）。沒設 Secrets 時只提示、不變紅。**目前每次都紅**：`UPLOAD_KEYSTORE_PASSWORD` 不對（使用者忘了密碼，只有 Android Studio 記得）。2026-11-14：使用者從 Android Studio 的 KeePass 資料庫找回密碼並更新 Secrets，金鑰庫密碼通過；別名要填 `key0`（不是 `key`）。檢查失敗時會列出金鑰庫裡的別名（GitHub 會把和 Secret 相同的字遮成 `***`，例如 `***0` 代表 Secret 是 `key`、實際是 `key0`）。手動的 Run workflow 按鈕不會出現，因為 workflow 不在預設分支 `main` 上 |

找回密碼的路：Android Studio 的 Settings → Appearance & Behavior → System Settings → Passwords 如果是 KeePass，設一個主密碼後用 KeePassXC 打開那個 `.kdbx` 就看得到（沒驗過）。找不回來就到 Play Console → 應用程式完整性 → 申請重設上傳金鑰（要幾天）；換了金鑰，GitHub Secrets 和 Google Cloud 的 Android OAuth 用戶端（SHA-1）都要跟著換。**不要叫使用者把密碼或金鑰貼進對話**。

## 4. 技術決策與踩過的坑

### 4.1 建置與測試

| 主題 | 說明 |
| --- | --- |
| Material 3 Expressive | 使用 `material3:1.5.0-alpha18`。從 alpha19 起要求 compileSdk 37 和 AGP 9.1，alpha18 是最後一個支援目前 compileSdk 35 / AGP 8.7.3 的版本，它會把 Compose 拉到 1.11.0-beta02。Expressive API 在 `app/build.gradle.kts` 用 `-opt-in` 全域開啟。等 1.5.0 正式版出來，再一起升 AGP 9 / compileSdk 37。 |
| R8（0.70.0 起） | Play Console 警告「DEX 程式碼最佳化程度低於門檻：模糊化 0%」（期限 2027 年 2 月），所以 release 版開了 `isMinifyEnabled` 和 `isShrinkResources`，規則在 `app/proguard-rules.pro`。App 自己的類別沒有用反射，只多留一條 Credential Manager（Google 登入）的規則；Room、Compose 等函式庫自帶規則。APK 從沒混淆時縮到約 4.6 MB。**debug 版和單元測試不經過 R8**，混淆造成的問題只有 CI 的模擬器冒煙測試和真機測得到；新增會用類別名稱找東西的函式庫（反射、JSON 對應物件）時要補 keep 規則。閃退堆疊會是改過的名字，對照表 `mapping.txt` 在 AAB 裡，Play 會自己還原；GitHub 的 APK 要用 `app/build/outputs/mapping/release/mapping.txt` 配 `retrace`。Google 登入在混淆後還沒有真機驗過 |
| Robolectric 只到 API 35 | 用的是 Robolectric 4.14.1，`@Config(sdk = [36])` 會失敗（"API level 36 is not available"）。所以 Android 16 才有的行為（例如即時更新的 `hasPromotableCharacteristics`，compat 版在 36 以下一律回 false）只能驗通知內容，見 `FocusLiveTest`。要驗 36 就升 Robolectric（4.16 起支援），升級可能動到整套 UI 測試 |
| Lint 關掉一條規則 | `NullSafeMutableLiveData` 的偵測器（跟著新版 lifecycle 進來）在 AGP 8.7 的 lint 會直接崩潰，導致 `assembleRelease` 失敗。App 沒有用 LiveData，所以只關這一條。升 AGP 之後可以試著拿掉。 |
| Robolectric 測試間資料殘留 | 已修好（0.12.0）。`ViewModelProvider.AndroidViewModelFactory` 有一個靜態單例，會一直抓著同一個 JVM 裡第一個測試的 `Application`。`FlowTestBase` 在每個測試開始前用反射把 `_instance` 清成 null（`AppFlowTest.kt`）。 |
| Robolectric 拍不到動畫過程；對話框要用 `shotDialog()` | 對話框是另一個視窗，`shot()` 拍不到，`captureToImage()` 也會逾時。0.70.2 起 `FlowTestBase.shotDialog()` 用 `ShadowDialog.getLatestDialog()` 把對話框畫在畫面上（加半透明遮罩、置中），例如 `0b_crash_consent`。Robolectric 的對話框視窗沒有平台的左右邊距，所以 `AlertDialog` 在截圖裡會頂到邊，真機上不會。波紋進度圈的波動、升級畫面的火花和彈簧效果，Robolectric 也只拍得到某一格靜止畫面。這些都要在真機上看。 |
| 每影格的迴圈要用 infinite 版 | 在 Compose 裡用 `withFrameMillis` 寫無限迴圈，會讓測試的 `waitForIdle` 永遠等不到閒置。要用 `withInfiniteAnimationFrameMillis`（計時圈就是這樣做的）。 |
| `clickable` 會合併子節點 | 整個畫面可點的遮罩（例如升級畫面）會把子節點的 testTag 合併掉，測試要用 `onNodeWithTag(..., useUnmergedTree = true)` 才找得到。 |
| 測試要找空地 | 起始島上本來就有建築。要點地圖放東西的測試，請從「有領土、沒焦土、沒建築」的格子挑（參考 `BuildUndoRedoTest.freeTiles()`），不要寫死座標。 |
| ViewModel 層測試 | `BuildUndoRedoTest` 直接 new `GameViewModel(app)`，用「idle 主執行緒 + 短暫 sleep」的方式等到條件成立。要測依賴 StateFlow 的邏輯時，記得等 Flow 也同步（例如 `vm.inventory.value`），不能只等資料庫。 |
| 測試工具 | `FlowTestBase` 會把 `dev` prefs 的 `tools_visible` 和 `short_sessions` 設成 true，所以截圖裡看得到「1 分（測試）」。實際 App 預設隱藏，見 4.4。 |

### 4.2 封印守護（`platform/Guard.kt`、`platform/Blocker.kt`）

| 主題 | 說明 |
| --- | --- |
| 前景偵測的讀取範圍 | `ForegroundTracker` 以「最新一筆 resumed 事件的時間 − 5 秒」當查詢起點，最多回看 10 分鐘，不跟著時鐘走。以前用「現在 − 2 秒」，ColorOS 晚寫入的事件會被永遠跳過，導致快速回主畫面再打開就能繞過封印（0.29.0 修正；0.28.1 只在分支上，沒有單獨發版）。事件來源抽成 `EventSource`，`ForegroundTrackerTest` 用假資料模擬延遲寫入。 |
| 防止滑掉 App | 封印生效期間（專注中或睡眠時段，待命不算），`RecentsGuard` 用 `AppTask.setExcludeFromRecents(true)` 把 App 從最近任務藏起來，每 10 次輪詢重新套用一次。限制：App 正在前景時，Android 仍會在最近任務顯示它自己的卡片。 |
| 守護被殺後復活 | `onTaskRemoved` 和 `onDestroy` 時如果 `FocusGuard.wanted()` 還是 true，就用 `setAndAllowWhileIdle` 排一個約 1 秒後的鬧鐘，交給 `GuardBootReceiver` 呼叫 `FocusGuard.sync()`。這不是精確鬧鐘，可能被延後。如果系統把滑掉當成強制停止，鬧鐘也會被清掉，這時只能靠上一條。 |
| 只剩兩個權限（0.70.2） | `BlockerStep` 只剩 `USAGE_ACCESS` 和 `OVERLAY`。原本還有「不限制背景耗電」（`ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS` 的清單頁很多手機選不到 App）和「允許背景執行」（各廠牌自己的頁面，App 讀不到狀態，永遠顯示沒開），使用者說「開不起來就刪掉」。`RomFamily` 只剩名稱，各廠牌的背景頁面 intent 也刪了。風險：ColorOS、小米這類系統可能在背景關掉守護，App 不再提醒玩家去設定；有人回報「封印突然沒作用」先查這個 |
| 專注時的通知（0.71.0） | 守護在 FOCUS 狀態時，前景通知就是 `FocusLive.build(...)` 的倒數（沿用守護自己的頻道），每 60 秒重發一次讓進度條前進。守護沒在跑時（沒開封印權限、或沒封印任何 App），由 `FocusSync.apply` 呼叫 `FocusLive.update` 自己發一則（ID 1003），`setTimeoutAfter` 到結束時自動消失；這時進度條只在狀態改變時更新。`FocusGuard.wanted()` 為 true 時 `update` 會取消自己那則，所以不會同時出現兩則 |
| 為什麼不改成獨立行程 | `BlockStateStore` 用 SharedPreferences 跨元件傳狀態，跨行程會讀到快取的舊值，Room 也要另外處理。風險比效益大，所以沒做。 |

### 4.3 介面

| 主題 | 說明 |
| --- | --- |
| 平板版面 | `ui/Adaptive.kt`：視窗寬度 ≥ 600dp（`isWideWindow()`）時，底部分頁換成 `NavigationRail`。`ReadableWidth` 把內容限制在 720dp 寬並置中，手機上等於沒包。島嶼、商店、圖鑑不包，因為地圖和格子本來就該用滿。教學卡和 snackbar 在寬螢幕上不再預留底部分頁的高度。 |
| 螢幕方向 | Manifest 沒有 `screenOrientation`。`MainActivity.onCreate` 依最短邊判斷：< 600dp 鎖直向，否則不鎖。旋轉會重建 Activity，狀態都在 ViewModel 裡。 |
| 進度圈 | `ProgressRing`（`ui/Components.kt`）是 M3 的 `CircularWavyProgressIndicator`：預設 8dp、波長 44dp、振幅 0.5。專注中的計時圈是 10dp、主題主色（暫停時用 `hpWarn`）。另有 `fraction: () -> Float` 的版本，在繪製階段才讀進度。 |
| 計時圈絲滑化 | `RunningScreen` 的邏輯計時仍是 500ms 一次（`vm.tick()`）。計時圈另外每一影格讀 `SystemClock.elapsedRealtime()`，從上次計時往後內插，限制在 [0, remaining]。暫停或「移除動畫」時就跟著邏輯計時走。 |
| 升級動畫 | `ui/LevelUpOverlay.kt`，由 `GameViewModel.levelUp` 驅動，蓋在 `AppRoot` 最上層。結算時用 `LevelUpUi.of(xpBefore, xpAfter)` 算出新等級和各級禮物總和。測試工具調高等級時用 `withGifts = false`，只顯示 HP 上限的變化。光芒和數字用固定亮金色 `#FFCF4D`，因為背後一定是暗色遮罩。「移除動畫」開啟時直接顯示，不播動畫。音效是 `Sfx.LEVEL_UP`。 |
| 2027 新年動畫（1.0.15） | `ui/NewYearOverlay.kt`，規則在 `domain/NewYear.kt`（`NewYear2027.show`：只有 2027-01-01、還沒看過；`fireworks`：2027-01-01 整天島上放煙火）。煙火的畫法在 `ui/Fireworks.kt`（`FireworksShow.Celebration` 給動畫、`Island` 給島上的 `FireworksLayer`，疊在 `WeatherLayer` 上面、只畫不吃點擊；速度改 `periodMs`／`staggerMs`）。倒數的數字用最大的字級排版再縮小，不要用 `graphicsLayer` 放大超過自己的框，會被切邊。`GameViewModel.checkNewYear` 在 `loadDaily` 和 `AppRoot` 每分鐘的迴圈裡呼叫，`newYearOpen` 為 true 時 `AppRoot` 只在島嶼分頁、沒有專注／升級／Game Over／故事／歡迎回來時才畫，副本故事、公告、轉盤、其他詢問和教學都加了 `!newYear`。一出現就呼叫 `newYearSeen()` 記下 `new_year_2027_seen`。`newYearFireworks` 也由 `checkNewYear` 每分鐘更新；測試用 `newYearDayForTest` 固定日期（不然 `AppRoot` 每分鐘用真實日期檢查會蓋掉）。煙火和星星用 `withInfiniteAnimationFrameMillis`，位置由固定的 hash 算，不用亂數。**測試**：`FlowTestBase` 預設把 `new_year_2027_seen` 設成 true；要拍倒數得先 `mainClock.autoAdvance = false`，不然一次 `waitForIdle` 就把整段倒數跑完（見 `NewYearFlowTest`）。**錄成影片**：`NEW_YEAR_FRAMES_OUT=<資料夾> ./gradlew :app:testDebugUnitTest --tests '*NewYearFramesExport*'` 存下全尺寸 PNG（每格約 0.3 MB），再 `ffmpeg -framerate 25 -i <資料夾>/frame_%04d.png -i app/src/main/res/raw/sfx_level_up.ogg -filter_complex "[0:v]scale=540:-2,format=yuv420p[v];[1:a]adelay=3250|3250,apad[a]" -map "[v]" -map "[a]" -t 9 -c:v libx264 -c:a aac out.mp4`（2027 在 3.25 秒翻出來；用 `apad` 卻沒加 `-t`，ffmpeg 收尾會報假的「No space left on device」）。2027 過後可以整個拿掉（`NewYear.kt`、`NewYearOverlay.kt`、`Fireworks.kt`、`IslandTab` 的 `FireworksLayer`、`AppRoot` 的 `newYear` 條件、`UiPrefs.newYear2027Seen`、測試）。還沒在真機上看過 |
| 琥珀主題與綠色 | `ui/Theme.kt` 的 `AmberLight` / `AmberDark`：`secondaryContainer` 已從薄荷綠改成琥珀色（淺色 `#FFDDB5`、深色 `#6A3B0E`）。`secondary` 本身仍是綠色，使用者沒有要求改。`GameTokens.success`（固定綠色）仍用在今日目標達成時的進度圈、結算頁的今日進度條、封印權限的勾選圖示和付款成功頁；使用者嫌過計時圈的綠色醜，這些地方要不要改還沒問過。 |
| Material 圖示 | 介面圖示（`Glyph`）的路徑資料直接寫在 `ui/MaterialSymbols.kt`，沒有引入好幾 MB 的 `material-icons-extended`。新增圖示時，先用瀏覽器把 SVG 路徑畫出來確認形狀。遊戲數值、道具、建築用的是 `ui/PixelIcons.kt` 的像素 `Badge`。 |
| 主題配色 | `ui/Palettes.kt`：琥珀就是原版手調色票，其餘 8 種用 CIELAB 色調依 M3 規則產生。`PalettesTest` 檢查每種配色的淺色和深色，文字對比都 ≥ 4.5:1，新增配色時這個測試會擋。 |
| 音效 | `res/raw/sfx_*.ogg` 全部由 `tools/generate_sfx.py` 合成（numpy + ffmpeg），沒有外部素材，重跑會產生位元組完全相同的檔案。播放音量在 `platform/Sounds.kt` 的 `Sfx.volume` 調整。 |

### 4.4 數值

| 主題 | 說明 |
| --- | --- |
| HP | `domain/Settlement.kt` 的 `EconomyRules`：最高 HP 50 起，每級加 5～20、越高加越多（`HpRules.gain`；Lv10 = 97、Lv100 = 1,239，0.36.0 起），新島 HP 50。0.28.0～0.29.1 曾經是 60 起，使用者要求改回 50（0.30.0）。舊存檔的 HP 可能超過新上限，所以 `GameViewModel.applyHunger()` 會先呼叫 `repo.clampHpToMax()`（0.33.0）。改數值時，`SettlementTest`、`GameRepositoryTest` 和 `AppFlowTest` 裡的「HP 50/50」都要跟著改。 |
| 升級禮 | `LevelRewards`（`domain/Island.kt`）：每級金幣 30 + 10 × 等級，開拓旗 1 面（5 的倍數級給 3 面）。帳本鍵是 `levelup:<等級>`，每個等級只送一次。測試工具設定等級不送。 |
| 禮包定價 | `domain/Bundles.kt` 的 `BundlePricing`：內容物照商店價換成金幣價值，用第一個金幣方案換算新台幣，鑽石用第一個鑽石方案換算，相加後 × 0.8，再四捨五入到 5 元。金幣或鑽石方案一改價，禮包價格會自動跟著變。 |
| 測試工具 | 競賽版（0.60.3 起）：**只有管理員身份組（Admin）看得到**，直接出現在「我的 → 設定 → 進階 → 測試工具」，不用再點版本號。內容：允許 1 分鐘專注、跳過專注（設定分鐘數，直接當作完成一場來結算，不檢查封印 App 的使用紀錄）、自由設定等級。UI 測試用 dev prefs 的 `tools_visible` 打開。正式版（`main`）仍是點版本號 7 次 |

### 4.4b 地圖效能（0.43.0、0.44.1，`ui/IsoIsland.kt`）

| 主題 | 說明 |
| --- | --- |
| 背景 | 使用者用 31×31、600 多個地板和建築的島（`docs/saves/` 的城鎮存檔）在 S870 手機上覺得卡。0.43.0（另一個 session）把像素圖改成只畫一次的小點陣圖，靜態部分錄進 `GraphicsLayer`；但那是指令清單，每一幀仍要重播上萬個繪製操作（地板花紋特別多），而且快取的 key 含縮放比例，雙指縮放時每一幀都整島重錄。 |
| 0.44.1 的做法 | `staticLayer.compositingStrategy = Offscreen`，島被畫成一張貼圖，每一幀只貼一次。記錄時先 `scale(res)`，畫的時候再 `scale(1/res)`；`res` 由 `MapCache.resolution()` 取最接近縮放比例的 √2 次方，跨級才重錄。 |
| 上限 | 貼圖每邊最多 4096 px（`isLowRamDevice` 的手機 2048 px），總共約 1000 萬像素（約 40 MB）。1080 px 寬的手機上，31×31 的島在預設縮放是 4060×2200，剛好放得下。超過上限（放大到很近、或更大的島）時改成直接畫，但只畫畫面上看得到的格子（`drawLand(visible = view)`）。燒島動畫期間也是直接畫加裁切。 |
| 相機 | `camera.scale`／`pan` 只在 Canvas 的繪製階段讀；初次排版的 `camera.reset()` 移到 `LaunchedEffect(size)`。拖動和縮放不會讓地圖重新組合。 |
| 0.45.0：放大也順 | 使用者回報 0.44.1 縮小順、放大仍卡爆。放大時走「直接畫畫面上的格子」，問題不在格子數而在**配置**：`FloorTextures.drawFloor` 每塊地板每幀 new 64 個 `Path`，`drawBlock`、`drawDiamond`、`drawPine` 也每幀 new。改成地板 8×8 點陣圖（`FloorTextures.bitmapOf`）用仿射矩陣斜貼（ScaleX=w/16、SkewX=−w/16、SkewY=ScaleY=w/32），`BlockShapes` 依 `geo.w` 快取側面與草邊路徑、依尺寸快取菱形，`pineCrowns` 快取松樹。之後**繪製路徑上不要再 `Path()`**。柵欄還是逐像素 `drawRect`（不配置，只在島邊），還卡再改成點陣圖。 |
| 0.46.0：縮放不掉幀 | 使用者回報 0.45.0「流暢度好很多，剩放大縮小會掉幀」。原因是雙指縮放跨過 √2 一級時整島重新點陣化。現在 `IsoCameraState.zoomBy` 記下 `lastZoomNanos`，`zooming()` 在最後一次縮放後 0.25 秒內為真；這段期間只要島沒變，就沿用已經做好的貼圖（`recorded[6]` 的解析度）縮放，停下後下一幀（海浪動畫本來就每幀重畫）才換成新解析度。 |
| 怎麼驗 | Robolectric 量不到幀率。`MapCacheTest` 驗解析度與上限；`TownSaveGenerator` 會拍預設縮放（走快取）、放大（直接畫）和縮到最小三張圖，用來比對畫面沒有畫錯。真正順不順要在真機上看，還沒有使用者回報。 |
| 還能再做 | 還卡的話，下一步是：低階手機降低動畫幀率（海浪、雲每兩幀畫一次）；拖動中暫停島民走動；或把海和天空也快取。 |

### 4.4c 示範存檔（`docs/saves/`）

`TownSaveGenerator`（測試原始碼，`TOWN_SAVE_OUT` 有設才執行）透過 `GameRepository` 開拓、購買、擺放，再用 `Backup.export` 匯出，所以存檔一定符合當下規則和資料庫版本。目前是 31×31、每 5 格一條街、每個 4×4 街區 3～5 棟的城鎮「晨光港」。使用者覺得 21×21 塞 600 棟太擠，改成現在這樣。規則或資料庫改了就重新產生一次。

### 4.4d 劇情、建造面板、設定頁（0.46.0）

| 主題 | 說明 |
| --- | --- |
| 劇情 | `domain/Story.kt`：每 5 級一章（Lv5～95 共 19 章）＋ Lv100 終章，序章另計。章節的 enum 名稱存進 `ui` prefs 的 `story_seen`，**既有名稱不能改**（SHIP、FESTIVAL、LIGHTHOUSE、WHALE、ENDING 保留，只改了標題的章數）。新場景在 `ui/StoryOverlay.kt` 最後（RAINBOW、FOREST、MARKET、CAVE、METEOR），沿用 96×64 像素畫布。`StoryScenesTest` 會檢查每個場景都有章節用到，並拍新場景截圖。 |
| 劇情排隊 | `GameViewModel.queueStories`：一次解鎖超過 2 章（例如測試工具跳級、大量經驗）只播最新一章，其他章到設定的故事回顧看。 |
| 建造面板 | `IslandTab.BuildSheet`：工具一行（`LazyRow`）＋資源、說明、`BuildActions`（上一步／下一步是 `OutlinedIconButton`，旁邊是「完成」）。把手（`sheet-handle`）可以收合，收合後只剩目前工具＋`BuildActions`（`build-folded`）。測試 tag 都沿用原本的（`tool-*`、`build-undo`、`expand-undo`、`build-done`）。 |
| 設定頁 | 首頁用 `Components.ExpressiveListGroup`：`SettingsSection` 多了 `group`（`SettingsGroup` 四組）；0.47.1 移除各分類的 `shape`，圖示底統一 `CircleShape` 與 `primaryContainer`／`onPrimaryContainer`。各分類頁內還是原本的 `AppCard` + `ListRow`，要更徹底的 Expressive 化可以從這裡繼續。 |
| 測試小坑 | `AppFlowTest.a_fullFocusLoopThroughEveryTab` 是整輪第一個流程測試，要負責暖機，偶爾會在 30 秒內等不到島嶼畫面。單獨重跑會過；碰到時先重跑確認，不要直接放寬或略過。 |

### 4.4e 好友（0.47.0）

| 主題 | 說明 |
| --- | --- |
| 伺服器 | `docs/supabase/friends.sql`（說明在 `docs/supabase/README.md` 第 6 節）。**要使用者自己在 Supabase SQL Editor 執行**，session 碰不到他們的資料庫。所有寫入都走 security definer 函式，資料表只開放讀自己的資料。在本機 PostgreSQL 16（`/usr/lib/postgresql/16/bin`）用假的 `auth.uid()` 跑過情境測試；postgres 使用者進不了 scratchpad，暫時資料庫放在 `/var/lib/postgresql/<名稱>`，測完要停掉並刪除。 |
| App | `domain/Friends.kt`（資料、`GiftKind`、`GiftRules`（上限、`drawPack` 隨機禮包）、錯誤訊息）、`platform/Cloud.kt` 的 Friends 區塊（RPC 和解析）、`GameRepository` 的 Friends 區塊（`takeForGift`／`refundGift`／`receiveGift`／`recordGiftPurchase`／`giftedPassMonth`／`applyContribution`，收禮用 server id 當帳本鍵，只會處理一次）、`ui/FriendsUi.kt`（好友頁、參觀頁）、`ui/GiftUi.kt`（送禮頁，`Route.Gift`）、`Route.Visit`。 |
| 流程 | 免費禮物（金幣、鑽石、隨機禮包）**先扣本機、伺服器失敗再退回**，每人每天 1 次由伺服器檢查；被標記（`flagged`）的存檔不能送，管理員例外（`gift_admin.sql`，管理員仍不上排行榜）。付費禮物（月卡、豪華通行證）走結帳頁 `Purchase.Gift`，付款後用付款 token 送出，失敗的存在 `UiPrefs.pendingGifts` 之後重送（伺服器以 token 去重）。收禮在 `onResume` 的 `collectFromFriends()` 領取。參觀看的是對方最近一次雲端存檔（離開 App 時最多每 5 分鐘自動上傳一次），只能看不能蓋（0.52.0 起）。 |
| 限制 | 本機扣款可被竄改（測試版可接受）；要防作弊得把資源搬到伺服器。付費禮物目前是模擬付款，伺服器沒有驗證收據：正式收費前要在伺服器驗證 Google Play 購買。 |
| 測試 | `FriendsParsingTest`（伺服器 JSON）、`GameRepositoryTest` 的兩個好友測試、`FriendsFlowTest`（未登入只顯示登入卡片；參觀頁用 `openVisitForTest` 直接餵島嶼資料）。真的連 Supabase 的部分要使用者執行 SQL 後在真機驗。 |

### 4.5a Google Play 更新（競賽版 0.60.5，`platform/PlayUpdates.kt`、`domain/AppUpdate.kt`、`ui/PlayUpdateUi.kt`）

| 主題 | 說明 |
| --- | --- |
| 哪些 App 用 Play 更新 | 只有從 Google Play 安裝的（`InstallSource.fromPlay`，安裝來源是 `com.android.vending`）。0.60.8 起**沒有別的更新方式**：GitHub 下載的 APK 不會自己檢查新版，要手動到 GitHub Releases 下載覆蓋安裝 |
| 選擇性更新 | 只有 C 變的新版（0.60.7 起）**不自動提示**，由管理員發公告建議更新。「設定 → 關於 → 檢查更新」才開 FLEXIBLE 流程（背景下載），下載好顯示 `UpdateReadyBar`「重新啟動」→ `completeUpdate()` |
| 公告 | Markdown（`domain/Markdown.kt` 解析、`ui/MarkdownText.kt` 顯示）。管理員可上傳 .md 檔（第一個 `# 標題` 當標題）。連結不用 Compose 的 `LinkAnnotation`：在 material3 alpha18 帶的 Compose 1.11 beta 裡，它會讓 UI 測試一直等不到 idle，改用字串標註＋點擊判斷 |
| 版本號 | **A.B.C**；`versionCode` 由 `app/build.gradle.kts` 從 versionName 算出：A×10000 + B×100 + C（B、C < 100；0.60.6 → 6006）。發版只要改 versionName。A 或 B 變了的新版一律強制更新（`AppUpdateRules.sameSeries`），只有 C 變是選擇性更新 |
| 強制更新 | `AppUpdateRules.need`：versionCode 低於 Supabase 的 `min_version_code`（`docs/supabase/app_update.sql`，離線時用 `UpdatePolicyStore` 存的上一份），或 Play 上該版的 update priority ≥ 4 → IMMEDIATE 流程，並顯示擋住全 App 的 `ForceUpdateScreen`。取消 Play 的畫面還是會被擋；不是 Play 安裝的就開 Play 商店頁 |
| 怎麼測 | `PlayUpdateFlowTest` 用 Google 的 `FakeAppUpdateManager`。真的 Play 更新只能在從 Play（含內部測試軌道）安裝的 App 上驗；本機側載的 APK 不會有 Play 更新 |

### 4.5 GitHub App 內更新（0.33.0～0.60.7，0.60.8 刪除）

以前的測試版會用玩家貼上的 GitHub token 讀私有 repo 的 Releases，自己下載 APK 安裝（`platform/Updater.kt`、`ui/UpdateCard.kt`、`REQUEST_INSTALL_PACKAGES`）。準備上架 Google Play 時整個刪掉：Play 不允許 App 繞過 Play 自己更新。0.60.8 第一次開啟時會清掉舊版留下的 token（`updater.xml`）和下載的 APK（`cache/updates/`），見 `IslandApp.forgetGitHubUpdater()`。CI 還是會發 `competition-v…` pre-release，測試者手動下載安裝。

### 4.6 中英文（0.60.21，`domain/I18n.kt`）

| 主題 | 說明 |
| --- | --- |
| 寫法 | 每一段文字同時帶中文和英文：`tr("中文", "English")` 在**讀取時**挑語言；只建一次的文字（enum 的名稱、固定清單、資料類別）用 `Txt("中文", "English")` 存起來，再用 getter 讀，例如 `private val labelText: Txt` ＋ `val label: String get() = labelText.toString()`。**不要**把 `tr(...)` 的結果存進 `val`（會停在建立當下的語言）。 |
| 新增文字 | 一律寫成 `tr(...)` 或 `Txt(...)`，不要再寫只有中文的字串。`I18nTest.everyBuildingHasAnEnglishNameWithoutChinese` 會檢查所有建築名稱和故事沒有混到中文。 |
| 選語言 | `UiPrefs.language`：`system`（預設）／`zh`／`en`。`I18n.resolve`：跟隨系統時，zh-Hant 或 zh-TW／HK／MO 用中文，其他（含簡體中文）用英文。`IslandApp.onCreate` 先呼叫 `applyLanguage`；`vm.updateLanguage` 改設定後重建通知頻道、更新小工具。`I18n.lang` 是 Compose state，切換後畫面立刻重畫。 |
| 日期 | 星期幾、月份用 `I18n.locale`（`Locale.ENGLISH`／`Locale.TAIWAN`）格式化。 |
| 系統顯示的名稱 | App 名稱、小工具清單的名稱與說明在 `res/values/strings.xml`（英文，預設）和 `values-zh-rTW`、`-rHK`、`-rMO`、`values-b+zh+Hant`（中文）。這幾個跟手機語言走，不跟 App 內的設定。小工具上的字是程式畫的，跟 App 內的設定。 |
| 測試 | 舊的測試都是對著中文寫的：`app/build.gradle.kts` 給單元測試加了 `-Dislandsurvival.lang=zh`，讓「跟隨系統」在英文 JVM 上也是中文。要測英文：設 `I18n.lang = Lang.EN`，測完設回 `Lang.ZH`（見 `I18nTest`、`LanguageFlowTest`）。 |
| 沒翻的 | 閃退紀錄內容（給開發者看）、`Moderation.kt` 的不當字詞清單、管理員輸入的公告內容。 |
| 英文用詞 | 遊戲名 Island Survival；守護靈 the guardian spirit；阿海 Hai、小麥 Mai、陳伯 Uncle Chen、栗子 Chestnut、老船長 Old Captain；開拓旗 flag；封印 seal；島主小屋 Owner's Hut。 |

### 4.7 0.60.12～0.60.20 加的東西（位置）

| 功能 | 程式 |
| --- | --- |
| 檢舉、封鎖、名稱過濾（Play UGC 政策） | `domain/Moderation.kt`、`ui/ModerationUi.kt`；伺服器 `docs/supabase/moderation.sql` |
| 問題回報、建議回饋、管理員看回饋與閃退 | `domain/Feedback.kt`、`ui/FeedbackUi.kt`（`Route.Feedback`、`Route.AdminFeedback`）；伺服器 `docs/supabase/feedback.sql` |
| 沒有 Google 服務時用瀏覽器登入 | `domain/BrowserAuth.kt`（PKCE）、`platform/Cloud.kt` 的 `startBrowserSignIn`／`finishBrowserSignIn`、深層連結 `islandsurvival://auth-callback`；只有一個 Google 按鈕，`signInWithGoogle` 自己判斷要不要改走瀏覽器 |
| 島民人數與出門回家 | `domain/Walkers.kt`（`WalkerRules`：起始只有島主、每 9 格多 1 位、上限 10；房屋島民不受上限、輪流出門、同時在外最多 15 人含島主）；`ui/IsoIsland.kt` 的 `DoorWalks` 畫走出門、走回門 |
| 動物面向 | `ui/WalkerSprites.kt` 的 `facesLeft`：圖是朝左畫的動物，往右走時要翻面 |
| 桌面小工具 | `platform/Widget.kt`：我的島（2×2／4×2／4×3）、今日進度（2×2）、專注按鈕（2×1）；島的圖片由 `IslandTab` 在畫面穩定 3 秒後存成 `WidgetSnapshot` |
| 敏感權限前的說明 | `ui/BlockerSetupUi.kt` 的 `PermissionDisclosureDialog`（使用情況存取、懸浮窗），引導頁和封印守護清單都會先跳 |
| 琥珀主題 | `ui/Theme.kt`：AmberLight／AmberDark 全部是暖色；`UiPrefs.dynamicColor` 預設 false |
| 隱私權政策、聯絡信箱 | `gradle.properties` 的 `privacyPolicyUrl`（Google Sites）、`supportEmail`（cc20110630@gmail.com）；開發者名稱 Dynity；送審文件 `docs/play/` |

### 4.8 使用者那邊的進度（2026-11-12）

**Play Console 已完成**：應用程式內容的表單都填了（隱私權政策用 Google 協作平台網址、交易商身分、健康、金融、廣告 ID、資料安全性、前景服務聲明＋示範影片、內容分級、目標對象），商店資訊的必要欄位也填了。封閉測試 Alpha 已過審。

**還沒做或不確定的**：

- 封閉測試的 12 位測試者、連續 14 天。使用者改用 Google 群組加人；群組網址外人打開顯示「無法顯示內容」，可能是群組可見度沒開。
- 上傳金鑰的密碼（見 3a）；GitHub Secrets 的 `UPLOAD_KEYSTORE_PASSWORD` 目前是錯的。
- 主題圖片：使用者嫌程式產生的太醜，要自己用別的平台做。
- 隱私權政策的「已安裝的 App」那句（見第 7 節）。
- Google 登入：上傳金鑰和 Play 應用程式簽署金鑰的 SHA-1 各建一個 Android OAuth 用戶端（使用者說在處理，沒回報結果）。OAuth 同意畫面要是「正式版」。
- 以前就列著的：Supabase 執行 `docs/supabase/moderation.sql`、`feedback.sql`；瀏覽器登入的 Redirect URL `islandsurvival://auth-callback`、Google provider 的 Client Secret、Web 用戶端的重新導向 URI `https://<專案>.supabase.co/auth/v1/callback`。不確定使用者做了沒有。
- 給朋友加資源用過兩種方式（`docs/supabase/gift_codes.sql` 的禮包碼；直接在 `gifts` 表插好友禮物，玩家開 App 自動領）。兩種都要使用者自己在 Supabase SQL Editor 執行。

### 4.9 帳號與島的歸屬（0.60.23～0.60.25）

起因：以前登出時島留在手機上，換另一個帳號登入時，`SyncRules.afterSignIn` 看到新帳號雲端沒存檔就「上傳」，等於把上一個帳號的島複製進新帳號（新帳號也沒有開場故事）。使用者的原則：**島屬於帳號，絕不能複製到別的帳號，也不給選項**。

| 主題 | 說明 |
| --- | --- |
| 島主標記 | `CloudStore.islandOwner`：這座島屬於哪個帳號（null＝從沒登入過的離線島）。存在 **`island.xml`**（`CloudStore.ISLAND_PREFS`），不在 `cloud.xml`，所以登出（`CloudStore.clear()`）不會清掉；0.60.23 存在 `cloud.xml` 的舊值讀得到，`clear()` 時會搬過去。上傳成功、從雲端載入（`AutoSave.markSynced`）時設成目前帳號；`clearAllData` 時設成目前帳號（沒登入就是 null）；刪除帳號後保留（那座島只能離線玩）。0.60.23 以前就已登入的玩家，開 App 時補記成目前帳號 |
| Android 備份 | `res/xml/backup_rules.xml`、`data_extraction_rules.xml` 的每一段都同時備份資料庫和 `island.xml`。少了它，重裝 App 還原回來的島會變成「沒有主人」，任何帳號登入都能拿走。`AutoSaveTest` 會檢查兩個檔案的每一段 |
| 登入後怎麼做 | `SyncRules.afterSignIn(localRevision, cloud, islandOwner, me, localFresh)`：島是別人的 → 新帳號沒島就 `NEW_ISLAND`（新島＋開場故事），有島就 `LOAD_CLOUD`；島是自己的或沒主人 → 舊規則（沒雲端存檔就上傳、版本一樣就不動、不一樣就問）；手機上是全新島（XP 0）而雲端有島 → 直接 `LOAD_CLOUD`，不問，免得有人用空島蓋掉帳號的島 |
| 上傳的關卡 | `AutoSave.upload()` 開頭：島主和登入的帳號不同就回 `FOREIGN_ISLAND`，不連網路。所有上傳（離開 App、手動、背景的 `CloudUploadJob`）都經過這裡。換島沒成功時（例如登入當下沒網路），回到 App 的 `checkForeignIsland()` 會再換一次 |
| 選擇視窗 | 島是別人的時候，「使用這支手機的資料」按鈕隱藏，`keepThisPhone()` 也拒絕 |
| 登出 | 帳號頁兩個按鈕（`ui/AccountUi.kt`）。**改用訪客模式（保留這座島）**（`switchToGuest`）：先上傳、登出、`playsOffline = true`，留在島上，島主不變。**登出**（`signOut`）：先上傳、登出、`freshIsland()` 清掉手機上的島（連島名、故事進度、信箱）、顯示登入頁；在登入頁按先不登入就是新島＋開場故事（`islandFromSignOut`）。兩個都要先上傳成功（`uploadBeforeSignOut`），沒網路或有衝突就不登出 |
| 伺服器的登出 | `CloudClient.signOut()` 先清本機，通知伺服器（`/auth/v1/logout`，本來就是盡力而為）改在背景送。以前會讓玩家等到逾時（最多約 45 秒） |
| 測試 | `AccountTest`（所有判斷）、`AutoSaveTest`（關卡、標記不怕登出、舊位置搬家、備份規則）、`SignOutFlowTest`（登出、訪客）。每個測試都確認過：把對應的程式拿掉就會失敗 |
| 已知的縫 | ① 0.60.23 以前就**已登出**的手機，島沒有標記，第一次登入任何帳號仍會放進去（只發生一次）。② 全部是手機端檢查，改 App 或改檔案就能繞過；要杜絕得在伺服器記錄島的主人並拒絕別人上傳（改 Supabase SQL），還沒做。③ 換島、上傳、登出這些真的連伺服器的部分，測試環境跑不了（容器連不到 supabase.co），要真機驗 |

### 4.10 花田閃退（0.60.22）

三星 SM-A5660（Android 16）的玩家一打開 App 就閃退。閃退紀錄（Supabase `crash_reports`）：`ArrayIndexOutOfBoundsException: length=5; index=-3`，在 `IsoIsland.kt` 的 `drawTerrainDetail`。原因：花田用 `petals[(k + tile.x) % 5]` 挑花瓣顏色，往西開拓的地 x 是負數，Kotlin 的 `%` 會得到負數。每一幀都畫到那塊地，所以每次一開就閃退，跟機型無關。改成 `Math.floorMod`。`IsoTerrainDetailTest` 在 x、y 都是負數的領土上畫出每一種地形（修之前會用同一個錯誤失敗）。

**以後用座標當索引一律用 `Math.floorMod`**，座標可以是負的。當時搜過整個專案，只有這一處用座標取索引。

另一個從這次學到的：閃退紀錄是「下次開 App 時」才上傳，排在啟動流程後段。這次因為閃退發生在畫面出來之後，紀錄有收到；如果是啟動當下就閃退，可能永遠傳不上來。Play Console 的 Android Vitals 是另一個來源。

### 4.11 0.70.0～0.71.0（2026-11-12，這個 session）

| 版本 | 做了什麼 | 位置／要注意的 |
| --- | --- | --- |
| 0.70.0 | release 版開 R8 和資源縮減（Play Console：「DEX 程式碼最佳化程度低於門檻，模糊化 0%」，期限 2027 年 2 月）。先以 0.60.26 推過一次，使用者要求改號 | `app/proguard-rules.pro`，見 4.1「R8」。使用者原本要 0.7.0，但 versionCode 會變 700，比 Play 上的 6022 小，Play 會拒收，所以改用 0.70.0 |
| 0.70.1 | 第一次設定頁按完成時問「要自動傳送閃退紀錄嗎？」，同意前不傳；設定 → 關於拿掉 App 簽章 SHA-1 | `UiPrefs.crashUpload` 沒設定過時的預設值是 `onboarded`：新安裝是關，已經設定過的舊玩家維持開、**不會被問**。登入失敗訊息裡「SHA-1 在 我的 → 設定 → 關於」那句也刪了；`AppSignature.kt` 刪除。隱私權政策（`docs/play/privacy-policy.md`）改成「同意才傳」，**公開的那一頁要使用者自己改** |
| 0.70.2 | 封印守護只剩兩個權限；第一次設定的步驟 3 只問「顯示在其他應用程式上層」（以前會再列一次步驟 2 的使用情況存取） | 見 4.2「只剩兩個權限」 |
| 0.70.3、0.70.4 | 閃退詢問從 `AlertDialog` 改成自己的卡片 `CrashConsentDialog`（`OnboardingScreen.kt`）：`Dialog` + `usePlatformDefaultWidth = false`，左右留 `Spacing.lg`、最寬 420dp；使用者嫌醜後又拿掉「會傳／不會傳」清單 | 中文說明用 `\n` 手動斷成兩行（使用者嫌「問題。」單獨一行難看）；字很大或螢幕很窄時第一行可能再折一次 |
| 0.71.0 | 專注即時通知；島嶼頁沉浸式狀態列；頂欄拿掉「HP」「飢餓」字樣、數字自動縮小；飢餓條改顯示飽足度 | 見下 |

0.71.0 的細節：

- **即時通知**（`platform/FocusLive.kt`）：一律是倒數到結束時間（暫停的剩餘時間也算進去，所以暫停自己結束時通知不會錯），系統的 chronometer 自己會跳。Android 16 以上用 `NotificationCompat.ProgressStyle` 並 `setRequestPromotedOngoing(true)`，以下用一般的 `setProgress`。為此 `androidx.core` 1.15 → 1.17、Manifest 加 `POST_PROMOTED_NOTIFICATIONS`（一般權限，不問玩家）。即時更新的條件：ongoing、有標題、不 colorized、沒有自訂 view、頻道不是 MIN；`FocusLiveTest` 手動檢查這些。**狀態列膠囊沒在真機上看過**，部分廠牌可能不顯示。
- **沉浸式狀態列**（`MainActivity.kt`）：`TabPages` 改成每頁自己套 padding；島嶼頁拿不含上方的 padding，並把狀態列高度傳給 `IslandTab(statusBar = …)`，HUD 和右側地圖按鈕往下讓。`StatusBarIcons` 在島嶼頁固定白色圖示（每個時段的海頂端都夠暗），其他頁跟著主題，離開分頁時還原。Robolectric 沒有狀態列，截圖看不出效果。
- **頂欄**（`IslandTab.kt` 的 `HudNumber`）：`BasicText` 的 `TextAutoSize.StepBased`，最小 9sp。圖示的 `contentDescription` 補上「HP」「飽足」給讀螢幕用。測試原本等 `"HP 50/50"`，改成等 `"50/50"`。
- **0.71.2 通知美化**：`FocusLive.build(refreshed = true)` 只有守護在跑時傳，標題才寫剩幾分鐘（沒守護時沒人每分鐘重發，分鐘數會停住，所以只寫「專注中」）；琥珀色 `setColor` 和進度段、`setProgressTrackerIcon` 用像素小船 `res/drawable/notif_boat.xml`（只有 Android 16）；`setLargeIcon` 用 `WidgetSnapshot.badge`；一顆「回到島上」。使用者確認過：展開時狀態列膠囊只顯示圖示是正常的。**0.71.3 使用者要求加了「暫停」**：還有暫停次數時才出現，暫停中換成「繼續專注」；按鈕送到 `FocusActionReceiver`（不對外公開），它用 `goAsync` 呼叫 `FocusSync.pauseFromShield`／`resumeFromNotification`，跟封印畫面的暫停走同一套規則。守護那則通知讀的是 `BlockState`，所以 `BlockState` 多存了 `canPause`。App 開著時從通知暫停，畫面要等 App 重新整理才會跟上（跟從封印畫面暫停一樣）。**沒加每分鐘背景更新**，可以再問使用者。外觀沒在真機看過。
- **飽足度**：顯示 `hungerMax - hunger`，只改畫面；規則、存檔、道具文字（「飢餓減少了」）、飢餓提醒都還是「飢餓」。

### 4.12 安全檢查（2026-11-12）

使用者說有人拿到了原始碼，請 Agent 檢查。repo 和 git 歷史裡**沒有**真正的密鑰（Supabase publishable key、Google 用戶端 ID 本來就公開；Play 上傳金鑰不在 repo）。找到的問題：

| 問題 | 嚴重度 | 處理 |
| --- | --- | --- |
| 玩家可以直接改 `saves`（schema.sql 沒收回資料表寫入權限），繞過 `save_game` 的等級檢查和 `flagged` | 高 | `security_fixes.sql` 第 1 點，**使用者已跑**。App 只用 GET 讀 `saves`，寫入一律走 RPC，所以不受影響 |
| `test_codes.sql` 的 `test1`～`test3` 寫在原始碼裡 | 中 | 第 2 點，**使用者已跑**；`test_codes.sql` 改成插入時停用 |
| 測試金鑰 `app/signing/test.keystore` 和密碼都在 repo，別人能做出能覆蓋 GitHub 版的惡意 APK、讀到原本 App 的資料（含 Supabase 登入憑證） | 中，只影響 GitHub 版 | 比賽期間**不換**（換了 GitHub 版測試者要先解除安裝）。README 提醒只從 GitHub Releases 或 Play 下載。比賽後換成放在 GitHub Secrets 的金鑰 |
| 忘記密碼的安全問題一天能猜約 480 次 | 中 | 第 3 點：鎖定逐級加長，在本機 Postgres 16 驗過每一級；`account.sql` 同步改。**使用者還沒跑** |
| `verify_purchases` 預設 `off`，`send_gift` 送月卡／通行證時任何代碼都過 | 低（競賽版 App 不處理這兩種禮物） | 合併回 `main`、開始收費前要設成 `on` |

遊戲邏輯在手機上，改過的 App 能讓自己的島無限金幣，這防不了；伺服器只擋會影響別人的排行榜和送禮。

**⚠ 第一輪出過事**：Agent 說「`save_game` 是 security definer，收回寫入權限不影響」，其實它是 **security invoker**。使用者跑了 revoke 之後，所有雲端存檔都失敗（`permission denied for table saves`），登出也被擋。當天發現，補了 `alter function … security definer`（已寫進 `schema.sql` 和 `security_fixes.sql`）。**教訓：改資料庫權限前，先在本機 Postgres 把全部 SQL 檔載進去、用 `set role authenticated` 實際呼叫一次。** 做法：建 `anon`／`authenticated` 角色和 `auth.users`、`auth.uid()`（讀 `request.jwt.claim.sub`），並加上 Supabase 的預設權限 `alter default privileges in schema public grant all on tables/functions/sequences to anon, authenticated`，否則測不出真實行為。

第二輪（同一天，完整檢查；資料庫的都在 `security_fixes.sql` 第 4～8 點，用上面的方法測過「舊檔案＋修正跑兩次」和「全新安裝」兩條路，App 會呼叫的每個函式都跑過，結果一致）：

| 問題 | 嚴重度 | 處理 |
| --- | --- | --- |
| 閃退紀錄和回報的每機上限靠呼叫者自己填的識別碼，等於沒有；全體上限每小時 2,000 筆 × 16 KB，一天就能把免費方案的資料庫塞滿，整個遊戲停擺 | 高 | 全體每小時 200／100 筆、各最多留 5,000 筆、閃退內容截到 8,000 字 |
| 土地排行榜算存檔裡的格子數，上傳假的大島就能上榜 | 中 | 超過 5,000 格標記可疑（Lv100 示範島 961 格）；存檔上限 5 MB → 2 MB |
| Supabase 的 Email 登入（或匿名登入）如果還開著，可以用公開金鑰無限註冊帳號：刷推薦碼鑽石、每個帳號每天送主帳號 100 鑽、逃避停權 | 高 | 1.0.0：[`google_only.sql`](supabase/google_only.sql) 在資料庫擋掉所有非 Google 的註冊（`auth.identities` 和 `auth.users` 的觸發器），並停用現有的非 Google 帳號。後台的 Email 和 Anonymous 也建議關掉 |
| `player_name`、`are_friends`、`is_blocked` 可以被任何人直接呼叫（Supabase 預設把函式開給 anon，`revoke … from public` 收不掉） | 低 | 對外收回，只給其他函式內部用 |
| 帳號密碼和安全提問的函式還開著，App 0.49.0 起已不用 | 低 | 對外收回（重跑 `account.sql` 會再開放） |
| 玩家 ID 只在修改時過濾不雅字，建立帳號時帶進來的不會 | 低 | 觸發器也管 insert |
| 好友的存檔內容沒有上限，惡意存檔（幾百萬格、座標極大）能讓參觀的人當機 | 中 | App 0.71.4：`CloudClient.parseVisit` 最多 6,000 筆、座標 ±500 |
| 睡眠模式開著、專注沒封印 App 時，專注通知不出現（0.71.0 的 bug） | 低 | 0.71.4 修正（`FocusLive.update`） |

沒問題的：登入憑證不進 Android 備份；瀏覽器登入用 PKCE；所有 PendingIntent 都是 immutable；元件除了 MainActivity 都不對外；沒有 WebView、沒有把資料寫進 log；管理員功能都在伺服器檢查身分；`profiles.role` 改不了。

防不了、要知道的：專注時數排行榜最多能以「每天 24 小時」的速度灌水（伺服器只能擋超過經過時間的）；改過的 App 送禮可以挑最貴的道具（一天一份、每份 5 個）。

### 4.13 0.71.1：度假模式、飢餓變慢（另一個 session）

使用者的朋友那邊的 session 做的，使用者確認是他們要的改動。細節見 `releases/competition-0.71.1.md` 和那個 commit 的說明：

- **度假模式**（`domain/Vacation.kt`，我的 → 度假模式）：存成一個永遠不會結束的休息（`restUntilMs = VacationRules.ON`），所以所有飢餓計算本來就會跳過它、會跟著雲端存檔走，不用新欄位；結束時把休息設成「現在結束」。度假中 App 只顯示度假頁；專注進行中不能開始度假。
- **飢餓變慢**（`domain/Hunger.kt`）：從吃飽到挨餓 Lv1 48 小時、Lv100 78 小時（原本 20～30 小時），加上升級禮的飢餓上限約 2～4 天。挨餓後扣 HP 的速度不變。

### 4.14 2026-11-12 下午：真機回報和線上資料庫

| 事情 | 原因 | 處理 |
| --- | --- | --- |
| 管理員「回報與閃退紀錄」顯示 `column f.android does not exist`，補上後又是 `f.done` | **線上的 `feedback` 表跟 repo 的 `feedback.sql` 不一樣**（repo 從第一版就有這些欄位，線上那張是別的方式建的，查不到是誰）。`create table if not exists` 遇到已存在的表整段跳過，所以重跑也補不上 | 使用者在 SQL Editor 跑了補欄位的 `add column if not exists`；同樣的句子已加進 `feedback.sql`、`crash_reports.sql`，以後重跑會自動補。**`crash_reports` 很可能也缺欄位，那樣閃退紀錄一直傳不上來**，使用者有沒有一起補要問。教訓：本機測試要也從「舊的、缺欄位的表」開始，不能只測全新安裝 |
| 專注計時圈有時變成一圈直線 | 設計如此：`ProgressRing` 在進度 ≤2% 或 ≥98% 時波浪高度設 0，長專注時平的時間很長（180 分鐘開頭結尾各 3 分半） | 沒改。提議過改成波浪跟著進度漸變、只在最開頭結尾零點幾秒平，使用者還沒回 |
| 封閉測試有人點連結顯示「找不到項目」 | 大多是剛加入還沒同步（隔天就好）；OPPO Reno 13（ColorOS 16）那支一直不行 | App 本身沒有相容性問題（Android 8.0 起、沒有限定硬體、原生程式庫 16 KB 對齊都查過）。最可能是那支是**大陸版、沒有 Google 認證**：Play 商店 → 設定 → 關於 → Play 安全防護認證。使用者還沒回報 |
| Play Console 警告「App Bundle 含有原生程式碼，未上傳偵錯符號檔」 | 唯一的原生程式庫是 Compose 帶進來的 `libandroidx.graphics.path.so`，已去除符號，我們沒有符號檔 | 忽略。Kotlin 的對照表 `proguard.map` 有包在 AAB 裡 |
| 隱私權政策 | 少寫了「封印的 App 隨雲端存檔上傳」和 0.71.7 的公告確認紀錄；刪帳號時公告確認紀錄沒刪乾淨（`user_id` 清空但 `reader` 還留著 `user:<id>`） | `privacy-policy.md`（2026-11-12 版）、`data-safety.md` 已改；`announcement_reads.user_id` 改成 `on delete cascade` 並清掉殘留（`announcements_admin.sql`）。使用者拿這版去更新 Google 協作平台，SQL 也給了，**有沒有跑、Play 的資料安全性表單有沒有改要問** |

### 4.15 0.71.6～0.71.7：公告排程、收回、編輯、確認率（另一個 session）

使用者朋友那邊的 session 做的，細節見 `releases/competition-0.71.6.md`、`competition-0.71.7.md` 和 `supabase/README.md` 第 10a-2、10a-3 節。伺服器要依序跑 `announcements_schedule.sql`、`announcements_admin.sql`。那個 session 也把測試改成不會連到正式的 Supabase（之前 GitHub 上的測試會讀到正式伺服器的公告而失敗，也可能寫入測試資料）。

### 4.16 0.80.0～0.80.1：互動式教學、摯友與鄰居島、留言板、釣魚（2026-11-12）

0.80.6 起角色改名：嚮導小燈 → **露米**、NPC 阿潮 → **汐川**、漁夫阿海 → 海翔（其他島民見 `releases/competition-0.80.6.md`）。下表保留當時的名字。


| 主題 | 位置／要注意的 |
| --- | --- |
| 教學 | `ui/Tutorial.kt`：`TutorialStep` 有 `goal`（`TutorialGoal.BOUGHT/PLACED/FOCUSED/VISITED`）的步驟由 `GameViewModel.tutorialDid()` 推進，掛在 `buyBuilding`、`onTileTap` 的放置、`settleLocked`、`openNeighbor`。練習專注是 `tutorialPracticeFocus()`（跟測試工具的跳過專注同一套，5 分鐘，正常結算），每個教學版本只給一次（`UiPrefs.tutorialFocusGeneration`）。卡片在島嶼頁放上面、其他頁放下面 |
| 重新下發 | `checkTutorialReissue()` 在 `refreshRoleAndNews()` 裡呼叫 `my_tutorial_generation()`，比 `UiPrefs.tutorialGeneration` 大就重播；`startTutorial` 對已經玩過的島只在 generation > 0 時才不跳過 |
| 鄰居 | `BestFriendRules.neighbors()`：有接受的摯友就是摯友，否則是 `Neighbor.Npc`。**0.80.4 起一次只顯示一座島**（見 4.17）；下面是 0.80.1 的做法，位移的程式還在：`NeighborMap.offsets` 依螢幕座標（x−y 往右）把每座島排在右邊、隔 `GAP` 格海；`IslandTab` 把位移過的地塊和建築（負的 id）併進 `IsoIslandView`，`walkArea` 讓島民只在自己的島走，點擊依座標分給 `neighborTap` 或自己的島。`neighborIndex` 改變時鏡頭用 `IsoCameraState.panFor` 滑過去，下方換成 `NeighborBar`。海浪改成固定在螢幕上（使用者要求拖曳時背景不動）。摯友的島走 `visit_island()`，看的是對方最後一次雲端存檔 |
| 幫忙蓋 | 先 `takeFromBag` 扣背包，伺服器失敗再 `returnToBag`（跟送禮同一套）。謝禮 `helpReward` 每天前 3 次（`help:<日期>:n`）。阿潮的島：`useNpcHelp` 每天 3 次，蓋的建築存 `UiPrefs.npcHelped` |
| 阿潮的島 | `NpcNeighbor.island(level, land, buildings, helped)`：固定種子從起始 5×5 長出玩家同樣多的土地，建築數跟玩家的建築數，只用等級內的一般建築，所以跟著玩家一起長 |
| 留言板 | `BoardRules.check` 和伺服器 `post_island_message` 擋一樣的東西（字詞表沿用 `NameFilter`／`banned_words`）。阿潮的留言板存在 `UiPrefs.npcBoard`，回覆是 `NpcNeighbor.reply` |
| 釣魚、事件、好感 | `domain/Leisure.kt`。都用帳本鍵記錄（`fish:<日期>:n`、`event:<日期>`、`affection:<島民>:<心>`），不用改資料庫；好感度＝帳本裡 `islander:*:<島民>` 的數量。釣魚次數由今天專注分鐘算出 |
| 測試 | `NeighborsTest`、`NpcBoardTest`、`LeisureTest`、`GameRepositoryTest` 最後五個、`AppFlowTest.neighbourIslandBoardFishingAndIslanders`、`OnboardingFlowTest` 的教學流程。Robolectric 裡 ViewModel 的資料庫工作要用 `waitForIdle()`＋`sleep` 的迴圈等（`settle {}`），`waitUntil` 只看 Compose 狀態時常常等不到 |
| 沒在真機上驗 | 邊緣滑動在手勢導航下的手感；釣魚的時機（`withFrameNanos` 計時）；摯友和留言板要使用者先跑 `neighbors.sql` 後才能用兩支手機實測 |

### 4.17 0.80.2～0.80.6（2026-11-12～13，其他 session）

| 版本 | 做了什麼 | 位置／要注意的 |
| --- | --- | --- |
| 0.80.2 | 每日幸運轉盤；釣魚改成蓄力拋竿＋等咬餌＋收線拉鋸 | `domain/Wheel.kt`、`ui/WheelUi.kt`（按「轉！」當下就決定並發獎，一天一次，等公告、升級、教學結束才跳出）；`domain/Leisure.kt` 的 `FishingRules.power`／`weight`、`FishFight`，`ui/LeisureUi.kt` |
| 0.80.3 | 專注子分類；管理員回覆回報／建議、撤回、處理謝禮 | `ui/FocusPickerUi.kt`、`domain/Stats.kt`；`domain/Feedback.kt`、`ui/FeedbackUi.kt`、`Cloud.kt`。**伺服器要跑 `feedback_replies.sql`**（`supabase/README.md` 10a-6）。第一次標記已處理送 100 金幣＋10 鑽石，同一則只送一次。0.80.3 的 APK 因為一個不穩的測試沒發布，0.80.5 補上 |
| 0.80.4 | 鄰居一次只看一座島（海面轉場）；重設、匯入、雲端載入、登出換島後鏡頭回到自己的島 | `ui/IslandTab.kt`、`GameViewModel` |
| 0.80.5 | 每日事件 5 種 → 10 種小遊戲（連點、三選一、限時收集），連續兩天不重複；地圖上的事件按鈕縮成一行 | `domain/Leisure.kt` 的 `IslandEvent`／`EventPlay`／`EventReward`、`ui/EventUi.kt`。限時收集玩到一半關掉以當下數量結算 |
| 0.80.6 | 島民和 NPC 改名（故事也一起改）；下方分頁「今日」改名「任務」 | `domain/Village.kt`、`Story.kt`、`Neighbors.kt`、`Leisure.kt`、`ui/TodayTab.kt`、`Tutorial.kt` |

## 5. 使用者的決定

| 事項 | 決定 |
| --- | --- |
| 琥珀主題的薄荷綠 | 改成琥珀色（已做，0.29.0） |
| 禮包價格四捨五入到 5 元 | 「先不用管」，維持現狀 |
| 初始 HP | 要 50（已做，0.30.0）。每級 +2 的成長沒有被要求改，所以保留了 |
| 計時圈 | 太粗、太密、綠色太醜（已改，0.29.1）；要絲滑前進，不要一秒一跳（已改，0.30.1） |
| 升級 | 要有動畫（已做，0.30.0）；測試工具改等級也要播（已做，0.30.2）；升級也送隨機道具（已做，0.31.0） |
| 專注時長 | 最長 180 分鐘（0.31.0）；長度加成仍以 120 分鐘封頂 |
| 封印 App | 打開只擋不罰；在封印畫面選「一定要使用」並確認，本場專注失敗、照放棄扣分（0.31.0）。使用時間仍不算專注、但不扣 HP |
| 故事 | 新手開場、Lv10／25／50／75 章節、Lv100 結局（0.32.0） |
| 島名 | 可以自己取（0.32.0） |
| 走動 | 島夠大時有島民和動物走動（0.32.0） |
| 價格 | 鑽石便宜約 25%；首購 75 折、第二次 8 折、之後原價（0.32.0） |
| 番茄鐘 | 移除（0.32.0） |
| 名稱 | 英文與套件名稱改成 islandsurvival，連套件名稱一起改（0.36.0）；中文名稱用「孤島求生」（0.36.1） |
| 帳號 | 先做 Google 和帳號密碼（0.34.0～0.36.0）；開啟 App 沒登入先到登入頁，登入後帳號已有島就問要用哪一份（0.36.0）。電話、Facebook 之後再說 |
| 小火動畫、App 圖示 | 小火改成像素營火、火數隨 HP 變多；圖示重做（0.31.0，`tools/generate_icon.py`） |
| 平板 | 要適配，截圖放 README（已做，0.29.0） |
| 示範存檔 | Lv100、資源豐富、開拓成城鎮；要分散不要擠（`docs/saves/`） |
| 地圖效能 | 大島要讓多數手機順暢（0.44.1～0.46.0，見 4.4b）。S870 上 0.45.0 回報「流暢度好很多」，剩縮放掉幀（0.46.0 已處理，待回報） |
| 劇情 | 量太少，要每幾級就有一段（0.46.0：每 5 級一章） |
| 建造面板 | 太擋，要滑來滑去才能放（0.46.0：精簡＋可收合） |
| 設定頁 | 要 M3 Expressive（0.46.0：首頁分組） |
| 好友 | 參觀島嶼、送物資（0.47.0）；0.52.0 送禮改版（免費每天 1 次、付費不限），拿掉共建 |
| 道具頁 | 需要優化（0.47.0：固定行數、千分位、對齊） |
| App 內更新 | 要做，自動抓最新 pre-release（已做，0.33.0）。repo 維持私有、不要另開公開 repo；網路權限只放在測試版；每次打開 App 都要檢查（0.33.1）。0.60.8 起改成只從 Google Play 更新 |
| 換帳號 | 島**絕不能**複製到別的帳號，**也不給選項**（使用者否決了「新島／帶進來」的選擇視窗）。新帳號拿到自己的島或新島（0.60.23） |
| 登出 | 登出後回到登入頁（0.60.24）；登出會把島從手機清掉，另外在登出上面加一顆「改用訪客模式（保留這座島）」給想留著島離線玩的人（0.60.25） |
| 閃退修正 | 先看清楚原因再修（使用者說「不要急著修復」），確認後才修（0.60.22） |
| 版本號 | 0.60.26 改號成 0.7.0 → 因 versionCode 太小改用 0.70.0；之後 0.71.0（中間那位數變了，Play 玩家會被強制更新，使用者同意） |
| 閃退紀錄 | 第一次設定時問，同意才傳；只問新安裝的玩家（0.70.1）。詢問卡片要乾淨：不要清單、不要難看的換行（0.70.3、0.70.4） |
| 簽章 SHA-1 | 不要顯示在 設定 → 關於（0.70.1） |
| 權限 | 開不起來的刪掉（電池、背景執行）；步驟 3 不要重複步驟 2（0.70.2） |
| 專注通知、沉浸、頂欄 | 全部照 Agent 的提案做（0.71.0）：Android 16 即時更新、只有島嶼頁沉浸、拿掉「HP」「飢餓」字樣、飢餓條改成滿的往下掉 |
| 小工具 | 今日進度太醜，照 Agent 的提案重做（0.71.5） |
| 檢查和修 | 叫 Agent「檢查」時只回報，**不要直接修**；要修會另外說（2026-11-12） |
| Play Console 表單 | 交易商身分：否（沒有營利）；健康功能：沒有；金融功能：沒有；廣告 ID：否；目標年齡 13 歲以上；類別「工具」；資料安全性**勾「已安裝的應用程式」**（封印的 App 清單會跟雲端存檔上傳），見 `docs/play/data-safety.md`（最後送出的每一格沒有逐項確認過） |

## 6. 還沒在真機上驗證的東西

1. **封印守護（ColorOS 17）**：使用者測 0.29.0 時回報沒問題，但沒有逐項回報以下三點：
   - 封印畫面跳出來時，快速回主畫面再打開，封印還會出現嗎？
   - 專注中從桌面打開最近任務，還看得到孤島求生嗎？
   - 如果還是滑得掉，守護會自己回來嗎？
2. **其他廠牌**：小米、三星、vivo、華為的背景存活，以及「開了封印 App 卻沒偵測到」。
3. **平板**：只在 Robolectric（1280×800 橫放、800×1280 直放）看過。旋轉時的狀態、導覽列的觸控手感都還沒驗。
4. ~~App 內更新~~：已驗收（0.33.0 → 0.33.1，使用者回報成功）。之後換簽章金鑰或改 `UPDATE_REPO` 時要再驗一次。
5. **動畫與音效**：升級畫面的火花和彈簧效果、計時圈的波紋和絲滑程度（0.30.1）、音效好不好聽、購買數量視窗的樣子。
6. **花田閃退的修正（0.60.22）**：那位三星玩家更新後能不能開。他的存檔沒壞，更新就好，不用清資料。
7. **帳號與島（0.60.23～0.60.25）**：
   - A 登入 → 登出 → 沒玩過的 B 登入：應該是新島＋開場故事。
   - 登出 → 登回 A：島直接回來，不跳選擇。
   - A 登入 → 改用訪客模式：還在 A 的島；這時登入 B，拿不到 A 的島。
   - 沒網路時按登出：要提示「登出前要先把島上傳」，不能登出。

8. **0.70.0～0.71.0**（使用者有 Android 16 的手機最好）：
   - R8 混淆後：Google 登入、雲端同步、好友、排行榜都能用（CI 的模擬器冒煙測試只點過五個分頁）。
   - 清除資料後第一次設定：步驟 3 只問顯示在上層；按完成跳出閃退詢問卡片，兩側有留白。
   - 專注時：通知有倒數和進度條；Android 16 狀態列有倒數膠囊；開著封印守護時只有一則通知；暫停時文字正確；結束後通知消失。
   - 島嶼頁：海畫到狀態列底下、時間和電量是白色；切到其他分頁狀態列圖示顏色正常。
   - 頂欄：HP 和飽足數字不會消失；飽足條吃飽時是滿的。

## 7. 文件裡已知過時的地方

- PLAN 第 2 節「目前進度」還停在 0.6.0、97 個測試的描述，表格裡也還有「無障礙封鎖」。0.22.0 已經移除無障礙服務，改成封印守護（前景服務 + 使用情況存取 + 懸浮窗）。
- PLAN 第 2b 節說底部分頁是「島嶼、今日、專注、收藏、設定」，現在是「島嶼、今日、背包、商店、設定」，專注改從島嶼畫面的按鈕進入（0.22.0），平板上改成左側導覽列（0.29.0）。
- PLAN 第 6c 節的睡眠模式還寫著「需開啟封鎖模式的無障礙服務」，現在靠的是封印守護。
- PLAN 第 13 節的自動化測試數量（97）和測試類別表已經過時，目前約 410 個（2026-11-13）。
- 下一位整理 PLAN 時，建議以各版 release notes 為準，把這幾段重寫。

## 8. 建議的下一步

1. **Supabase**（使用者在 SQL Editor 跑；都可以重複跑）：
   - `neighbors.sql`、`tutorial.sql`（0.80.0 的摯友、幫忙蓋、留言板、重新下發教學）、`feedback_replies.sql`（0.80.3 的回覆回報與處理謝禮）。
   - `announcements_schedule.sql`、`announcements_admin.sql`（0.71.6～0.71.7 的管理員公告功能；`announcements_admin.sql` 也包含刪帳號時刪除公告確認紀錄）。
   - `feedback.sql`、`crash_reports.sql`（補線上缺的欄位，見 4.14）。
   - `security_fixes.sql` 整份（第 4～8 點是安全檢查第二輪，見 4.12），並到後台關掉 Email 和 Anonymous 登入。
2. **上 Play**：用 Android Studio 包最新的競賽版（目前 0.80.6，versionCode 8006）上傳到封閉測試 Alpha（見 3a）。最後一次確定上傳成功的是 6022；7107 有沒有傳過沒有紀錄，看 Play Console 的版本清單。
3. **隱私權政策和資料安全性**：Google 協作平台換成最新的 `privacy-policy.md`（含 0.80.0 的摯友、留言板，0.80.3 的管理員回覆）；Play Console 的資料安全性表單照 `data-safety.md` 加上公告確認紀錄和「訊息 → 其他應用程式內訊息」（留言板）。
4. **真機驗收**：照第 6 節；這幾版最該驗的是 R8 混淆後的 Google 登入和雲端同步、專注通知（Android 16 狀態列膠囊、暫停鈕）、小工具（新的今日進度要拿掉再放一次）。
5. **上傳金鑰的密碼**：找回來就填進 GitHub Secrets，Build AAB 才會綠；找不回來就申請重設上傳金鑰。
6. **封閉測試人數**：個人開發者帳號要 12 位以上、連續 14 天。OPPO Reno 13 那支裝不了的原因還沒確認（4.14）。
7. **比賽後**：換掉 repo 裡的測試金鑰；`verify_purchases` 設成 `on`（4.12）。
8. **可以考慮**：計時圈開頭結尾平太久（4.14）；沒開封印守護時讓專注通知和小工具也每分鐘更新（要加背景排程）；升 Robolectric 到 4.16 以上才能在 API 36 上測即時更新；追 `SignOutFlowTest` 偶爾逾時；伺服器端記錄島的主人（4.9 已知的縫 ②）；閃退紀錄提早上傳（4.10）；整理 PLAN（第 7 節）；等 `material3` 1.5.0 正式版再升 AGP 9 / compileSdk 37。

## 0.34.0：帳號與雲端存檔（另一個 session 加上）

- 設定頁「帳號與雲端存檔」：Google（`platform/GoogleSignIn.kt`）與帳號密碼（帳號換成 `<帳號>@users.islandsurvival.app` 的假信箱）。Supabase 直接走 REST（`platform/Cloud.kt`），沒有 SDK。
- 連線資訊在根目錄 `gradle.properties`：`supabaseUrl`、`supabaseAnonKey`（publishable key）、`googleWebClientId`（0.35.0 填入，Google Cloud 專案 `island-survival-513809`）。service_role / secret key 絕對不要放進來。
- 上架版（store）原本拿掉網路權限；0.34.0 起保留網路（雲端存檔要用），只拿掉安裝 APK 的權限。
- 後端 SQL 與登入設定：`docs/supabase/`。這個雲端容器的網路連不到 supabase.co，後端只能靠真機測。
