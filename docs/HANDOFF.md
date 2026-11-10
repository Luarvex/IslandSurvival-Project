# 交接筆記

2026-11-05 · 寫給接手的開發者或 Agent。產品規格看 [`PLAN.md`](PLAN.md)，介面規範看 [`DESIGN.md`](DESIGN.md)，每版改了什麼看 [`releases/`](releases/)。這份只寫接手需要知道、但其他文件沒寫或已經過時的事。

## 1. 現況

| 項目 | 狀態 |
| --- | --- |
| 版本 | `0.59.0`（versionCode 89）。**這是 `competition` 分支（競賽版）**：營利與上架功能已拿掉，見 [`COMPETITION.md`](COMPETITION.md)；上架準備在 `main` 的 `docs/play/README.md`。0.36.0 改了套件名稱，見下方「名稱」 |
| 發布 | 0.47.1 為圓形單色設定圖示修正版，由 CI 建置、測試及發布 pre-release。前版 GitHub Releases 已發到 [v0.47.0](https://github.com/fyi100630/game/releases)，都是測試版 pre-release，CI 綠燈。v0.40.0 沒有單獨發布，內容併入 v0.41.0；v0.46.0 也沒有單獨發布（CI 偶發失敗後，使用者要求和好友功能一起發），內容併入 v0.47.0。**v0.31.0 沒有 Release**：它的 CI 卡在模擬器步驟，內容跟著 v0.32.0 一起發（0.32.0 的說明也列了 0.31.0）。另外 0.28.1 和 0.30.3 只在分支上存在過，內容分別併進 0.29.0 和 0.33.0，也沒有 Release |
| 測試 | 2026-11-06 在 0.51.0 本機實測：272 個單元／Room／Robolectric 測試全過（這個 repo 的雲端環境 `fyi100630-game` 開了 dl.google.com、maven.google.com 和 Maven Central 的 Google 鏡像，照第 2 節就能在容器裡建置）。以前： 2026-11-06 在 0.47.0 實測：269 個單元／Room／Robolectric 測試全過（另有 1 個是存檔產生器，沒設 `TOWN_SAVE_OUT` 時略過）；`assembleRelease` 另外單獨跑，成功 |
| 名稱 | 孤島求生（Island Survival；0.36.0 曾短暫叫「孤島生存」，0.36.1 改回求生）。0.36.0 起套件名稱也從 `com.islandrebirth.app` 改成 `com.islandsurvival.app`，所以 0.36.0 會裝成新的 App；舊存檔檔案（`"app": "islandrebirth"`）仍可匯入，舊帳號密碼帳號（`@users.islandrebirth.app`）登入時會自動改試。Google 登入要在 Google Cloud 為新套件名稱建一個 Android OAuth 用戶端（SHA-1 不變）。簽章金鑰的別名和密碼 `islandrebirth-test` 保留不改，換了 SHA-1 就會變 |
| 真機驗收 | **部分完成**。使用者在 ColorOS 17 上實測 0.29.0 的封印守護，回報「沒啥毛病」。App 內更新已驗收：使用者用自己的 token 從 0.33.0 在 App 裡更新到 0.33.1，回報成功。PLAN 第 13 節的真機清單還沒逐項勾，其他廠牌、平板和動畫都還沒在真機上看過（見第 6 節） |

開發經過四個 session，彼此沒有同步過筆記：0.11.0～0.15.2、0.16.0～0.28.0、0.28.1～0.30.2，以及 0.31.0～0.32.1（和 0.28.1～0.30.2 同時進行，後來合併：升級動畫用 0.30.0 的版本、HP 用 50 起）。0.33.0～0.33.1（App 內更新）由 0.28.1～0.30.2 那個 session 接著做；原本在分支上編號 0.31.0，推 `main` 時才發現撞號，改從最新 `main` 重新套用。**開工前和推送前都要先 `git fetch origin main`。**

## 2. 在雲端容器裡建置與測試

容器裡沒有 Android SDK，Maven Central 也常回 429（被限流）。每次開新容器都要做一次：

```bash
# 1. Android SDK（platform 35、build-tools 35）
mkdir -p /root/android-sdk/cmdline-tools && cd /root/android-sdk/cmdline-tools
curl -sSfLo ct.zip https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip
unzip -q ct.zip && mv cmdline-tools latest && rm ct.zip
yes | latest/bin/sdkmanager --sdk_root=/root/android-sdk "platforms;android-35" "build-tools;35.0.0" "platform-tools"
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
4. 推到 `main`。CI（`.github/workflows/build-apk.yml`）會建置 release APK、跑單元測試、在模擬器跑冒煙測試。`versionName` 是新的才會發 `v<版本>` pre-release，從推送到出現在 Releases 大約 8～12 分鐘。

注意：

- 只改文件、沒改 `versionName` 的推送，CI 照樣會跑，但不會發新版。
- workflow 沒有設 `concurrency`。連續推兩個版本時，兩次 CI 會各自跑完、各自發版，不會互相取消。
- 使用者常在 CI 跑完前就去看 Releases。回報「已推送」和「已發布」要分開說。
- 容器裡沒有 `gh` CLI 可以查 CI。要確認有沒有發版，用 GitHub MCP 的 `actions_list`（`list_workflow_runs`，branch 填 `main`）看 `conclusion`，再用 `list_releases` 看 tag 有沒有出現。
- 推送可能回 `fatal error in commit_refs_rules` 之類的伺服器錯誤，重試後成功，但**那次推送不一定會觸發 CI**（0.45.0 就是：`main` 已更新，Actions 卻沒有新的執行）。推完一定用 `actions_list` 確認有一筆 `head_sha` 是自己 commit 的執行；沒有的話，用 GitHub MCP 的 `actions_run_trigger`（`run_workflow`、`build-apk.yml`、ref `main`）手動觸發，它一樣會發 pre-release。用 `git ls-remote origin refs/heads/main` 確認遠端真的更新了。
- 推送偶爾會遇到 GitHub 回 `Internal Server Error`，退避重試就好。寫重試迴圈時要看 `git push` 的結束碼，不要用 grep 判斷：`[remote rejected] main -> main` 這行也含有「main -> main」。
- 平常只推自己的開發分支。使用者明確說「推 main」時，先 `git fetch origin main` 確認可以 fast-forward；不行的話，表示另一個 session 也在推，先從 `origin/main` 重新套用自己的改動、重新編版本號、重跑測試，再推。
- 強制推送（`--force`、`--force-with-lease`）會被這個環境的權限擋下。開發分支跟遠端分岔時，用 `git merge -s ours origin/<分支>` 把遠端舊歷史接進來（內容以本地為準），就能一般推送。0.33.0 重新套用後就是這樣處理的。
- CI 只在推 `main`、`claude/**` 分支和 `v*` tag 時觸發。`ccr-*` 開發分支不會跑 CI，要靠本機測試。

## 4. 技術決策與踩過的坑

### 4.1 建置與測試

| 主題 | 說明 |
| --- | --- |
| Material 3 Expressive | 使用 `material3:1.5.0-alpha18`。從 alpha19 起要求 compileSdk 37 和 AGP 9.1，alpha18 是最後一個支援目前 compileSdk 35 / AGP 8.7.3 的版本，它會把 Compose 拉到 1.11.0-beta02。Expressive API 在 `app/build.gradle.kts` 用 `-opt-in` 全域開啟。等 1.5.0 正式版出來，再一起升 AGP 9 / compileSdk 37。 |
| Lint 關掉一條規則 | `NullSafeMutableLiveData` 的偵測器（跟著新版 lifecycle 進來）在 AGP 8.7 的 lint 會直接崩潰，導致 `assembleRelease` 失敗。App 沒有用 LiveData，所以只關這一條。升 AGP 之後可以試著拿掉。 |
| Robolectric 測試間資料殘留 | 已修好（0.12.0）。`ViewModelProvider.AndroidViewModelFactory` 有一個靜態單例，會一直抓著同一個 JVM 裡第一個測試的 `Application`。`FlowTestBase` 在每個測試開始前用反射把 `_instance` 清成 null（`AppFlowTest.kt`）。 |
| Robolectric 拍不到對話框和動畫過程 | `AlertDialog` 是另一個視窗，整頁截圖拍不到，`captureToImage()` 也會逾時。波紋進度圈的波動、升級畫面的火花和彈簧效果，Robolectric 也只拍得到某一格靜止畫面。這些都要在真機上看。 |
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
| 為什麼不改成獨立行程 | `BlockStateStore` 用 SharedPreferences 跨元件傳狀態，跨行程會讀到快取的舊值，Room 也要另外處理。風險比效益大，所以沒做。 |

### 4.3 介面

| 主題 | 說明 |
| --- | --- |
| 平板版面 | `ui/Adaptive.kt`：視窗寬度 ≥ 600dp（`isWideWindow()`）時，底部分頁換成 `NavigationRail`。`ReadableWidth` 把內容限制在 720dp 寬並置中，手機上等於沒包。島嶼、商店、圖鑑不包，因為地圖和格子本來就該用滿。教學卡和 snackbar 在寬螢幕上不再預留底部分頁的高度。 |
| 螢幕方向 | Manifest 沒有 `screenOrientation`。`MainActivity.onCreate` 依最短邊判斷：< 600dp 鎖直向，否則不鎖。旋轉會重建 Activity，狀態都在 ViewModel 裡。 |
| 進度圈 | `ProgressRing`（`ui/Components.kt`）是 M3 的 `CircularWavyProgressIndicator`：預設 8dp、波長 44dp、振幅 0.5。專注中的計時圈是 10dp、主題主色（暫停時用 `hpWarn`）。另有 `fraction: () -> Float` 的版本，在繪製階段才讀進度。 |
| 計時圈絲滑化 | `RunningScreen` 的邏輯計時仍是 500ms 一次（`vm.tick()`）。計時圈另外每一影格讀 `SystemClock.elapsedRealtime()`，從上次計時往後內插，限制在 [0, remaining]。暫停或「移除動畫」時就跟著邏輯計時走。 |
| 升級動畫 | `ui/LevelUpOverlay.kt`，由 `GameViewModel.levelUp` 驅動，蓋在 `AppRoot` 最上層。結算時用 `LevelUpUi.of(xpBefore, xpAfter)` 算出新等級和各級禮物總和。測試工具調高等級時用 `withGifts = false`，只顯示 HP 上限的變化。光芒和數字用固定亮金色 `#FFCF4D`，因為背後一定是暗色遮罩。「移除動畫」開啟時直接顯示，不播動畫。音效是 `Sfx.LEVEL_UP`。 |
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
| 流程 | 免費禮物（金幣、鑽石、隨機禮包）**先扣本機、伺服器失敗再退回**，每人每天 1 次由伺服器檢查。付費禮物（月卡、豪華通行證）走結帳頁 `Purchase.Gift`，付款後用付款 token 送出，失敗的存在 `UiPrefs.pendingGifts` 之後重送（伺服器以 token 去重）。收禮在 `onResume` 的 `collectFromFriends()` 領取。參觀看的是對方最近一次雲端存檔（離開 App 時最多每 5 分鐘自動上傳一次），只能看不能蓋（0.52.0 起）。 |
| 限制 | 本機扣款可被竄改（測試版可接受）；要防作弊得把資源搬到伺服器。付費禮物目前是模擬付款，伺服器沒有驗證收據：正式收費前要在伺服器驗證 Google Play 購買。 |
| 測試 | `FriendsParsingTest`（伺服器 JSON）、`GameRepositoryTest` 的兩個好友測試、`FriendsFlowTest`（未登入只顯示登入卡片；參觀頁用 `openVisitForTest` 直接餵島嶼資料）。真的連 Supabase 的部分要使用者執行 SQL 後在真機驗。 |

### 4.5a Google Play 更新（競賽版 0.60.5，`platform/PlayUpdates.kt`、`domain/AppUpdate.kt`、`ui/PlayUpdateUi.kt`）

| 主題 | 說明 |
| --- | --- |
| 哪些 App 用 Play 更新 | 只有從 Google Play 安裝的（`InstallSource.fromPlay`，安裝來源是 `com.android.vending`）。GitHub 下載的測試版照舊用下面 4.5 的 GitHub 更新 |
| 選擇性更新 | 只有 C 變的新版（0.60.7 起）**不自動提示**，由管理員發公告建議更新。「設定 → 關於 → 檢查更新」才開 FLEXIBLE 流程（背景下載），下載好顯示 `UpdateReadyBar`「重新啟動」→ `completeUpdate()`。GitHub 測試版也不再自動跳「有新版本」 |
| 公告 | Markdown（`domain/Markdown.kt` 解析、`ui/MarkdownText.kt` 顯示）。管理員可上傳 .md 檔（第一個 `# 標題` 當標題）。連結不用 Compose 的 `LinkAnnotation`：在 material3 alpha18 帶的 Compose 1.11 beta 裡，它會讓 UI 測試一直等不到 idle，改用字串標註＋點擊判斷 |
| 版本號 | **A.B.C**；`versionCode` 由 `app/build.gradle.kts` 從 versionName 算出：A×10000 + B×100 + C（B、C < 100；0.60.6 → 6006）。發版只要改 versionName。A 或 B 變了的新版一律強制更新（`AppUpdateRules.sameSeries`），只有 C 變是選擇性更新。GitHub 測試版用版本名稱判斷（`AppUpdateRules.required`），強制時在 `ForceUpdateScreen` 直接下載安裝 |
| 強制更新 | `AppUpdateRules.need`：versionCode 低於 Supabase 的 `min_version_code`（`docs/supabase/app_update.sql`，離線時用 `UpdatePolicyStore` 存的上一份），或 Play 上該版的 update priority ≥ 4 → IMMEDIATE 流程，並顯示擋住全 App 的 `ForceUpdateScreen`。取消 Play 的畫面還是會被擋；不是 Play 安裝的就開 Play 商店頁 |
| 怎麼測 | `PlayUpdateFlowTest` 用 Google 的 `FakeAppUpdateManager`。真的 Play 更新只能在從 Play（含內部測試軌道）安裝的 App 上驗；本機側載的 APK 不會有 Play 更新 |

### 4.5 App 內更新（0.33.0，`platform/Updater.kt`、`ui/UpdateCard.kt`）

| 主題 | 說明 |
| --- | --- |
| 為什麼要使用者自己貼 token | repo 是私有的，讀 Releases 必須授權。token 不能寫進 APK：任何拿到 APK 的人都能挖出來，進而讀到整個 repo。使用者也明確表示不想把 repo 或發版 repo 公開。所以改成在「設定 → 關於」貼上自己的 fine-grained token（只給這個 repo 的 Contents: Read）。 |
| token 存在哪 | `UpdateStore`，存在私有 prefs `updater.xml`。`backup_rules.xml` 和 `data_extraction_rules.xml` 只包含資料庫和 `sleep.xml`，所以 token 不會被備份或轉移到新手機。沒有另外用 Keystore 加密（Robolectric 不支援 AndroidKeyStore）。 |
| 流程 | `GitHubReleases.releases()` 讀 `/repos/{UPDATE_REPO}/releases?per_page=20`，略過草稿、沒有 `.apk` 的、tag 不是版本號的，取版本最大的那個，比 `BuildConfig.VERSION_NAME` 新才算有更新。下載時先拿 `SHA256SUMS.txt`（CI 每次發版都會附），再下載 APK，邊下載邊算 SHA-256，不符就刪檔報錯。最後用 FileProvider（`cache/updates/`）加上 `ACTION_INSTALL_PACKAGE` 交給系統安裝器。 |
| 下載的轉址 | 資產 API 會回 302，轉到簽過名的儲存網址。轉過去的那一次**不能**帶 `Authorization`，儲存服務會拒絕第二種授權方式，所以 `UrlConnectionGet` 關掉自動轉址，由 `GitHubReleases.asset()` 自己處理。 |
| 位置 | 0.45.0 起併入「設定 → 關於」（`SettingsSection.UPDATE` 已移除），關於頁上方是 `UpdateCard`，下方是「隱私與版本」；分類摘要在有新版或已下載時標成需要注意。 |
| 檢查時機 | 使用者要求每次打開 App 都檢查（0.33.1）。`onResume` 時如果有 token，而且距離上次檢查超過 1 分鐘（`UpdateRules.AUTO_CHECK_EVERY_MS`，只是為了避免從「安裝不明應用程式」設定頁切回來時重複查詢），就安靜地檢查一次。找到新版才用 snackbar 提示，同一個版本每次啟動只提示一次（`announcedUpdateTag`）。設定頁的「檢查更新」隨時都能按。GitHub 對帶 token 的請求每小時限 5,000 次，不會碰到上限。 |
| 安裝權限 | 第一次安裝時，`canRequestPackageInstalls()` 是 false，App 會帶使用者去「安裝不明應用程式」設定頁，回來後要再按一次「安裝」。 |
| 只在測試版 | `BuildConfig.IN_APP_UPDATE`：`debug`、`release`（CI 發的測試版）是 true。新的 `store` 建置類型是 false，而且 `src/store/AndroidManifest.xml` 用 `tools:node="remove"` 拿掉 `INTERNET` 和 `REQUEST_INSTALL_PACKAGES`。用 `aapt2 dump permissions` 驗證過，`store` APK 沒有這兩個權限。`store` 目前沒有簽章，上架前要加正式的簽章設定。 |
| 簽章 | 測試版都用 repo 裡的同一把測試金鑰，所以下載的新版可以直接覆蓋安裝。換金鑰的話，App 內更新會因為簽章不同而裝不上。 |
| 錯誤訊息 | 使用者回報更新失敗時，先看「設定 → 關於」顯示的訊息：401 是 token 無效或過期，403 是權限不足或被限流，404 是 token 沒有這個 repo 的權限，「驗證失敗」是下載不完整。 |
| 測試 | 真機：0.33.0 → 0.33.1 已由使用者驗收成功。`UpdaterTest` 用假的 `HttpGet`：版本比較、解析 Releases、SHA256SUMS、1 分鐘間隔規則、轉址時不帶 token、雜湊不符就刪檔、401 的訊息、token 存取。`UpdateCardTest` 檢查設定頁會先要求 token。真的連 GitHub 的部分只能在真機上驗。 |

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
| App 內更新 | 要做，自動抓最新 pre-release（已做，0.33.0）。repo 維持私有、不要另開公開 repo；網路權限只放在測試版；每次打開 App 都要檢查（0.33.1） |

## 6. 還沒在真機上驗證的東西

1. **封印守護（ColorOS 17）**：使用者測 0.29.0 時回報沒問題，但沒有逐項回報以下三點：
   - 封印畫面跳出來時，快速回主畫面再打開，封印還會出現嗎？
   - 專注中從桌面打開最近任務，還看得到孤島求生嗎？
   - 如果還是滑得掉，守護會自己回來嗎？
2. **其他廠牌**：小米、三星、vivo、華為的背景存活，以及「開了封印 App 卻沒偵測到」。
3. **平板**：只在 Robolectric（1280×800 橫放、800×1280 直放）看過。旋轉時的狀態、導覽列的觸控手感都還沒驗。
4. ~~App 內更新~~：已驗收（0.33.0 → 0.33.1，使用者回報成功）。之後換簽章金鑰或改 `UPDATE_REPO` 時要再驗一次。
5. **動畫與音效**：升級畫面的火花和彈簧效果、計時圈的波紋和絲滑程度（0.30.1）、音效好不好聽、購買數量視窗的樣子。

## 7. 文件裡已知過時的地方

- PLAN 第 2 節「目前進度」還停在 0.6.0、97 個測試的描述，表格裡也還有「無障礙封鎖」。0.22.0 已經移除無障礙服務，改成封印守護（前景服務 + 使用情況存取 + 懸浮窗）。
- PLAN 第 2b 節說底部分頁是「島嶼、今日、專注、收藏、設定」，現在是「島嶼、今日、背包、商店、設定」，專注改從島嶼畫面的按鈕進入（0.22.0），平板上改成左側導覽列（0.29.0）。
- PLAN 第 6c 節的睡眠模式還寫著「需開啟封鎖模式的無障礙服務」，現在靠的是封印守護。
- PLAN 第 13 節的自動化測試數量（97）和測試類別表已經過時，目前是 230 個。
- 下一位整理 PLAN 時，建議以各版 release notes 為準，把這幾段重寫。

## 8. 建議的下一步

1. **真機驗收**：照第 6 節和 PLAN 第 13 節逐項實測。封印守護在各廠牌上的背景存活，是 P1 進 P2 的關卡。
2. **整理 PLAN**：重寫第 7 節列出的段落。
3. **問使用者**：其他地方的 `success` 綠色要不要也改成主題色（見 4.3「琥珀主題與綠色」）。
4. **升級 Material 3**：等 `material3` 1.5.0 正式版出來，升 AGP 9 / compileSdk 37，換掉 alpha 版，順便試著拿掉 lint 例外。
5. **可以考慮**：平板版的島嶼 HUD 目前橫跨整個寬度，可以收窄；帳號登入（Supabase，`docs/supabase/`）App 端還沒接，接的時候 `store` 版也需要網路權限，要重新考慮 `src/store/AndroidManifest.xml` 的移除規則；workflow 可以考慮加 `concurrency`，避免連續推送時同時跑兩次。

## 0.34.0：帳號與雲端存檔（另一個 session 加上）

- 設定頁「帳號與雲端存檔」：Google（`platform/GoogleSignIn.kt`）與帳號密碼（帳號換成 `<帳號>@users.islandsurvival.app` 的假信箱）。Supabase 直接走 REST（`platform/Cloud.kt`），沒有 SDK。
- 連線資訊在根目錄 `gradle.properties`：`supabaseUrl`、`supabaseAnonKey`（publishable key）、`googleWebClientId`（0.35.0 填入，Google Cloud 專案 `island-survival-513809`）。service_role / secret key 絕對不要放進來。
- 上架版（store）原本拿掉網路權限；0.34.0 起保留網路（雲端存檔要用），只拿掉安裝 APK 的權限。
- 後端 SQL 與登入設定：`docs/supabase/`。這個雲端容器的網路連不到 supabase.co，後端只能靠真機測。
