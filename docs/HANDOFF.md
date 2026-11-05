# 交接筆記

2026-11-05 · 寫給接手的開發者或 Agent。產品規格看 [`PLAN.md`](PLAN.md)，介面規範看 [`DESIGN.md`](DESIGN.md)，每版改了什麼看 [`releases/`](releases/)。這份只寫「接手要知道、但其他文件沒寫或已經過時」的事。

## 1. 現況

| 項目 | 狀態 |
| --- | --- |
| 版本 | `0.30.2`（versionCode 46） |
| 發布 | GitHub Releases 已發到 [v0.30.2](https://github.com/fyi100630/game/releases)（測試版 pre-release） |
| 測試 | 2026-11-05 在 0.29.0 實測：211 個單元／Room／Robolectric 測試全過，`assembleRelease` 成功 |
| 名稱 | App 已改名「孤島求生」（0.17.0），程式套件名仍是 `com.islandrebirth.app` |
| 真機驗收 | **還沒做**。PLAN 第 13 節的真機清單全部未勾，封印守護、偵測、各廠牌背景存活都只在模擬器和 Robolectric 測過 |

0.11.0～0.15.2 由一個 session 完成，0.16.0～0.28.0 由另一個 session 接著做，兩邊沒有同步過筆記，所以下面「已知但文件沒寫」的部分特別重要。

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

- 完整測試大約 2～5 分鐘。截圖會輸出到 `build/screenshots/`，README 用的截圖要縮成 360 px 寬再放進 `docs/screenshots/`。
- GitHub CI 不需要這些設定，它直接連 Maven Central。

## 3. 發布流程

1. 改 `app/build.gradle.kts` 的 `versionCode`（+1）和 `versionName`。
2. 新增 `docs/releases/<版本>.md`，CI 會拿它當 release 說明。
3. 更新 `README.md` 的版本行，以及 `docs/PLAN.md` 開頭的版本表。
4. 推到 `main`。CI（`.github/workflows/build-apk.yml`）會建置 release APK、跑單元測試、在模擬器跑冒煙測試；`versionName` 是新的才會發 `v<版本>` pre-release，大約 8～10 分鐘。

注意：

- 只改文件、沒改 `versionName` 的推送，CI 照樣會跑，但不會發新版。
- 推送偶爾會遇到 GitHub 回 `Internal Server Error`，退避重試就好。寫重試迴圈時要看 `git push` 的結束碼，不要用 grep 判斷：`[remote rejected] main -> main` 這行也含有「main -> main」。

## 4. 技術決策與踩過的坑

| 主題 | 說明 |
| --- | --- |
| Material 3 Expressive | 使用 `material3:1.5.0-alpha18`。從 alpha19 起要求 compileSdk 37 和 AGP 9.1，alpha18 是最後一個支援目前 compileSdk 35 / AGP 8.7.3 的版本，它會把 Compose 拉到 1.11.0-beta02。Expressive API 在 `app/build.gradle.kts` 用 `-opt-in` 全域開啟。等 1.5.0 正式版出來，再一起升 AGP 9 / compileSdk 37。 |
| Lint 關掉一條規則 | `NullSafeMutableLiveData` 的偵測器（跟著新版 lifecycle 進來）在 AGP 8.7 的 lint 會直接崩潰，導致 `assembleRelease` 失敗。App 沒有用 LiveData，所以只關這一條。升 AGP 之後可以試著拿掉。 |
| **Robolectric 測試間資料殘留** | **原因已找到，也修好了**（0.12.0）：`ViewModelProvider.AndroidViewModelFactory` 有一個靜態單例，會一直抓著同一個 JVM 裡第一個測試的 `Application`，所以後面測試的 ViewModel 讀到的都是第一個 App 的資料庫和 SharedPreferences。`FlowTestBase` 在每個測試開始前用反射把 `_instance` 清成 null（`AppFlowTest.kt`）。PLAN 第 12、14 節原本把它列為「待查明、以固定執行順序繞過」，已同步改正。 |
| Robolectric 拍不到對話框 | `AlertDialog` 是另一個視窗，整頁截圖拍不到，`captureToImage()` 也會逾時。對話框的長相要在真機上看。 |
| 測試要找空地 | 起始島上本來就有建築。要點地圖放東西的測試，請從「有領土、沒焦土、沒建築」的格子挑（參考 `BuildUndoRedoTest.freeTiles()`），不要寫死座標。 |
| ViewModel 層測試 | `BuildUndoRedoTest` 直接 new `GameViewModel(app)`，用「idle 主執行緒 + 短暫 sleep」的方式等到條件成立。要測依賴 StateFlow 的邏輯時，記得等 Flow 也同步（例如 `vm.inventory.value`），不能只等資料庫。 |
| 音效 | `res/raw/sfx_*.ogg` 全部由 `tools/generate_sfx.py` 合成（numpy + ffmpeg），沒有外部素材，重跑會產生位元組完全相同的檔案。檔案都做了峰值正規化，實際播放音量在 `platform/Sounds.kt` 的 `Sfx.volume` 裡調。音效只用波形檢查過，沒有人實際聽過。 |
| Material 圖示 | 介面圖示（`Glyph`）的路徑資料直接寫在 `ui/MaterialSymbols.kt`，沒有引入好幾 MB 的 `material-icons-extended`。新增圖示時，先用瀏覽器把 SVG 路徑畫出來確認形狀。遊戲數值、道具、建築用的是 `ui/PixelIcons.kt` 的像素 `Badge`。 |
| 主題配色 | `ui/Palettes.kt`：琥珀就是原版手調色票（`AmberLight` / `AmberDark`），其餘 8 種用 CIELAB 色調依 M3 規則產生。`PalettesTest` 檢查每種配色、淺色和深色，文字對比都 ≥ 4.5:1，新增配色時這個測試會擋。 |
| 禮包定價 | `domain/Bundles.kt` 的 `BundlePricing`：內容物照商店價換成金幣價值，用第一個金幣方案換算新台幣，鑽石用第一個鑽石方案換算，相加後 × 0.8，再四捨五入到 5 元。所以金幣或鑽石方案一改價，禮包價格會自動跟著變。 |

## 5. 待決策（使用者還沒回覆）

- **禮包價格四捨五入到 5 元**：使用者給的公式是「× 0.8」，四捨五入到 5 元是開發時自己加的。使用者說先不用管，維持現狀。
- ~~琥珀主題裡的薄荷綠~~：已決定改成琥珀色（0.29.0，`secondaryContainer` 淺色 `#FFDDB5`、深色 `#6A3B0E`）。`secondary` 本身仍是綠色，沒有被要求改。

## 5.1 ColorOS 17 實機回報（0.29.0 修正，待真機確認）

使用者用 ColorOS 17 實機測試，權限全開，回報兩個問題：

1. **快速回主畫面再打開，可以繞過封印**。原因：`ForegroundTracker` 每次輪詢都把查詢起點推到「當下時間 − 2 秒」，ColorOS 寫入 usage event 有延遲，晚超過 2 秒的「App 回到前景」事件就永遠讀不到。現在查詢起點改以「最新一筆 resumed 事件的時間 − 5 秒」為準（最多回看 10 分鐘），延遲寫入的事件之後一定讀得到。`ForegroundTrackerTest` 有模擬這個情況。
2. **從最近任務滑掉 App，封印就失效**。ColorOS 會連前景服務一起殺掉。現在封印生效期間（專注或睡眠時段，待命時不算）用 `AppTask.setExcludeFromRecents(true)` 把 App 從最近任務藏起來，讓使用者沒有卡片可以滑；`onTaskRemoved` 和 `onDestroy` 時如果還需要守護，就用 `setAndAllowWhileIdle` 排一個鬧鐘，交給 `GuardBootReceiver` 重新啟動守護。注意：這個鬧鐘不是精確鬧鐘，系統可能延後觸發；如果 ColorOS 滑掉時等同強制停止，鬧鐘也會被清掉。

兩項都只在 Robolectric 測過，要在 ColorOS 17 上再驗一次。

## 5.2 平板版面（0.29.0）

- 判斷依據在 `ui/Adaptive.kt`：視窗寬度 ≥ 600dp（`isWideWindow()`）就把底部分頁換成 `NavigationRail`；`ReadableWidth` 把內容限制在 720dp 寬並置中，手機上等於沒包。
- 島嶼和商店不包 `ReadableWidth`（地圖、建築格子本來就該用滿）；圖鑑頁也沒包，因為它是格子。
- Manifest 拿掉了 `screenOrientation="portrait"`，改在 `MainActivity.onCreate` 依最短邊判斷：< 600dp 鎖直向，否則不鎖。旋轉會重建 Activity，狀態都在 ViewModel 裡。
- 封印畫面（懸浮窗）的內容也限制寬度，天空背景仍是滿版。
- `TabletScreensTest`（1280×800 橫放）和 `TabletPortraitScreensTest`（800×1280 直放）負責拍平板截圖，並檢查左側導覽列存在。README 的平板截圖橫向縮成 720px 寬。
- 只在 Robolectric 看過，沒有在實體平板上看過。

## 5.3 使用者回報（0.29.1）

- ColorOS 17 實機測試：0.29.0 的封印守護目前沒有問題。
- 專注計時圈原本 16dp 粗、預設波長、固定 `success` 綠，使用者覺得太粗太密很醜。已改細、改疏，並改成主題主色。
- 「允許 1 分鐘專注」「自由設定等級」不見了：這是 0.24.0 起的設計（測試工具預設隱藏），在設定最下方的版本號點 7 次就會出現。沒有改程式。

## 5.4 升級動畫與初始 HP（0.30.0）

- 使用者要求初始 HP 回到 50。`EconomyRules.HP_MAX_START`、`HP_START` 改回 50，每級 +2 保留（0.28.0 加的）。0.28.0 改 60 時連帶調整的測試期望值已改回。已經在玩、Lv1 HP 60 的島，下次結算會被壓回上限 50。
- 升級動畫在 `ui/LevelUpOverlay.kt`，由 `GameViewModel.levelUp` 驅動（結算時用 `LevelUpUi.of(xpBefore, xpAfter)` 算出），蓋在 `AppRoot` 最上層。一次連升多級時，禮物是各級加總。音效沿用原本的 `Sfx.LEVEL_UP`。
- Robolectric 只拍得到動畫結束的畫面，火花和彈簧效果要在真機上看。
- 0.30.2 起測試工具調高等級也會播（`LevelUpUi.of(..., withGifts = false)`，金幣、開拓旗不顯示，只顯示 HP 上限）；`AppFlowTest` 原本等「等級設為」提示消失的步驟改成關掉升級畫面。

## 5.5 計時圈更新頻率（0.30.1）

使用者回報專注計時圈約一秒才跳一次。`RunningScreen` 的邏輯計時是 500ms 一次（`vm.tick()`），圈以前直接用那個時間。現在圈另外用 `withInfiniteAnimationFrameMillis` 每一影格讀 `SystemClock.elapsedRealtime()`，從上次計時往後內插，並限制在 [0, remaining] 之間；進度在繪製階段才讀（`ProgressRing(fraction: () -> Float)`），不會每影格重組。用 `withInfiniteAnimationFrameMillis` 而不是 `withFrameMillis`，是為了讓 Compose 測試不會一直等它閒下來。

## 6. 文件裡已知過時的地方

- PLAN 第 2 節「目前進度」還停在 0.6.0、97 個測試的描述，表格裡也還有「無障礙封鎖」。0.22.0 已經移除無障礙服務，改成封印守護（前景服務 + 使用情況存取 + 懸浮窗）。
- PLAN 第 13 節的自動化測試數量（97）和測試類別表已經過時，目前是 204 個。
- 下一位整理 PLAN 時，建議以各版 release notes 為準，把這兩節重寫。

## 7. 建議的下一步

1. **真機驗收**：照 PLAN 第 13 節的清單逐項實測，尤其是封印守護在小米、三星、OPPO / ColorOS 上的背景存活，以及「開了封印 App 卻沒偵測到」這個問題。這是 P1 進 P2 的關卡。
2. 在真機上看一次：音效好不好聽、購買數量視窗的樣子、Expressive 的形狀變化和彈簧動畫。
3. 處理第 5 節的兩項待決策。
4. 等 `material3` 1.5.0 正式版出來，升 AGP 9 / compileSdk 37，換掉 alpha 版。
