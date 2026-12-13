# 孤島求生 決賽技術準備（prepare.md）

> 對象：團隊成員，準備決賽時教授的技術提問。
> 版本：`competition` 分支，App 0.85.14。
> 目標：搭配這份文件打開程式碼，能掌握八到九成的程式在做什麼、為什麼這樣設計，被問到技術細節時答得出來。

App 的程式路徑都從 `app/src/main/java/com/islandsurvival/app/` 開始，下面簡寫成 `domain/Focus.kt` 這樣。伺服器 SQL 在 `docs/supabase/`。行號會隨修改變動，找不到時用名稱搜尋（Android Studio：`Ctrl+Shift+F`）。

## 目錄

0. [怎麼用這份文件](#0-怎麼用這份文件)
1. [先懂這 10 個觀念](#1-先懂這-10-個觀念)
2. [專案地圖與技術選型](#2-專案地圖與技術選型)
3. [App 啟動、畫面切換與狀態](#3-app-啟動畫面切換與狀態)
4. [專注計時：FocusEngine 狀態機](#4-專注計時focusengine-狀態機)
5. [封印：怎麼擋住 App](#5-封印怎麼擋住-app)
6. [事後檢查：ViolationJudge](#6-事後檢查violationjudge)
7. [結算：Settlement.compute](#7-結算settlementcompute)
8. [資料層：Room、Repository、帳本](#8-資料層roomrepository帳本)
9. [土地養分、HP、大火與 Game Over](#9-土地養分hp大火與-game-over)
10. [島嶼：建築、土地、繪圖、繁榮度、等級](#10-島嶼建築土地繪圖繁榮度等級)
11. [每日系統與小遊戲](#11-每日系統與小遊戲)
12. [帳號、雲端存檔與同步](#12-帳號雲端存檔與同步)
13. [伺服器端：Supabase 與資料安全](#13-伺服器端supabase-與資料安全)
14. [好友與社交](#14-好友與社交)
15. [營運功能：公告、信件、活動、禮包碼、更新](#15-營運功能公告信件活動禮包碼更新)
16. [其他 Android 功能](#16-其他-android-功能)
17. [管理後台](#17-管理後台)
18. [測試（被問到時）](#18-測試被問到時)
19. [已知限制：誠實的答法](#19-已知限制誠實的答法)
20. [教授可能問的技術問題](#20-教授可能問的技術問題)
21. [附錄：重要數值一覽](#21-附錄重要數值一覽)

---

## 0. 怎麼用這份文件

1. **先讀第 1 章**。不懂這 10 個觀念，後面的程式會看不懂。
2. **第 3～8 章是核心，每個人都要讀**：一場專注從開始、封印、檢查、結算到存檔，這條線講得出來，八成的問題就答得出來。
3. 第 9～17 章可以分工，每人負責幾章，讀完講給其他人聽。
4. 每章都有「**一句話講法**」：先背熟，再讀細節。
5. 讀的時候打開對應的檔案，看函式上方的 `/** ... */` 註解。程式裡的註解是英文，但都是在解釋「為什麼」，很值得讀。
6. 第 20 章的問題，自己先試著回答，再對照答案。

---

## 1. 先懂這 10 個觀念

| 觀念 | 白話解釋 | 在專案裡的例子 |
|---|---|---|
| **Kotlin** | Android 官方推薦的語言，比 Java 簡潔、對空值（null）更安全 | 整個 App |
| **`data class`** | 只用來裝資料的類別，自動有比較、複製（`copy`）功能。我們幾乎不直接改資料，而是 `copy` 出新的一份 | `FocusSession`、`PlayerState` |
| **`object`** | 全程式只有一份的物件，像一包工具函式 | `FocusEngine`、`Settlement`、`HungerRules` |
| **`enum class`** | 固定的幾個選項 | `FocusStatus`（RUNNING、PAUSED、COMPLETED…）、`BuildingType`（500 多款建築） |
| **`sealed interface`** | 「只有這幾種可能」的型別，編譯器會檢查每一種都處理了 | `Route`（現在在哪一頁） |
| **純函式** | 只看輸入、算出輸出，不讀檔案、不連網、不看時間。同樣輸入一定同樣輸出 | `Settlement.compute`、`FocusEngine.normalize` |
| **Coroutine／`suspend`** | Kotlin 的非同步寫法：讀資料庫、連網路這種要等的事，寫成 `suspend fun`，在背景執行、不卡住畫面 | `repo.settle(...)`、`cloud.upload(...)` |
| **Flow** | 會持續送出新值的資料流。資料庫一改，畫面自動更新 | `repo.player`、`repo.buildings` |
| **Jetpack Compose** | 用 Kotlin 函式描述畫面（`@Composable`），狀態一變，畫面自動重畫，不用手動改元件 | 所有 `ui/*.kt` |
| **Room** | Google 的手機資料庫工具，底層是 SQLite。用註解標示資料表，寫 SQL 查詢 | `data/Entities.kt`、`data/GameDao.kt` |

兩個貫穿全專案的設計原則：

- **規則和畫面分開**：遊戲規則都寫在 `domain/`，是純 Kotlin，不碰 Android。好處是可以單獨驗證每條規則，也不怕畫面改版把規則弄壞。
- **時間是「算」出來的，不是「數」出來的**：計時不是每秒減一，而是記下「開始的那一刻」，要用時再用「現在」去減。App 被關掉、手機重開機，都能重算回來。

---

## 2. 專案地圖與技術選型

### 2.1 資料夾

| 資料夾 | 檔案數 | 內容 | 最重要的檔案 |
|---|---|---|---|
| `domain/` | 48 | 遊戲規則（純函式） | `Focus.kt`、`Settlement.kt`、`Island.kt`、`Hunger.kt` |
| `data/` | 6 | 手機資料庫與存檔 | `GameRepository.kt`（約 1,700 行）、`Entities.kt`、`Backup.kt` |
| `platform/` | 17 | 跟 Android 系統打交道 | `Guard.kt`、`Blocker.kt`、`Cloud.kt`、`AutoSave.kt` |
| `ui/` | 57 | 畫面、繪圖 | `GameViewModel.kt`（約 5,000 行）、`IsoIsland.kt` |
| `MainActivity.kt` | 1 | App 入口 | 決定顯示哪一頁、疊哪些對話框 |
| `docs/supabase/` | 35 份 SQL | 伺服器資料表與函式 | `schema.sql`、`friends.sql`、`ops.sql` |

主程式約 38,000 行 Kotlin。

### 2.2 技術選型（被問「為什麼用這個」時）

| 技術 | 版本 | 為什麼選 |
|---|---|---|
| Kotlin + Jetpack Compose | Compose BOM 2024.12 | Android 官方現在主推的寫法；畫面跟著狀態自動更新，程式量比舊的 XML 少很多 |
| Material 3 | 1.5.0-alpha | Google 最新的設計系統，支援動態配色、深色模式 |
| Room | 2.6.1 | 官方資料庫工具，編譯時就檢查 SQL 寫對沒；支援交易（transaction）和 Flow |
| Coroutines | 1.9.0 | 非同步程式寫起來像一般程式，不用一層層 callback |
| Supabase（PostgreSQL） | — | 開源的雲端後端：資料庫、登入、伺服器函式一次到位；有免費方案；資料表層級的權限控管（RLS） |
| Credential Manager | 1.3.0 | Google 現行的登入 API，一個按鈕用 Google 帳號登入 |
| Play In-App Update | 2.1.0 | 從 Google Play 提示更新、強制更新 |
| 最低 Android 8.0（API 26），目標 Android 16（API 36） | — | 涵蓋絕大多數手機；Google Play 要求新 App 的目標版本要夠新 |

注意：App 連網路用的是 Java 內建的 `HttpURLConnection`，**沒有**用 Retrofit、OkHttp 這類函式庫，也沒有 Firebase。依賴越少，App 越小、要審查的第三方程式越少。

---

## 3. App 啟動、畫面切換與狀態

**一句話講法**：MainActivity 只負責把畫面畫出來；所有狀態和流程都在 GameViewModel，它在 App 啟動時初始化資料、啟動兩個背景迴圈，畫面再依它的狀態決定顯示什麼。

### 3.1 MVVM 架構

```
畫面（@Composable，ui/*.kt）
   │ 使用者按按鈕 → 呼叫 vm.startFocus(25)
   ▼
GameViewModel（ui/GameViewModel.kt）
   │ 呼叫規則算結果、呼叫 Repository 存資料
   ├─▶ 規則（domain/）  純函式
   ├─▶ GameRepository（data/）  唯一能改存檔的地方
   └─▶ 平台功能（platform/）  封印、通知、雲端
   ▲
   │ 狀態改變（mutableStateOf / Flow）→ 畫面自動重畫
```

這叫 **MVVM**（Model–View–ViewModel）。ViewModel 有一個重要特性：手機旋轉、切換深色模式時，畫面會重建，但 ViewModel 不會被清掉，狀態不會遺失。

### 3.2 狀態怎麼存

GameViewModel 裡的狀態有兩種：

- `var xxx by mutableStateOf(...)`：Compose 的狀態，例如 `message`（底部提示）、`route`（現在在哪一頁）、`adChest`。值一改，用到它的畫面自動重畫。
- `val player: StateFlow<PlayerState?> = repo.player.stateIn(...)`：把資料庫的 Flow 轉成畫面能讀的狀態。資料庫裡玩家資料一變，畫面就跟著變。

### 3.3 App 啟動時發生什麼（`GameViewModel` 的 `init`，約第 1088 行）

1. `repo.ensureInitialized()`：第一次開啟就建立新島（玩家資料、5×5 起始土地、島主小屋）。
2. 決定要不要顯示登入頁（雲端有設定、還沒登入、也沒選「先不登入」）。
3. `refreshRoleAndNews()` 讀身份組和公告；`refresh()` 處理還沒結算的專注；`checkWheel()` 檢查今天的轉盤；`uploadCrashes()` 上傳閃退紀錄。
4. 啟動兩個背景迴圈（都綁在 `viewModelScope`，ViewModel 結束時自動停止）：
   - 每 **5 分鐘** `autoSaveTick()` 自動存檔；
   - 每 **1 分鐘** `applyHunger()` 更新土地養分、`refreshWeather()` 更新天氣。

每次 App 回到前景，`onResume()`（約第 1299 行）會重新整理：結算、每日資料、養分、轉盤、天氣、檢查更新、收朋友的禮物和消息、檢查雲端存檔衝突。

### 3.4 畫面切換

- `Tab`（`GameViewModel.kt` 約第 93 行）：底部五個分頁，島嶼、任務、背包、商店、我的；另有專注頁（不在底部列）。
- `Route`（約第 108 行）：`sealed interface`，代表全螢幕的頁面，例如 `Tabs`（一般分頁）、`Visit`（拜訪朋友的島）、`Gift`、`Result(sessionId)`（專注結果）、`Stats`。
- `MainActivity.kt` 的 `AppRoot` 看 `vm.route` 決定畫哪一頁，再把各種對話框（升級、Game Over、轉盤、寶箱…）疊在上面。

### 3.5 同時發生的事怎麼處理

專注相關的操作都包在 `sessionLock.withLock { ... }`（一把 `Mutex` 鎖）裡。例如「封印畫面暫停了專注」和「玩家在 App 裡按暫停」同時發生，鎖會讓它們一個一個來，不會互相覆蓋。

---

## 4. 專注計時：FocusEngine 狀態機

**檔案**：`domain/Focus.kt`、`domain/Time.kt`

**一句話講法**：專注不是每秒倒數，而是記下開始時的三種時間，任何時候都用「現在」重新算出已經專注多久。所以 App 被關掉、手機重開機、玩家亂改時間，都算得回來，也抓得出來。

### 4.1 三種時鐘（`TimeReading`）

| 時鐘 | 來源 | 特性 | 用途 |
|---|---|---|---|
| `wallMs` 牆上時間 | `System.currentTimeMillis()` | 玩家可以改 | 重開機後的備用、查使用紀錄 |
| `elapsedMs` 開機以來的時間 | `SystemClock.elapsedRealtime()` | **改不了**，但重開機會歸零 | 沒重開機時，計時以它為準 |
| `bootCount` 開機次數 | `Settings.Global.BOOT_COUNT` | 每開機一次 +1 | 判斷有沒有重開機 |

`AndroidTimeSource`（`platform/Platform.kt`）一次讀三個。規則程式只看到 `TimeSource` 這個介面，所以要驗證時可以塞一個假的時鐘進去。

### 4.2 狀態

`FocusStatus`：`RUNNING`（進行中）、`PAUSED`（暫停）、`COMPLETED`（完成）、`ABANDONED`（放棄，或選擇「一定要使用」被封印的 App）、`EMERGENCY`（緊急退出，不罰也不給獎勵，一天 2 次）、`UNVERIFIED`（完成了，但中途重開機，時間無法完全驗證）。

```
RUNNING ──pause()──▶ PAUSED ──resume() 或暫停額度用完──▶ RUNNING
   │                                               │
   ├── 時間到（normalize 偵測）──▶ COMPLETED（重開機過則 UNVERIFIED）
   ├── abandon() ──▶ ABANDONED
   └── emergencyExit() ──▶ EMERGENCY
```

### 4.3 核心：`normalize`（約第 134 行）

每次需要知道專注狀態時都先呼叫它，它會：

1. **偵測重開機**：`sameBoot` 檢查開機次數沒變、開機時間沒倒退。重開機過就標記 `crossedReboot = true`，之後改用牆上時間計算。
2. **偵測改時間**：比較「牆上時間過了多久」和「開機時間過了多久」，差超過 **2 分鐘**（`CLOCK_DRIFT_TOLERANCE_MS`）就標記 `clockChanged = true`。
3. **暫停額度用完就自動恢復**：暫停最多 **2 次**、合計 **5 分鐘**（`MAX_PAUSES`、`PAUSE_BUDGET_MS`）。
4. **時間到了就完成**：已專注時間 ≥ 目標，就變成 `COMPLETED`（重開機過則 `UNVERIFIED`），並算出精確的結束時間（扣掉超過的部分）。

已專注時間的算法（`rawActiveMs`）：

```
總經過時間 = 沒重開機 ? (現在開機時間 − 開始開機時間) : (現在牆上時間 − 開始牆上時間)
已專注 = 總經過時間 − 已結束的暫停總長 − 進行中的暫停長度
```

### 4.4 為什麼這樣設計（常被問）

- **App 被系統殺掉也不怕**：只要資料庫裡有開始時間，下次打開 `refresh()` 一算就知道完成了沒。
- **不能用改時間作弊**：沒重開機時用的是開機時間，玩家改不了；改了牆上時間也會被 `clockChanged` 抓到，那場的違規紀錄只做參考。
- 畫面上的倒數每秒呼叫 `tick()`，只是為了更新顯示；真正的判定永遠是 `normalize`。

### 4.5 開始一場專注（`GameViewModel.startFocus`，約第 4287 行）

```kotlin
val s = FocusEngine.start(minutes, now)   // 建立 RUNNING 的 session，記下三種時間
val id = repo.insertSession(s, focusLabel) // 存進資料庫，拿到編號
publish(s.copy(id = id))                   // 更新畫面、同步封印快照、更新桌面小工具
```

專注時間可選 15、25、30、45、60、90、120、180 分鐘（`PRESET_MINUTES`），上限 180。

---

## 5. 封印：怎麼擋住 App

**檔案**：`domain/Blocking.kt`、`platform/Blocker.kt`、`platform/Guard.kt`、`domain/SystemApps.kt`、`platform/Sleep.kt`

**一句話講法**：專注期間，一個前景服務每 0.5 秒讀一次「使用情況存取」的事件，找出現在最前面的 App；如果是玩家選擇封印的，就用「顯示在其他應用程式上層」的權限蓋上封印畫面。系統 App 一律不封印。

### 5.1 用到的權限

| 權限 | 用途 |
|---|---|
| 使用情況存取（`PACKAGE_USAGE_STATS`） | 讀「哪個 App 什麼時候到前景」 |
| 顯示在其他應用程式上層（`SYSTEM_ALERT_WINDOW`） | 蓋上封印畫面 |
| 前景服務（`FOREGROUND_SERVICE`、`FOREGROUND_SERVICE_SPECIAL_USE`） | 讓守護程式在背景持續執行，通知列會常駐一則通知 |
| 開機完成（`RECEIVE_BOOT_COMPLETED`） | 重開機後把守護程式叫回來 |
| 通知（`POST_NOTIFICATIONS`） | 倒數、完成通知 |
| 精確鬧鐘（`SCHEDULE_EXACT_ALARM`） | 睡眠模式準時啟動 |

**沒有用無障礙服務（AccessibilityService）**：它能讀到所有畫面內容，隱私疑慮大，Google Play 審查也很嚴。我們只需要知道「是哪個 App」，不需要知道畫面內容。

### 5.2 流程

1. **快照**：`publish()` → `FocusSync.apply()`（`platform/Blocker.kt`）用 `BlockState.from(...)` 算出一份快照：哪場專注、封印哪些套件名稱、什麼時候結束（同時存開機時間和牆上時間兩種）、暫停到什麼時候。快照存在 SharedPreferences（`BlockStateStore`），**守護服務不用碰資料庫就能判斷**。
2. **啟動服務**：`FocusGuard.sync()`（`Guard.kt` 約第 187 行）判斷需不需要（專注中或睡眠時段），需要就啟動 `FocusGuardService`。
3. **輪詢**：服務的 `watch()` 迴圈每 **500 毫秒**（`POLL_MS`）：
   - 用 `ForegroundTracker.poll()` 讀使用事件（`UsageStatsManager.queryEvents`），只看 `MOVE_TO_FOREGROUND`（App 到前景）事件，取最新的一筆，就是現在在前面的 App。每次只查「上次查到的時間」之後的事件，省電。
   - `onForeground(fg)` 判斷要不要擋。
   - 沒有專注也不在睡眠時段時，改成每 **30 秒**才醒來一次（`STANDBY_POLL_MS`），省電。
4. **判斷**：`BlockPolicy.shouldBlock()`（`Blocking.kt`）：不是自己的 App、在封印清單裡、不是 Toast 小提示、專注進行中而且不在暫停 → 擋。另外，系統 App（電話、設定、權限對話框、分享選單）、通知欄、輸入法一律不擋（`SystemApps.isSystem`、`isTransient`）。
5. **封印畫面**：`ShieldOverlay` 用 `WindowManager` 加一個 `TYPE_APPLICATION_OVERLAY` 視窗蓋在最上層，內容是 `ui/ShieldScreen.kt`。玩家可以：回到專注（回桌面）、暫停（有額度時）、或選「一定要使用」，這場就算失敗（`failForSealedApp`，像放棄一樣結算）。
6. **紀錄**：每次擋下都用 `BlockLog.blocked()` 記一筆，結果頁看得到。

### 5.3 可靠性的細節

- **重開機**：`GuardBootReceiver` 收到開機廣播就呼叫 `FocusGuard.sync()`；快照裡同時有牆上時間，重開機後還能算出剩多久。
- **服務被滑掉**：`onStartCommand` 回傳 `START_STICKY`，系統會盡量重新啟動它；專注中 App 也會從最近使用清單藏起來（`RecentsGuard`），因為有些手機滑掉 App 卡片會連服務一起關。
- **前景服務的通知**：Android 規定背景長時間執行的服務要顯示通知，我們把它做成專注倒數（`platform/FocusLive.kt`），一舉兩得。
- **各廠牌的省電機制**：小米、OPPO 等會主動關掉背景服務。`domain/BlockerPlan.kt` 依廠牌（`RomFamily`）產生要開的設定清單，`ui/BlockerSetupUi.kt` 一步步帶玩家設定。

### 5.4 睡眠模式

`platform/Sleep.kt`：設定就寢時段後，`BedtimeAlarm` 用 `AlarmManager` 在就寢前 10 分鐘把守護服務叫起來，就寢時段內所有非系統 App 都會被封印（`SleepMode.shouldBlock`）。白天服務會關掉，不會整天掛著通知。

---

## 6. 事後檢查：ViolationJudge

**檔案**：`domain/Violations.kt`

**一句話講法**：專注結束後，一次讀出這段時間的 App 使用紀錄，配對出被封印的 App 在前景的每一段時間；合計超過 8 秒的，那段時間就不算專注。

### 6.1 為什麼還要事後檢查

封印畫面是即時的，但可能失效：權限被關掉、服務被省電機制殺掉、封印前那半秒。事後檢查是第二道防線，而且只在結束時查一次，不會在背景一直耗電。

### 6.2 演算法（`judge`，約第 36 行）

1. 只看被封印的 App 的事件，照時間排序。
2. **配對**：每個「到前景」配上之後的「到背景」，算出一段使用時間。兩端都看到的標記為 `HIGH`（可信）；只看到一端的標記為 `LOW`（不可信）。
3. **裁切**：只保留落在專注時間內的部分。
4. **合併**：同一個 App 兩段間隔 **3 秒**以內的併成一段（`MERGE_GAP_MS`，App 內切換頁面會產生短暫空檔）。
5. **扣掉暫停時間**：暫停時本來就可以用。
6. **門檻**：短於 **8 秒**的不算（`GRACE_MS`，誤觸、看通知預覽）。

### 6.3 結果怎麼用（重要）

在 `Settlement.compute` 裡：

- **只有 `HIGH` 的違規**才算數；
- 違規時間從已專注時間中扣掉：`有效分鐘 = (已專注 − 違規時間) ÷ 60000`；
- **不另外扣 HP**。程式註解寫得很清楚：用了被封印的 App 本身不處罰（封印畫面已經擋了），只是那段時間不算專注。真正會失敗的，只有在封印畫面上主動選「一定要使用」。
- 改過系統時間的那場（`clockChanged`），違規紀錄只當參考，不扣時間。

> 注意：作品說明書寫「若有則扣除 HP」，**和現在的程式不一致**，口頭報告請以這裡為準，說明書也建議修正。

### 6.4 申訴

`AppealRules`：玩家可以對違規紀錄申訴（家人借用、紀錄有誤、有急事），每 7 天 2 次。離線沒有人審核，所以採信任制，但限制次數。

---

## 7. 結算：Settlement.compute

**檔案**：`domain/Settlement.kt`（`compute` 約第 199 行）、`domain/Daily.kt`、`domain/Rewards.kt`、`domain/LevelScale.kt`

**一句話講法**：專注結束時，用一個純函式一次算出經驗、金幣、HP、土地養分的變化，回傳新的玩家狀態和一串帳本紀錄；同樣的輸入一定得到同樣的結果。

### 7.1 誰呼叫它

```
GameViewModel.settleLocked()（約第 4359 行）
  ├─ 讀使用紀錄 → ViolationJudge.judge()
  └─ repo.settle()（data/GameRepository.kt 約第 183 行，一個資料庫交易）
        ├─ 存違規紀錄
        ├─ Settlement.compute(...)  ← 純函式
        ├─ 寫帳本標記 settle:<編號>，寫失敗就代表結算過了，整個結束
        ├─ 寫帳本明細、更新玩家、升級禮物、通行證點數
        ├─ 修復／燒毀土地
        └─ 標記這場「已結算」
```

### 7.2 輸入

這場專注、違規、玩家狀態、今天日期、時區、燒焦和完好的土地、亂數、有沒有防火護符、島上的燈數（夜晚加成）、友誼加成、是不是礦坑、繁榮度加成、限時活動加成。

**所有會影響結果的東西都從參數傳進來**，函式自己不讀資料庫、不看時間。這就是「純函式」。

### 7.3 計算順序

1. **換日**：`rolledTo(today)` 把每日計數歸零（今天專注分鐘、緊急退出次數）。
2. **有效分鐘**：已專注時間扣掉 `HIGH` 違規時間。
3. **土地養分**：算到專注開始為止的流失 → 專注期間不流失 → 完成的話補養分（白天補 1.5 倍）→ 再算到現在的流失。
4. **基本獎勵**（`DailyRules.focusReward`，`Daily.kt` 第 28 行），依今天已專注多久分段計算（今日目標預設 60 分鐘）：

   | 今天累計 | 每分鐘經驗 | 每分鐘金幣 |
   |---|---|---|
   | 目標以內 | 2 | 3 |
   | 目標 ～ 2 倍目標 | 2 | 1 |
   | 超過 2 倍目標 | 1 | 0 |

   設計目的：鼓勵「每天一點」，而不是一天狂刷。
5. **長度加成**：完成的專注再乘 `1 + min(分鐘, 120) / 120`（25 分鐘 ×1.21、60 分鐘 ×1.5、120 分鐘 ×2）。
6. **等級倍率**（`LevelScale.kt`）：經驗 ×(1 + (等級−1)/20)、金幣 ×(1 + (等級−1)/12)。
7. **依狀態**：
   - `COMPLETED`：基本獎勵；今天第一次完成 +20 HP；回血 = 每 5 分鐘 1 HP × 長度加成（上限 30）× **低血量加成**（HP 越低回越多，最多 2 倍）；深夜回血 ×1.5；修好一塊燒焦的土地。
   - `UNVERIFIED`：只給基本獎勵，不動 HP。
   - `ABANDONED`：已專注的分鐘只給少量經驗；**剩下的時間越多扣越多**：HP 扣 `5 + 剩餘分鐘 × 0.5`（上限 40）、金幣扣 `剩餘分鐘 × 1.5`。
   - `EMERGENCY`：不扣也不給，記一次緊急退出。
8. **時段**（`DayPhase`，依專注開始的時間）：清晨 5–8 點經驗 ×1.2、下午 12–18 點金幣 ×1.1、夜晚 18–23 點依島上燈飾數加金幣、深夜回血較多、白天補養分較多。
9. **道具**：經驗之書 ×2、專注之茶 ×1.5、金幣磁鐵 ×1.5、雙倍金幣券 ×2 等。
10. **友誼加成**（取友誼最高的那位，Lv10 各 +15%）→ **繁榮度加成**（每級 +2%）→ **限時活動加成**。
11. **礦坑**：星期一的碼錶專注，每 5 分鐘一顆鑽石、不給金幣。
12. **HP 與大火**：HP 夾在 0 到上限之間；歸零時有防火護符就擋下（變 1），否則整片完好的土地燒焦（建築還在，可以修）。
13. **Game Over**：HP 從大於 0 掉到 0，等級 −1、經驗回到該級起點（`GameOverRules`）。
14. **產生帳本紀錄** `LedgerDelta`：XP、COINS、HP、DIAMONDS 各一筆。

### 7.4 算例（教授可能請你們實際算一次）

Lv1、今天第一場、目標 60 分鐘、下午 3 點開始、完成 25 分鐘、HP 全滿、沒有其他加成：

| 步驟 | 經驗 | 金幣 |
|---|---|---|
| 基本：25 分鐘都在目標內 | 25 × 2 = 50 | 25 × 3 = 75 |
| 長度加成 ×(1 + 25/120) ≈ ×1.208 | 60 | 91 |
| Lv1 等級倍率 ×1 | 60 | 91 |
| 下午金幣 ×1.1（整數除法） | 60 | 100 |

HP：今天第一次完成 +20；回血 25 ÷ 5 = 5 × 1.208 ≈ 6，HP 全滿所以低血量加成 ×1.0 → +6。合計 +26，但會被 HP 上限夾住。

### 7.5 為什麼這樣設計

- 規則很多（違規、時段、道具、友誼、繁榮、活動、Game Over），寫成一個純函式，每種組合都能直接代入驗證，不用真的跑一場專注。
- 所有數值都集中在幾個 `object`（`EconomyRules`、`HpRules`、`DailyRules`、`FocusRewards`），要調平衡只改一個地方。
- 中間大量用**整數運算**（例如 `coins * 11 / 10`），避免浮點誤差讓同樣的輸入在不同手機上算出不同結果。

---

## 8. 資料層：Room、Repository、帳本

**檔案**：`data/Entities.kt`、`data/GameDao.kt`、`data/GameDatabase.kt`、`data/GameRepository.kt`、`data/Mappers.kt`

**一句話講法**：所有遊戲資料存在手機的 SQLite 資料庫（用 Room 管理），只有 GameRepository 能改；每一筆獎勵都寫進帳本，而且有不能重複的編號，所以不會重複發放。

### 8.1 八張資料表（`Entities.kt`）

| 資料表 | 內容 |
|---|---|
| `player` | 玩家（只有一列，id = 1）：經驗、HP、金幣、鑽石、開拓旗、連續天數、土地養分、道具效果… |
| `focus_session` | 每一場專注：開始時間、三種時鐘錨點、狀態、暫停、結算結果 |
| `focus_event` | 專注中的事件：違規、被擋下的紀錄 |
| `blocked_app` | 玩家選的封印 App |
| `building` | 島上的建築：種類、座標、建立時間 |
| `tile` | 土地：座標、是否擁有、是否燒焦、是否用旗子開拓 |
| `ledger` | **帳本**：每一筆貨幣變化，含唯一編號 |
| `inventory` | 背包：建築和道具的數量 |

`Mappers.kt` 負責「資料庫的列（Entity）」和「規則用的資料（domain）」互相轉換。規則程式完全不知道資料庫長什麼樣子。

### 8.2 DAO 與 Flow

`GameDao.kt` 用註解寫 SQL：

```kotlin
@Query("SELECT * FROM player WHERE id = 1")
fun observePlayer(): Flow<PlayerEntity?>   // 回傳 Flow：資料一改就自動送出新值
```

Repository 把它轉成 `val player: Flow<PlayerState>`，ViewModel 再轉成畫面用的 `StateFlow`。所以**買東西、結算之後，畫面上的金幣會自己更新**，不用手動刷新。

### 8.3 交易（transaction）

會同時改好幾張表的操作，都包在 `db.withTransaction { ... }`。例如結算要寫帳本、改玩家、改土地、改專注紀錄：**要嘛全部成功，要嘛全部不算**，不會出現「金幣加了但專注沒標記結算」的半成品。

### 8.4 帳本與冪等鍵

`ledger` 表的 `idempotencyKey` 欄位有**唯一索引**（`Entities.kt` 第 137 行）。冪等的意思是「同一件事做幾次，結果都和做一次一樣」。

```kotlin
val marker = dao.insertLedger(LedgerEntity(..., idempotencyKey = "settle:$sessionId", ...))
if (marker == -1L) return@withTransaction entity   // 插入失敗 = 已經結算過，直接結束
```

（`insertLedger` 使用「衝突就忽略」，重複時回傳 −1。）

常見的編號：`settle:42`（第 42 場結算）、`quest:日期:任務`、`claim:x:y`（開拓土地）、`milestone:14`（連續第 14 天）、`wheel:日期`、`event:日期:2`、`giftcode:代碼`、`adminmail:編號`、`gift:編號`（朋友的禮物）、`bond:好友:等級`。

好處：

- 連點兩次、App 在結算途中當掉重來，都只會入帳一次；
- 帳本就是完整的歷史：成就、存檔健檢都從帳本推算。

### 8.5 資料庫版本升級（Migration）

`GameDatabase.kt`：目前是第 **10** 版。每次加欄位都寫一個 `Migration`（例如 `MIGRATION_9_10`），用 SQL `ALTER TABLE` 加欄位，**舊玩家更新 App 後資料不會遺失**。`exportSchema = true` 會把每一版的結構存成 JSON，可以比對。

---

## 9. 土地養分、HP、大火與 Game Over

**檔案**：`domain/Hunger.kt`、`domain/GameOver.kt`、`domain/Vacation.kt`、`platform/Reminders.kt`

**一句話講法**：不專注，土地養分會照時間慢慢流失；見底後每 10 分鐘扣一次 HP；HP 歸零起大火、掉一級。專注會補養分，也會回血。

### 9.1 公式（`HungerRules`）

- 養分上限：`100 + 10 × (等級 − 1)`（Lv1 100、Lv100 1,090）。
- 從空到滿（見底）要幾小時：`48 + 30 × (等級 − 1) / 99`（Lv1 48 小時、Lv100 78 小時）；加上升級禮物增加的上限，實際約 Lv1 2 天、Lv50 3 天、Lv100 4 天。
- 每一點養分的時間：`總時數 ÷ 上限`（Lv1 每 12 分鐘一點）。
- 見底後：每 **10 分鐘**扣 **10 HP**（隨等級放大）。
- 專注補養分：每分鐘 2 點（隨上限放大）。

### 9.2 精確的時間消耗（`advance`，第 54 行）

`updatedAtMs` 只往前推「真的換成養分點數或扣血」的時間，零頭留到下次。所以**不管每分鐘算一次、還是隔三天才打開 App 算一次，結果都一樣**。時鐘被調回去也只會暫停，不會倒扣。

### 9.3 其他

- **休息券**：今天暫停流失。**度假模式**：整段暫停，回來時 `VacationRules.end()` 把那段時間跳過。
- **提醒**：`HungerRules.outlook()` 算出「幾點會見底、幾點 HP 歸零」，`Reminders.kt` 用 `AlarmManager` 在危險前 **30 分鐘**發通知。
- **煙與火**：HP 低於上限 40% 小屋冒煙、低於 20% 島上起火（只是畫面效果），歸零才真的燒土地。
- **Game Over**（`GameOverRules`）：HP 從大於 0 變成 0 時，等級 −1、經驗回到該級起點，畫面在 `ui/GameOverOverlay.kt`。

---

## 10. 島嶼：建築、土地、繪圖、繁榮度、等級

**檔案**：`domain/Island.kt`、`domain/World.kt`、`domain/Prosperity.kt`、`domain/Categories.kt`、`ui/IsoIsland.kt`、`ui/IslandCanvas.kt`、`ui/ExtraSprites.kt`

**一句話講法**：建築資料寫在一張列舉清單裡；擺放前由規則檢查合不合法；畫面用等角投影公式把格子座標換成螢幕座標，再由遠到近畫出來。

### 10.1 建築（`BuildingType`）

`enum class`，500 多款，每款有：中英文名稱、金幣價格、可否移除、可否購買、解鎖等級、鑽石價格、季節、大小（1×1 或 2×2）。分類（房屋、攤位、植物、燈飾…）在 `Categories.kt`。

**為什麼用 enum**：存檔裡只存名稱字串（例如 `"PALM"`），程式更新後名稱不變，舊存檔照樣讀得到；新增建築只要在清單加一行。

### 10.2 擺放檢查（`IslandRules.checkPlace`，約第 653 行）

依序檢查：可購買 → 季節 → 等級 → 在領土內（`fits`，2×2 建築要四格都在）→ 沒被佔（地板只和地板衝突、其他建築只和非地板衝突）→ 不在燒焦的地 → 金幣夠 → 鑽石夠。回傳 `PlaceCheck` 列舉，每種結果都有對應的提示文字。

通過後 `GameRepository.place()` 在交易裡扣錢、寫帳本、存建築。

### 10.3 土地（`World.kt`）

- 起始是中間的 **5×5**（`IslandRules.SIZE`），島主小屋在 (4,4)。
- 世界沒有邊界，地形（草地、沙灘…）用座標的**雜湊函式**算出來（`World.terrainAt`），不用存在資料庫。
- 開拓：用開拓旗佔領和領土相鄰的格子（`Territory.frontier`、`checkClaim`），開拓旗從每日任務拿。收回時要確保剩下的土地還連在一起（`connected`）。

### 10.4 等角投影（`ui/IsoIsland.kt` 的 `IsoGeometry`，約第 120 行）

```
格子 (x, y) 的螢幕座標：
  畫面X = (x − y) × W / 2
  畫面Y = (x + y) × W / 4 − 高度
反過來（點螢幕找格子，tileAt）：
  a = 畫面X ÷ (W/2)、b = (畫面Y + 高度) ÷ (W/4)
  x = floor((a + b)/2 + 0.5)、y = floor((b − a)/2 + 0.5)
```

W 是一格的寬度，鏡頭再做縮放（0.5～4.5 倍）和平移。

**畫的順序**：依 `x + y` 由小到大畫（遠的先畫、近的後畫，近的蓋住遠的），這叫**畫家演算法**。

**效能**：土地和建築先畫到一張點陣圖快取起來，縮放停止 0.25 秒後才用新解析度重畫，平常移動只移動那張圖。

### 10.5 像素圖

所有建築、角色、圖示**都是用程式碼定義的像素圖**（`ExtraSprites.kt`、`PixelIcons.kt`、`WalkerSprites.kt`），沒有外部圖片檔。好處：App 小、可以程式換色、沒有版權問題。

### 10.6 繁榮度（`Prosperity.kt`）

- 每棟建築的分數 ≈ `√(價格) ÷ 2`（鑽石換算成 150 金幣）。用平方根，避免一兩棟很貴的建築就壓過整座蓋滿的島。
- 每格土地 5 分；撿到的小物 10 分、里程碑建築 40 分。
- 11 級門檻：0、100、300、600、1,000、1,500、2,200、3,000、4,000、5,500、7,500（荒島 → 海上樂園）。
- 每級專注金幣、經驗各 +2%；第 3、6、9 級回血再 +10%。

### 10.7 等級（`Progression`，`Island.kt` 約第 865 行）

- 升到下一級要的經驗：`round(60 × 等級^1.25)`，最高 Lv100。
- HP 上限：Lv1 50，每升一級增加 5～20（越高級增加越多），Lv100 1,239。
- 升級禮物（`LevelRewards`）：金幣、開拓旗、道具，部分等級還加 HP 上限和養分上限；每個等級只送一次（帳本編號）。

---

## 11. 每日系統與小遊戲

**一句話講法**：每個玩法都是「一份規則檔 + 一個畫面檔」；每天的內容用「日期」當亂數種子決定，所以同一天每個人看到的一樣，重開 App 也不會變，玩家沒辦法重抽。

| 系統 | 規則 | 畫面 | 重點 |
|---|---|---|---|
| 每日任務 | `DailyQuests`（`Daily.kt`） | `TodayTab.kt` | 每天 3 個，完成拿開拓旗 |
| 連續天數 | `StreakRules`（`Daily.kt`） | `TodayTab.kt` | 第 3、7、14 天送營火、燈塔、風車，每 14 天一輪 |
| 每日寶箱 | `DriftLoot`（`Daily.kt`） | `TodayTab.kt` | 達成今日目標後開，隨機撿到小物 |
| 每日轉盤 | `DailyWheel`（`Wheel.kt`） | `WheelUi.kt` | 依權重抽獎，一天一次（`wheel:日期`） |
| 島上事件 | `IslandEvent`、`EventSchedule`（`Leisure.kt`） | `EventUi.kt` | 見下 |
| 釣魚 | `FishingRules`、`FishFight`（`Leisure.kt`） | `LeisureUi.kt` | 見下 |
| 星期一礦坑 | `MineRules`（`Store.kt`） | `StoreUi.kt` | 每週一一次碼錶專注，每 5 分鐘一顆鑽石 |
| 月通行證 | `MonthlyPass`、`WeeklyGoals`（`Pass.kt`） | `PassUi.kt` | 50 階、每 100 點一階，每月 1 號重置 |
| 成就 | `AchievementRules`（`Achievements.kt`） | — | 從帳本和統計判斷 |
| 島民與攤位 | `Islander`、`StallRules`（`Village.kt`）、`Affection`（`Leisure.kt`） | `VillageUi.kt` | 房子越多島民越多；攤位用完成的專注分鐘「充電」，滿了玩營業小遊戲收錢 |
| 新手教學 | — | `Tutorial.kt`、`Coach.kt` | 露米帶的 4 章，每步要實際操作；`Coach` 畫箭頭指出要按哪裡 |
| 章節故事 | `StoryChapter`（`Story.kt`） | `StoryOverlay.kt` | 升到特定等級播放 |
| 新手任務 | `NewbieTask`（`Store.kt`） | `TodayTab.kt` | 全部完成送大禮包 |

### 11.1 島上事件（`EventSchedule.slots`，`Leisure.kt` 約第 415 行）

```kotlin
val r = Random(date.toEpochDay() * 7919 + 17)   // 用日期當種子
val count = 3 + r.nextInt(3)                     // 每天 3～5 個
val events = IslandEvent.entries.shuffled(r).take(count)
```

第一個午夜出現，其餘分散在 9:00～22:00，至少間隔一小時。每個只出現到下一個出現為止，錯過就沒了。玩法有 6 種（`EventPlay`）：連點、三選一、限時收集、蓄力條（`HoldGauge`）、翻牌記憶、順序記憶。表現越好獎勵越多。

### 11.2 釣魚

- 魚餌：每天免費 2 次，今天每專注 15 分鐘多 1 次，最多 10 次（`casts`）。
- 拋竿力道越大，稀有魚的機率越高（`weight`）；咬鉤的魚由「日期 + 第幾竿 + 力道」決定（`bite`），重開 App 不會變。
- 收線（`FishFight`）：魚安靜時點才有效，掙扎時點會拉斷線；越稀有越難。

---

## 12. 帳號、雲端存檔與同步

**檔案**：`platform/Cloud.kt`、`platform/GoogleSignIn.kt`、`domain/BrowserAuth.kt`、`domain/Account.kt`、`data/Backup.kt`、`platform/AutoSave.kt`

**一句話講法**：用 Google 帳號登入；整座島匯出成一份 JSON（歷史資料壓縮過），上傳時伺服器用版本號檢查有沒有別支手機也存過；換手機登入就把它載回來。

### 12.1 登入

1. `GoogleSignIn.kt` 用 Android 的 **Credential Manager**（`GetSignInWithGoogleOption`）跳出 Google 帳號選單，拿到 Google 的 ID Token。
2. `CloudClient` 把 ID Token 交給 Supabase（`/auth/v1/token?grant_type=id_token`），換回我們自己的 **access token**（JWT，約 1 小時有效）和 **refresh token**。
3. 手機沒有 Google Play 服務時，改用瀏覽器登入：`BrowserAuth.kt` 用 **PKCE** 流程（`grant_type=pkce`），登入完由網址導回 App。
4. `token()`（`Cloud.kt` 約第 271 行）：access token 快過期（剩 1 分鐘）就用 refresh token 自動換新；伺服器說登入已失效，就清掉並請玩家重新登入。

### 12.2 呼叫伺服器（`call`，約第 659 行）

用 `HttpURLConnection` 發 HTTPS 請求：

- 標頭 `apikey`：專案的**公開金鑰**（publishable key），任何人拿到都只能做 RLS 允許的事；
- 標頭 `Authorization: Bearer <access token>`：代表「我是誰」；
- 伺服器函式都走 `POST /rest/v1/rpc/<函式名>`（`rpc`）；
- 連線逾時 15 秒、讀取逾時 30 秒；錯誤統一轉成 `CloudException`，畫面再翻成中文提示。

### 12.3 存檔格式（`Backup.export`）

- 把八張資料表逐列轉成 JSON，加上部分設定（SharedPreferences）。
- **只會一直變多的表**（`focus_session`、`focus_event`、`ledger`）用 **gzip 壓縮再 Base64 編碼**，放在 `packed` 欄位：一年的歷史 JSON 超過 2 MB，壓縮後約 0.2 MB。島本身（土地、建築）不壓縮，因為伺服器要讀它來算排行榜、給朋友參觀。
- gzip 不寫時間戳，所以**同一座島匯出的內容完全相同**。
- 格式版本 `FORMAT = 2`；舊版 App 看到看不懂的格式，會請玩家更新，而不是讀一半。

### 12.4 自動存檔（`AutoSave.kt`）

- 每 5 分鐘存一次到手機，每 3 次（15 分鐘）上傳一次；完成專注、升級後 30 秒內也會上傳。
- **指紋**（`fingerprint`）：把存檔 JSON 去掉匯出時間後算 **SHA-256**，和上次上傳的比，**島沒變就不上傳**，省流量。
- 離線上傳失敗：用 Android 的 **JobScheduler**（`CloudUploadJob`）排一個「有網路時執行」的工作，連上網自動補傳。
- 超過伺服器上限（2 MB）、版本衝突、沒登入：不重試，直接告訴玩家。

### 12.5 上傳與衝突（伺服器 `save_game`，`schema.sql` 第 145 行）

這是**樂觀鎖**（optimistic locking）：

1. 手機上傳時帶上「我上次看到的版本號」（`p_expected_revision`）。
2. 伺服器鎖住那一列（`for update`），比對現在的版本號，不一樣就丟出 `save_conflict`（代表另一支手機在中間也存過）。
3. 一樣就把舊版本存進 `save_history`（**只保留最近 3 份**），寫入新存檔，版本號 +1。
4. App 收到衝突，就讓玩家選要保留哪一份，不會默默覆蓋。

同時伺服器會**標記可疑存檔**（`flagged`）：等級超出範圍、等級高過累計專注時間能達到的上限（`level_cap`）、兩次存檔之間增加的專注時間比真實經過的時間還多（容許 10 小時誤差）、土地多到不合理。被標記的不上排行榜、不能送免費禮物。

### 12.6 第一次登入（`FirstSync`，`Account.kt` 第 83 行）

- 雲端沒有島 → 上傳這支手機的島；
- 雲端已有島 → 問玩家要用哪一份；
- 這支手機的島屬於**另一個帳號** → 開一座新島。**別人的島絕不會被存進這個帳號。**

---

## 13. 伺服器端：Supabase 與資料安全

**一句話講法**：玩家不能直接改資料表，只能呼叫我們寫好的伺服器函式；每個函式先確認你是誰、有沒有權限，才動資料。這是資料庫層級的規則，不是靠 App 自己檢查。

### 13.1 三道防線

1. **RLS（Row Level Security，列層級安全）**：每張表都 `enable row level security`，再用 policy 規定誰能讀哪幾列。例如：

   ```sql
   create policy "own save: read" on public.saves
     for select to authenticated using (user_id = auth.uid());
   ```

   `auth.uid()` 是伺服器從 JWT 解出來的使用者編號，**玩家偽造不了**。
2. **收回寫入權限**：`revoke insert, update, delete on public.saves from anon, authenticated;` 玩家連自己的存檔都不能直接寫。
3. **`security definer` 函式**：要寫入只能呼叫函式（例如 `save_game`），函式以資料庫擁有者的權限執行，但程式裡只碰 `auth.uid()` 那一列，而且會先檢查參數（大小、範圍、版本）。

管理員功能：每個管理函式開頭都檢查 `is_admin()`（`roles.sql`），不是管理員就丟出 `not_admin`。

### 13.2 35 份 SQL 的分類

| 分類 | 檔案 |
|---|---|
| 基本資料表、存檔、RLS | `schema.sql`、`security_fixes.sql`、`account.sql`、`account_delete.sql` |
| 身份組與管理 | `roles.sql`、`ops.sql`（系統信件、限時活動、停權） |
| 好友與社交 | `friends.sql`、`friends_visit.sql`、`friend_avatars.sql`、`bonds.sql`、`cofocus.sql`、`neighbors.sql`、`build_requests.sql`、`help_build_undo.sql`、`social.sql` |
| 排行榜 | `leaderboard_land.sql`、`leaderboard_prosperity.sql` |
| 禮物與兌換 | `gift_codes.sql`、`test_codes.sql`、`gift_admin.sql`、`gift_no_minimum.sql`、`referral.sql` |
| 公告 | `announcements_admin.sql`、`announcements_schedule.sql`、`announcements_expire.sql`、`announcements_md.sql` |
| 回報與安全 | `feedback.sql`、`feedback_replies.sql`、`feedback_thanks.sql`、`crash_reports.sql`、`moderation.sql` |
| 其他 | `weather.sql`、`app_update.sql`、`daily_wheel.sql`、`tutorial.sql` |

所有 SQL 都寫成**可以重複執行**（`create table if not exists`、`create or replace function`），上線前先在本機 PostgreSQL 測過。

### 13.3 刪除帳號

資料表都用 `references auth.users (id) on delete cascade` 連到帳號，帳號一刪，所有相關資料一起刪除（`account_delete.sql`）。

---

## 14. 好友與社交

**一句話講法**：好友功能都需要伺服器：App 把資料傳上去，伺服器比對、檢查權限，再把結果傳回來。設計方向是「合作」，不是互相比較。

| 功能 | App | 伺服器 | 怎麼運作 |
|---|---|---|---|
| 加好友 | `Friends.kt`、`FriendsUi.kt` | `friends.sql` | 用玩家 ID 搜尋、邀請、接受 |
| 送禮 | `GiftRules`（`Friends.kt`）、`GiftUi.kt` | `friends.sql` | 免費禮物每天 1 次（金幣、鑽石、背包隨機 5 樣）；先從自己的存檔扣，送出失敗就退回 |
| 拜訪島嶼 | `NeighborsUi.kt` | `friends_visit.sql` | 伺服器從對方的雲端存檔讀出土地和建築給你看 |
| 幫忙蓋建築 | `BestFriendRules`（`Neighbors.kt`） | `build_requests.sql`、`neighbors.sql` | 先申請、島主同意；每天 3 棟起，友誼 Lv3、Lv6 再各 +1 |
| 留言板 | `BoardRules`（`Neighbors.kt`） | `neighbors.sql` | 留言經過禁用詞過濾 |
| 一起專注 | `CoFocus.kt` | `cofocus.sql` | 見下 |
| 友誼等級 | `Bonds.kt` | `bonds.sql` | 見下 |
| 排行榜 | `Social.kt`、`SocialUi.kt` | `social.sql`、`leaderboard_prosperity.sql` | 等級、專注時間、繁榮度、本月成長；由伺服器從雲端存檔計算，管理員不列入 |
| 信箱 | `Inbox.kt` | 各功能的 SQL | 公告、禮物、朋友消息集中顯示，數字紅點提示 |
| 檢舉、封鎖、名稱過濾 | `Moderation.kt`（`NameFilter`） | `moderation.sql` | App 和伺服器用同一套禁用詞規則，App 先擋、伺服器再擋一次 |

### 14.1 一起專注（`cofocus.sql`）

1. App 把最近 48 小時完成的專注時段（開始時間、分鐘數，最多 30 筆）上傳到 `focus_sessions` 表（玩家不能直接讀寫，只能透過函式）。
2. `my_cofocus()` 找出和好友重疊 **20 分鐘**以上的時段。
3. `claim_cofocus()` 領獎：每位好友每天一次、一天最多 **3 位**，友誼 +10。

**不需要同時在線、也不用事先約好**：誰後同步，誰就馬上看到；另一個人下次同步時看到。

### 14.2 友誼等級（`bonds.sql`、`Bonds.kt`）

兩人共用一個友誼值，每天最多累積 **30 點**：

| 互動 | 友誼值 |
|---|---|
| 送免費禮物 | +10 |
| 幫忙蓋一棟 | +4 |
| 留言板留言 | +3（每天一次） |
| 拜訪島嶼 | +2（每天一次） |
| 同一天都專注 25 分鐘以上 | +6（每天一次） |

門檻 0、20、60、120、200、300、420、560、720、900 → Lv1～Lv10。加成取友誼最高的那一位，不疊加（Lv10：金幣、經驗各 +15%、釣魚每天 +3 次）。App 和伺服器各有一份同樣的門檻表。

---

## 15. 營運功能：公告、信件、活動、禮包碼、更新

| 功能 | App | 伺服器 | 說明 |
|---|---|---|---|
| 身份組、公告 | `Roles.kt`、`AnnouncementsUi.kt` | `roles.sql`、`announcements_*.sql` | 管理員可以發公告、排程、設到期、撤回、看確認率 |
| 系統信件 | `AdminMail`（`LiveOps.kt`） | `ops.sql` | 附禮物的信，可指定玩家、排定寄送時間；領取用 `adminmail:編號` 防重複 |
| 限時活動 | `LiveOps.kt` | `ops.sql` | 專注金幣加成、經驗加成、商店半價；後台開關，**不用發新版** |
| 停權 | `AccountBan`（`LiveOps.kt`） | `ops.sql` | 兩種：社交停權（不能加好友、送禮、留言、一起專注）、完全停權（連存檔都不能上傳） |
| 禮包碼 | `GiftCodes.kt` | `gift_codes.sql` | 每個帳號每組碼只能用一次（伺服器主鍵擋），錯太多次會被鎖 |
| 推薦碼 | `Referral.kt` | `referral.sql` | 新帳號第一次登入時填 |
| 強制更新 | `AppUpdate.kt`、`PlayUpdates.kt` | `app_update.sql` | 後台設最低版本；低於它就用 Google Play 的 In-App Update 強制更新 |
| 問題回報、建議 | `Feedback.kt`、`FeedbackUi.kt` | `feedback*.sql` | 管理員可回覆、送謝禮；有防洗版限制 |
| 閃退紀錄 | `CrashLog.kt` | `crash_reports.sql` | 用 `Thread.setDefaultUncaughtExceptionHandler` 攔截閃退，存下來，下次開 App 匿名上傳（可在設定關閉） |

版本號規則：`versionName` 是 A.B.C，`versionCode` 自動算成 `A×10000 + B×100 + C`（`app/build.gradle.kts`），例如 0.85.14 → 8514。

---

## 16. 其他 Android 功能

| 功能 | 檔案 | 技術重點 |
|---|---|---|
| 專注倒數通知 | `platform/FocusLive.kt` | 前景服務的通知，顯示進度條和倒數；有「暫停」按鈕（`FocusActionReceiver`） |
| 完成通知 | `FocusNotifications`、`FocusAlarmReceiver`（`Platform.kt`） | 開始時用 `AlarmManager.setAndAllowWhileIdle` 排一個鬧鐘，時間到就算手機在休眠也會跳通知 |
| 桌面小工具（3 種） | `platform/Widget.kt` | `AppWidgetProvider` + `RemoteViews`：島嶼縮圖、今日進度、一鍵專注 |
| 背景音樂、音效 | `Music.kt`、`Sounds.kt` | `MediaPlayer` 播放；音樂和音效檔都是用 Python 程式合成的 8-bit 聲音（`tools/`） |
| 真實天氣 | `Weather.kt`、`WeatherClient.kt`、`weather.sql` | 伺服器轉接中央氣象署開放資料；手機一次拿 22 個縣市，自己挑選的那個，**不用定位權限、選的城市也不會傳出去** |
| 晝夜 | `DayPhase`（`Rewards.kt`） | 依手機時間分 5 個時段，畫面和獎勵都會變 |
| 專注統計 | `Stats.kt`、`StatsScreen.kt` | 7 天、30 天、12 週，依分類統計 |
| 雙語 | `I18n.kt` | 每段文字都寫成 `tr("中文", "English")`，依設定挑一個；`I18n.lang` 是 Compose 狀態，切換語言畫面立刻重畫 |
| 主題、深色模式 | `Theme.kt`、`Palettes.kt` | Material 3 動態配色，另有自選色盤 |
| 從最近使用清單隱藏 | `RecentsGuard`（`Guard.kt`） | 專注中把 App 從最近使用清單藏起來：OPPO 的 ColorOS 在最近使用清單滑掉 App 時，會連守護服務一起關掉，藏起來就滑不到了 |

---

## 17. 管理後台

**一句話講法**：一個靜態網站（純 HTML + JavaScript，沒有自己的伺服器），部署在 Cloudflare Pages；它和 App 一樣只用公開金鑰，所有管理動作都由資料庫函式確認你是管理員才會執行。

- 程式在另一個 repo（`Luarvex-Admin`）的 `islandsurvival/js/`；伺服器端在 `sql/admin_web.sql`。
- 網站本身再用 **Cloudflare Zero Trust** 擋住，只有指定的 Google 帳號進得去。
- 每個管理動作都寫進**操作紀錄**（資料庫觸發器）。
- 主要頁面：

| 頁面 | 檔案 | 做什麼 |
|---|---|---|
| 數據 | `insights.js` | 留存率、新手教學完成率、經濟監控（每天全服增加多少金幣和鑽石） |
| 玩家 | `players.js`、`island.js` | 查玩家、看他的島 |
| 存檔健檢 | `savecheck.js`、`savefix.js` | 從帳本重新推算合理的等級和金幣，找出被竄改的存檔並修正 |
| 營運 | `ops.js`、`codes.js` | 公告、系統信件、限時活動、禮包碼 |
| 連線 | `api.js` | 呼叫 Supabase 函式 |

---

## 18. 測試（被問到時）

說明書沒有提，但教授可能會問「怎麼確定程式是對的」。誠實回答我們做了哪些事，並說得出測試是什麼：

- **自動化測試**：每次改程式，電腦自動把各種情況跑一遍，確認改 A 沒有把 B 弄壞。目前約 490 項，在 `app/src/test/`：
  - 規則測試（`domain/*Test.kt`）：例如 `FocusEngineTest` 驗證暫停額度、重開機；`SettlementTest` 驗證各種加成；`ViolationJudgeTest` 驗證合併和 8 秒門檻。
  - 資料庫測試（`data/*Test.kt`）：例如同一場結算兩次只入帳一次、資料庫升級不掉資料（`MigrationTest`）。
  - 畫面流程測試（`ui/AppFlowTest.kt`）：用 **Robolectric**（在電腦上模擬 Android，不用真的手機）自動點按鈕、走完整個流程、截圖。
- **持續整合**：GitHub Actions 每次推送都自動建置、跑測試，並在 Android 模擬器上開一次 App（冒煙測試）。
- **實機測試與封閉測試**：多款手機實際操作，以及 Google Play 封閉測試的玩家回饋。

純函式的好處在這裡最明顯：結算、計時、違規判定都不用真的等 25 分鐘，直接給輸入、檢查輸出。

---

## 19. 已知限制：誠實的答法

| 限制 | 原因 | 我們的處理 |
|---|---|---|
| 部分廠牌封印會失效 | 省電機制會關掉背景服務 | 各廠牌設定引導（`BlockerPlan.kt`）、事後檢查補位 |
| 關掉權限就能繞過封印 | Android 本來就允許使用者收回權限 | 封印是輔助工具不是監控；設定頁會提示權限被關 |
| 手機裡的存檔理論上改得到 | 資料存在使用者自己的手機 | 伺服器標記可疑存檔、排行榜由伺服器計算、後台存檔健檢 |
| 朋友的消息要打開 App 才看到 | 目前沒有推播伺服器 | 下一步加入推播通知 |
| 只有 Android | 用 Kotlin 和 Android 系統 API 開發，封印功能依賴 Android | 未來可考慮 iOS（但 iOS 的封印要用 Screen Time API，做法完全不同） |
| GameViewModel 很大（約 5,000 行） | 功能一直加在同一個類別 | 規則都已經抽到 `domain/`；之後可依功能拆成多個 ViewModel |

---

## 20. 教授可能問的技術問題

### 架構與設計

1. **為什麼分成 domain、data、platform、ui？**
   關注點分離：規則不依賴 Android，可以單獨驗證；資料存取集中在 Repository；畫面只管顯示。改其中一層不會牽動其他層。
2. **什麼是 MVVM？ViewModel 的好處？**
   Model（資料與規則）、View（畫面）、ViewModel（狀態與流程）。ViewModel 在畫面重建（旋轉、換深色模式）時不會消失，狀態不會遺失。
3. **畫面怎麼知道資料變了？**
   Room 的查詢回傳 Flow，資料一改就送出新值；ViewModel 用 `stateIn` 轉成 StateFlow，Compose 讀它，值變了就重畫。
4. **為什麼用 Compose 不用 XML？**
   宣告式：描述「狀態長什麼樣，畫面就長什麼樣」，不用手動找元件改文字；程式量少，也是 Google 現在主推的方式。
5. **什麼是純函式？舉例。**
   只依賴輸入、沒有副作用。例如 `Settlement.compute`，所有會影響結果的東西（時間、亂數、玩家狀態）都從參數傳進來。
6. **同時有兩個操作改專注狀態怎麼辦？**
   都包在 `sessionLock`（Mutex）裡，一次只會有一個執行。

### 計時與封印

7. **App 被殺掉，專注時間怎麼算？**
   不靠計時器倒數，而是記開始時的時間錨點，任何時候用現在時間重算（`normalize`）。
8. **玩家改系統時間能作弊嗎？**
   沒重開機時用 `elapsedRealtime`（開機以來時間），玩家改不了；牆上時間和它差超過 2 分鐘會標記 `clockChanged`。
9. **重開機呢？**
   用 `BOOT_COUNT` 偵測，之後改用牆上時間，狀態記成 `UNVERIFIED`：給基本獎勵，但不動 HP。
10. **封印怎麼知道現在開的是哪個 App？**
    `UsageStatsManager.queryEvents` 讀 `MOVE_TO_FOREGROUND` 事件，取最新一筆；前景服務每 0.5 秒查一次。
11. **為什麼不用無障礙服務？**
    能讀所有畫面內容，隱私風險高、Google Play 審查嚴；我們只需要 App 名稱。
12. **封印畫面是怎麼蓋上去的？**
    `WindowManager` 加一個 `TYPE_APPLICATION_OVERLAY` 視窗（需要「顯示在其他應用程式上層」權限）。
13. **每 0.5 秒查一次不會很耗電嗎？**
    只在專注或睡眠時段才查；其他時間每 30 秒醒一次，或乾脆關掉服務，用鬧鐘在就寢前叫醒。每次只查上次之後的新事件。
14. **為什麼要前景服務？**
    Android 8 以後背景服務很快會被系統停止；前景服務要顯示通知，但能持續執行。我們把通知做成倒數，對玩家也有用。
15. **偷用封印的 App 會怎樣？**
    事後檢查會把那段時間從專注時間扣掉（超過 8 秒、兩端事件都看到才算）。不另外扣 HP；只有在封印畫面選「一定要使用」才算失敗。
16. **事後檢查的 HIGH 和 LOW 是什麼？**
    前景和背景事件都看到是 HIGH，只看到一端是 LOW。LOW 只記錄、不扣時間，避免誤判。

### 資料與安全

17. **資料存在哪？**
    手機上的 SQLite（Room 管理），8 張表；登入後同步到 Supabase 的 PostgreSQL。
18. **怎麼防止獎勵重複領？**
    帳本的冪等鍵有唯一索引，重複插入會失敗，整筆交易就結束。
19. **什麼是交易？為什麼需要？**
    多個資料庫操作要嘛全部成功、要嘛全部取消。結算要同時改好幾張表，不能只做一半。
20. **App 更新後舊資料怎麼辦？**
    Room Migration：每一版寫 SQL 升級，目前第 10 版。
21. **雲端存檔多大？怎麼壓縮？**
    會一直增加的歷史表用 gzip + Base64 壓縮，一年份約 0.2～0.4 MB；伺服器上限 2 MB。
22. **兩支手機同時玩怎麼辦？**
    樂觀鎖：上傳帶版本號，伺服器發現版本對不上就回衝突，讓玩家選。
23. **什麼是 RLS？**
    資料庫層級的權限規則，每一列都檢查 `user_id = auth.uid()`，玩家只能讀寫自己的資料。
24. **App 裡放了資料庫金鑰，不危險嗎？**
    那是公開金鑰，只能做 RLS 和函式允許的事；能做任何事的管理金鑰（service role）從來不放在 App 或網站。
25. **`auth.uid()` 可以偽造嗎？**
    不行。它是伺服器從 JWT 解出來的，JWT 有伺服器的簽章，改了就驗證失敗。
26. **怎麼防作弊？**
    伺服器在 `save_game` 檢查不合理的數字（等級超過專注時間能達到的、專注時間增加得比真實時間快）並標記；排行榜由伺服器計算；後台存檔健檢從帳本推算。
27. **登入怎麼做？**
    Credential Manager 拿 Google ID Token → 換 Supabase 的 JWT；沒有 Google 服務時用瀏覽器 PKCE 流程。Token 快過期自動用 refresh token 換新。
28. **網路斷掉怎麼辦？**
    遊戲完全可以離線玩；上傳失敗由 JobScheduler 排程，有網路時自動補傳。

### 遊戲機制

29. **獎勵怎麼算？**（見第 7.4 節的算例）
30. **為什麼超過目標收益會遞減？**
    鼓勵每天專注一點，而不是一天狂刷，這才能養成習慣。
31. **土地養分為什麼隔很久才打開也算得對？**
    只推進「已經換成點數或扣血」的時間，零頭保留，所以分幾次算和一次算結果一樣。
32. **每日事件為什麼每個人一樣、重開也不會變？**
    用日期當亂數種子，同一天產生的亂數序列一定一樣。
33. **島是怎麼畫出來的？**
    等角投影公式把格子座標轉成螢幕座標，依 `x + y` 由遠到近畫（畫家演算法），先畫到點陣圖快取。
34. **點螢幕怎麼知道點到哪一格？**
    投影公式的反函數（`IsoGeometry.tileAt`）。
35. **繁榮度為什麼用平方根？**
    讓一兩棟很貴的建築不會壓過一座用心蓋滿的島。
36. **一起專注怎麼判斷？**
    雙方上傳專注時段，伺服器比對重疊 20 分鐘以上；不用同時在線。

### 開發與團隊

37. **AI 寫了多少？你們做了什麼？**
    我們負責功能構想、遊戲規則和數值、介面驗收、實機測試、決定做什麼不做什麼；AI 依我們的需求協助寫程式、SQL 和文件。所有功能都在手機上實際操作，並經封閉測試玩家回饋確認。
38. **最難的部分？**
    封印的相容性（各廠牌省電機制），以及時間的可靠性（App 被殺、重開機、改時間都要算對）。
39. **如果重做，會改什麼？**
    GameViewModel 太大，會依功能拆開；更早加入推播通知。
40. **怎麼確認程式正確？**（見第 18 章）

---

## 21. 附錄：重要數值一覽

| 項目 | 數值 | 在哪 |
|---|---|---|
| 專注時長 | 15、25、30、45、60、90、120、180 分鐘 | `FocusRules.PRESET_MINUTES` |
| 暫停 | 最多 2 次、合計 5 分鐘 | `FocusRules` |
| 時間誤差容許 | 2 分鐘 | `CLOCK_DRIFT_TOLERANCE_MS` |
| 緊急退出 | 每天 2 次 | `EconomyRules.EMERGENCY_PER_DAY` |
| 封印輪詢 | 0.5 秒；待命 30 秒 | `FocusGuardService.POLL_MS` |
| 違規門檻、合併間隔 | 8 秒、3 秒 | `ViolationJudge` |
| 申訴 | 每 7 天 2 次 | `AppealRules` |
| 起始 | 50 金幣、50 HP、5×5 土地 | `EconomyRules`、`IslandRules` |
| 今日目標 | 預設 60 分鐘（可選 30～120） | `DailyRules` |
| 長度加成 | ×(1 + min(分鐘,120)/120) | `FocusRewards` |
| 等級倍率 | 經驗 ×(1+(L−1)/20)、金幣 ×(1+(L−1)/12) | `LevelScale` |
| 升級所需經驗 | round(60 × L^1.25) | `Progression` |
| HP 上限 | Lv1 50 → Lv100 1,239 | `HpRules` |
| 今日首次完成 | +20 HP | `EconomyRules` |
| 放棄懲罰 | HP −(5 + 剩餘分鐘×0.5，上限 40)、金幣 −剩餘分鐘×1.5 | `FocusRewards` |
| 養分上限 | 100 + 10×(L−1) | `HungerRules` |
| 養分見底 | Lv1 約 2 天、Lv100 約 4 天 | `HungerRules` |
| 見底扣血 | 每 10 分鐘 −10 HP（隨等級放大） | `HungerRules` |
| 煙、火 | HP < 40%、< 20% | `EconomyRules` |
| 繁榮度 | 11 級，每級 +2% | `Prosperity` |
| 每日事件 | 3～5 個，9:00～22:00 | `EventSchedule` |
| 釣魚 | 免費 2 竿，每 15 分鐘 +1，最多 10 | `FishingRules` |
| 礦坑 | 每 5 分鐘 1 顆鑽石 | `MineRules` |
| 通行證 | 50 階、每階 100 點 | `MonthlyPass` |
| 一起專注 | 重疊 20 分鐘、每天最多 3 位、友誼 +10 | `CoFocusRules` |
| 友誼 | 每天最多 30 點、10 級 | `BondRules` |
| 自動存檔 | 每 5 分鐘本機，每 15 分鐘上傳 | `AutoSaveRules` |
| 雲端存檔上限 | 2 MB；保留最近 3 份舊版 | `save_game` |
| 危險提醒 | HP 歸零前 30 分鐘 | `Reminders.DANGER_LEAD_MS` |
| 資料庫版本 | 10 | `GameDatabase` |
| 支援版本 | Android 8.0（API 26）～ Android 16（API 36） | `app/build.gradle.kts` |
