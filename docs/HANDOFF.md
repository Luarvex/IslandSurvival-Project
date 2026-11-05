# 交接筆記

2026-11-05 · 寫給接手的開發者或 Agent。產品規格看 [`PLAN.md`](PLAN.md)，介面規範看 [`DESIGN.md`](DESIGN.md)，每版改了什麼看 [`releases/`](releases/)。這份只寫接手需要知道、但其他文件沒寫或已經過時的事。

## 1. 現況

| 項目 | 狀態 |
| --- | --- |
| 版本 | `main` 上是 `0.30.2`（versionCode 46，程式最後改動在 `ce5432f`）。開發分支上另有 `0.30.3`（versionCode 47）尚未推到 `main`，見下方「未發布」 |
| 發布 | GitHub Releases 已發到 [v0.30.2](https://github.com/fyi100630/game/releases)，都是測試版 pre-release |
| 測試 | 2026-11-05 在 0.30.3 實測：215 個單元／Room／Robolectric 測試全過，`assembleRelease` 成功；`main`（0.30.2）的 CI 綠燈 |
| 未發布 | `0.30.3`：0.28.0～0.29.1 的舊存檔在 Lv1 會顯示「HP 60/50」，改成回到前景時先把 HP 壓回上限（`GameRepository.clampHpToMax()`）。等使用者同意後推 `main` 發版 |
| 名稱 | App 已改名「孤島求生」（0.17.0），程式套件名仍是 `com.islandrebirth.app` |
| 真機驗收 | **部分完成**。使用者在 ColorOS 17 上實測 0.29.0 的封印守護，回報「沒啥毛病」。PLAN 第 13 節的真機清單還沒逐項勾，其他廠牌、平板和動畫都還沒在真機上看過（見第 6 節） |

開發經過三個 session，彼此沒有同步過筆記：0.11.0～0.15.2、0.16.0～0.28.0、0.28.1～0.30.3。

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
- 截圖會輸出到 `SCREENSHOT_DIR`。README 用的手機截圖縮成 360 px 寬，平板橫放截圖縮成 720 px 寬，放進 `docs/screenshots/`。
- 建置日誌裡會出現一段 ASM 的 `java.lang.NegativeArraySizeException`（`Frame.merge`），不影響結果，結束碼仍是 0，可以忽略。
- GitHub CI 不需要這些設定，它直接連 Maven Central。

## 3. 發布流程

1. 改 `app/build.gradle.kts` 的 `versionCode`（+1）和 `versionName`。
2. 新增 `docs/releases/<版本>.md`，CI 會拿它當 release 說明。
3. 更新 `README.md` 的版本行、`docs/PLAN.md` 開頭的版本表，以及這份文件第 1 節。
4. 推到 `main`。CI（`.github/workflows/build-apk.yml`）會建置 release APK、跑單元測試、在模擬器跑冒煙測試。`versionName` 是新的才會發 `v<版本>` pre-release，從推送到出現在 Releases 大約 8～12 分鐘。

注意：

- 只改文件、沒改 `versionName` 的推送，CI 照樣會跑，但不會發新版。
- workflow 沒有設 `concurrency`。連續推兩個版本時，兩次 CI 會各自跑完、各自發版，不會互相取消。
- 使用者常在 CI 跑完前就去看 Releases。回報「已推送」和「已發布」要分開說。
- 推送偶爾會遇到 GitHub 回 `Internal Server Error`，退避重試就好。寫重試迴圈時要看 `git push` 的結束碼，不要用 grep 判斷：`[remote rejected] main -> main` 這行也含有「main -> main」。
- 平常只推自己的開發分支。使用者明確說「推 main」時，先 `git fetch origin main` 確認可以 fast-forward，再 `git push origin HEAD:main`。
- 容器裡沒有 `gh` CLI 可以查 CI。要確認有沒有發版，用 GitHub MCP 的 `actions_list`（`list_workflow_runs`，branch 填 `main`）看 `conclusion`，再用 `list_releases` 看 tag 有沒有出現。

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
| 琥珀主題與綠色 | `ui/Theme.kt` 的 `AmberLight` / `AmberDark`：`secondaryContainer` 已從薄荷綠改成琥珀色（淺色 `#FFDDB5`、深色 `#6A3B0E`）。`secondary` 本身仍是綠色，使用者沒有要求改。另外，`GameTokens.success`（固定綠色）仍用在今日目標達成時的進度圈、結算頁的今日進度條、封印權限的勾選圖示和付款成功頁。使用者嫌過計時圈的綠色醜，這些地方要不要改，還沒問過。 |
| Material 圖示 | 介面圖示（`Glyph`）的路徑資料直接寫在 `ui/MaterialSymbols.kt`，沒有引入好幾 MB 的 `material-icons-extended`。新增圖示時，先用瀏覽器把 SVG 路徑畫出來確認形狀。遊戲數值、道具、建築用的是 `ui/PixelIcons.kt` 的像素 `Badge`。 |
| 主題配色 | `ui/Palettes.kt`：琥珀就是原版手調色票，其餘 8 種用 CIELAB 色調依 M3 規則產生。`PalettesTest` 檢查每種配色的淺色和深色，文字對比都 ≥ 4.5:1，新增配色時這個測試會擋。 |
| 音效 | `res/raw/sfx_*.ogg` 全部由 `tools/generate_sfx.py` 合成（numpy + ffmpeg），沒有外部素材，重跑會產生位元組完全相同的檔案。播放音量在 `platform/Sounds.kt` 的 `Sfx.volume` 調整。 |

### 4.4 數值

| 主題 | 說明 |
| --- | --- |
| HP | `domain/Settlement.kt` 的 `EconomyRules`：最高 HP 50 起、每級 +2（Lv10 = 68、Lv100 = 248），新島 HP 50。0.28.0～0.29.1 曾經是 60 起，使用者要求改回 50（0.30.0）。調低上限時，舊存檔的 HP 會超過新上限，所以 `GameViewModel.applyHunger()` 會先呼叫 `repo.clampHpToMax()`（0.30.3）。改數值時，`SettlementTest`、`GameRepositoryTest` 和 `AppFlowTest` 裡的「HP 50/50」都要跟著改。 |
| 升級禮 | `LevelRewards`（`domain/Island.kt`）：每級金幣 30 + 10 × 等級，開拓旗 1 面（5 的倍數級給 3 面）。帳本鍵是 `levelup:<等級>`，每個等級只送一次。測試工具設定等級不送。 |
| 禮包定價 | `domain/Bundles.kt` 的 `BundlePricing`：內容物照商店價換成金幣價值，用第一個金幣方案換算新台幣，鑽石用第一個鑽石方案換算，相加後 × 0.8，再四捨五入到 5 元。金幣或鑽石方案一改價，禮包價格會自動跟著變。 |
| 測試工具 | 「允許 1 分鐘專注」和「自由設定等級」從 0.24.0 起預設隱藏。在設定最下方的版本號上點 7 次就會出現。使用者曾以為功能不見了，再被問到時直接這樣回答。 |

## 5. 使用者的決定

| 事項 | 決定 |
| --- | --- |
| 琥珀主題的薄荷綠 | 改成琥珀色（已做，0.29.0） |
| 禮包價格四捨五入到 5 元 | 「先不用管」，維持現狀 |
| 初始 HP | 要 50（已做，0.30.0）。每級 +2 的成長沒有被要求改，所以保留了 |
| 計時圈 | 太粗、太密、綠色太醜（已改，0.29.1）；要絲滑前進，不要一秒一跳（已改，0.30.1） |
| 升級 | 要有動畫（已做，0.30.0）；測試工具改等級也要播（已做，0.30.2） |
| 平板 | 要適配，截圖放 README（已做，0.29.0） |

## 6. 還沒在真機上驗證的東西

1. **封印守護（ColorOS 17）**：使用者測 0.29.0 時回報沒問題，但沒有逐項回報以下三點：
   - 封印畫面跳出來時，快速回主畫面再打開，封印還會出現嗎？
   - 專注中從桌面打開最近任務，還看得到孤島求生嗎？
   - 如果還是滑得掉，守護會自己回來嗎？
2. **其他廠牌**：小米、三星、vivo、華為的背景存活，以及「開了封印 App 卻沒偵測到」。
3. **平板**：只在 Robolectric（1280×800 橫放、800×1280 直放）看過。旋轉時的狀態、導覽列的觸控手感都還沒驗。
4. **動畫與音效**：升級畫面的火花和彈簧效果、計時圈的波紋和絲滑程度（0.30.1）、音效好不好聽、購買數量視窗的樣子。

## 7. 文件裡已知過時的地方

- PLAN 第 2 節「目前進度」還停在 0.6.0、97 個測試的描述，表格裡也還有「無障礙封鎖」。0.22.0 已經移除無障礙服務，改成封印守護（前景服務 + 使用情況存取 + 懸浮窗）。
- PLAN 第 2b 節說底部分頁是「島嶼、今日、專注、收藏、設定」，現在是「島嶼、今日、背包、商店、設定」，專注改從島嶼畫面的按鈕進入（0.22.0），平板上改成左側導覽列（0.29.0）。
- PLAN 第 6c 節的睡眠模式還寫著「需開啟封鎖模式的無障礙服務」，現在靠的是封印守護。
- PLAN 第 13 節的自動化測試數量（97）和測試類別表已經過時，目前是 215 個。
- 下一位整理 PLAN 時，建議以各版 release notes 為準，把這幾段重寫。

## 8. 建議的下一步

1. **真機驗收**：照第 6 節和 PLAN 第 13 節逐項實測。封印守護在各廠牌上的背景存活，是 P1 進 P2 的關卡。
2. **整理 PLAN**：重寫第 7 節列出的段落。
3. **問使用者**：其他地方的 `success` 綠色要不要也改成主題色（見 4.3「琥珀主題與綠色」）。
4. **升級 Material 3**：等 `material3` 1.5.0 正式版出來，升 AGP 9 / compileSdk 37，換掉 alpha 版，順便試著拿掉 lint 例外。
5. **可以考慮**：平板版的島嶼 HUD 目前橫跨整個寬度，可以收窄；workflow 可以考慮加 `concurrency`，避免連續推送時同時跑兩次。
