# 孤島重生計畫｜Agent 開發計畫書 v1.1

> Android 專注 × 生存建造 RPG。v1.1 由 v1.0 修訂，修正規則漏洞並改採「結算時回頭查」的違規偵測。
> 文件日期：2026-11-03｜狀態：P0 完成、P1 MVP 可試玩（`0.3.0`：封鎖改為封印畫面）

---

## v1.1 變更摘要（相對 v1.0）

| # | 項目 | v1.0 | v1.1 | 理由 |
|---|---|---|---|---|
| 1 | 緊急退出 | 不扣 HP，無限制 | 不扣 HP、**不給獎勵**、需選原因、**每日 2 次** | 否則「放棄」形同虛設，人人改按緊急退出 |
| 2 | 每日 HP 回復 | 每日首次**進入** HP +20 | 每日首次**完成專注** HP +20 | 登入獎勵會鼓勵打開手機，與產品目標衝突 |
| 3 | 礦坑星期一 | 固定週一 | 每週一次、**玩家自選哪天**（P3） | 避免錯過恐懼（FOMO），同時解掉時區／跨日問題 |
| 4 | 狀態機 | 無 PAUSED | 加入 `PAUSED`；每場最多 2 次、合計 5 分鐘，超過自動繼續 | 避免無限暫停 |
| 5 | 違規偵測 | 背景即時監測 | **結算時一次查詢** `UsageStatsManager.queryEvents(start, end)` | 免常駐服務、省電、少政策風險、判定可單元測試 |
| 6 | 重開機 | 「明確降級處理」 | 記錄 `wallStart` + `elapsedStart` + `bootCount`，規則見 §3 | 單調時鐘重開機歸零，需明確規則 |
| 7 | App 清單 | 未指定 | 用 manifest `<queries>` 只看有啟動器的 App，**不用 `QUERY_ALL_PACKAGES`** | Play 審查限制 |
| 8 | 資料模型 | Tile 與 Building 都存位置 | 只有 Building 存位置；Tile 只存地形／受損 | 單一事實來源 |
| 9 | 冪等 | 只有錢包 | 結算以 `settle:<sessionId>` 帳本鍵整體冪等；違規事件有唯一索引 | 違規重送不重扣 HP、不重複領獎 |
| 10 | 違規上限 | 未定 | 每場最多計 2 次違規扣血 | 失敗可恢復，不一次扣光 |
| 11 | **封鎖** | 不承諾封鎖；AccessibilityService 不列入 MVP | **使用者決定納入**：選用的「封鎖模式」以 AccessibilityService 即時擋下封印 App | 產品核心需求；側載自用無審核問題，上架前需過 Play 無障礙政策 |

---

## 0. Agent 執行總指令（沿用 v1.0）

- 先閱讀整份計畫、列出假設與風險，再動手；先檢查工作目錄。
- 一次只做一個 Phase；Phase 2～4 只留介面與待辦，不得自行加入付費或蒐集敏感資料。
- 每階段先列變更清單 → 實作 → 測試 → 回報。刪檔、發布、付費、外部服務需使用者同意。
- 優先順序：可編譯、可離線、計時正確、權限拒絕不崩潰。封鎖只在使用者開啟「封鎖模式」後才宣稱有效。

## 1. 產品定位與設計原則

- 核心循環：選擇封印 App → 設定專注 → 背景計時 → 結算 XP／金幣／HP → 1～3 分鐘建造 → 再次專注。
- 成功指標是**少用手機**：（經同意後）比較使用前後黑名單 App 的每日使用時數；不追求 DAU／停留時間。
- 禁止：頻繁回 App 收菜、登入獎勵、連續登入壓力、過度刺激的通知。唯一通知是「專注完成」。
- 失敗可恢復；付費物品永不毀損；專注時長永不付費鎖。

## 2. 畫面（MVP 狀態）

| 畫面 | 內容 | 狀態 |
|---|---|---|
| 主島 | 8×8 島嶼、等級／XP、金幣、HP、開始專注、建造、設定 | ✅ |
| 專注設定 | 15/25/30/45/60 分 + 5～120 自訂、黑名單、權限狀態、規則說明 | ✅ |
| App 選擇 | 啟動器 App 清單、搜尋、常見分心 App 置頂 | ✅ |
| 專注中 | 倒數圈、暫停／繼續、放棄（確認）、緊急退出（原因＋次數） | ✅ |
| 結算 | 有效時長、XP、金幣、HP、違規紀錄（含可信度）、說明 | ✅ |
| 建造 | 放置／移動（免費）／移除（退半價）／修復、復原 | ✅ |
| 設定／隱私 | 權限、最近紀錄、隱私說明、清除資料、測試工具 | ✅ |
| 商店／訂閱、礦坑、島民／探索 | — | P2～P4 |

## 3. 計時狀態機

```
            pause (≤2 次, 預算 5 分)
 RUNNING ───────────────────────► PAUSED
    ▲  ◄──────────── resume / 預算用完自動繼續 ──┘
    │
    ├─ 時間到 ──────────────► COMPLETED   （未重開機）
    ├─ 時間到 ──────────────► UNVERIFIED  （中途重開機）
    ├─ 放棄 ────────────────► ABANDONED
    └─ 緊急退出 ────────────► EMERGENCY
```

- 所有時間由儲存的錨點 + 當下讀數**推導**，不用每秒遞減。程序被殺、重開 App 都能還原。
- **同一次開機**：以 `elapsedRealtime` 計算；若牆鐘與單調時鐘漂移 > 2 分鐘，標記 `clockChanged`。
- **重開機**（`bootCount` 改變或單調時鐘倒退）：改用牆鐘計算，標記 `crossedReboot`；完成時狀態為 `UNVERIFIED`。
- 完成通知：`AlarmManager.setAndAllowWhileIdle`（不需精準鬧鐘權限，可能延遲數分鐘）；計時本身不依賴它。

## 4. 違規偵測（結算時回頭查）

1. 結算時查詢 `[wallStart, max(endWall, now)]` 的 `ACTIVITY_RESUMED/PAUSED` 事件，只看黑名單套件。
2. 配對成前景區間 → 裁切到專注視窗 → 同一 App 間隔 ≤ 3 秒合併 → 扣除暫停區間 → 短於 **8 秒寬限期**捨棄。
3. 兩端事件都有 = `HIGH`；缺一端 = `LOW`（只記錄，不扣血）。
4. 只讀套件名稱與時間戳，不讀內容。沒有授權、未設黑名單、查詢失敗 → 標示「未監測」，不扣 HP。
5. 偵測是**備援**：沒開封鎖模式、或封鎖漏網時才用得到。

## 4b. 封鎖模式（v0.3 改版）

- 選用的 AccessibilityService，只訂閱 `TYPE_WINDOW_STATE_CHANGED`，`canRetrieveWindowContent=false`：只知道哪個 App 到前景，不讀畫面內容。
- **不自動關閉 App**：封印的 App 到前景時，以 `TYPE_ACCESSIBILITY_OVERLAY` 全螢幕「封印畫面」蓋在上面（不需要「顯示在其他 App 上層」權限）。由使用者選擇：
  - 「關閉 {App}」：回到桌面（返回鍵同效果）。
  - 「暫停專注來使用」：直接在封印畫面暫停（沿用每場 2 次、合計 5 分鐘的規則）；暫停額度用完會自動恢復封印，不需要孤島重生在前景。
  - 「回到孤島重生」。
- 封印畫面會在以下情況消失：切到其他非封印 App／桌面、打開孤島重生、專注結束。通知欄、鍵盤、App 的 Toast 不會讓它消失。
- 每次出現記一筆 `BLOCKED` 事件，**不扣 HP**，結算頁顯示「幫你擋下了 N 次」。
- 服務不查資料庫做判斷：ViewModel／封印畫面在狀態變化時寫入 `BlockState`（sessionId、封印清單、截止時間、暫停截止時間、bootCount）到 SharedPreferences；`BlockPolicy` 為純函式並有單元測試。
- 開啟前顯示用途說明（prominent disclosure）。Android 13+ 側載 App 需先在「App 資訊 → ⋮ → 允許受限制的設定」才能開啟。
- 上架風險：Google Play 對非輔助用途的無障礙服務要求聲明與審核，可能被拒；屆時需評估改用 UsageStats 輪詢 + 前景服務 + `SYSTEM_ALERT_WINDOW` 覆蓋畫面的替代方案。

## 5. 經濟與 HP（試算初值）

| 事件 | XP | 金幣 | HP |
|---|---|---|---|
| 完成 | 有效分鐘 × 2 | 有效分鐘 × 3（每日專注金幣上限 600） | 15～44 分 +5；45 分以上 +10 |
| 每日首次完成 | — | +30 | +20 |
| HIGH 違規（每場最多計 2 次） | 扣除違規時間 | 扣除違規時間 | 每次 −15 |
| 放棄 | 有效分鐘 × 1 | 0 | −10 |
| 緊急退出（每日 2 次） | 0 | 0 | 0 |
| UNVERIFIED（重開機） | 有效分鐘 × 2 | 有效分鐘 × 3 | 0，無每日加成 |

- 系統時間被改：時間照單調時鐘算，但違規視窗不可信 → 不扣時間、不扣 HP，只列出紀錄。
- HP 上限 100；< 60 冒煙、< 20 起火；歸零 → 1～3 塊地焦黑，HP 重設 50。
- 新手保護 3 天、災害冷卻 72 小時（期間 HP 最低保留 1）。
- 修復：完成一場專注自動修 1 塊，或 50 金幣修 1 塊。建築與所有權永遠保留。
- 新玩家：100 金幣、小屋＋椰子樹＋花圃。等級：升到 L 級需累積 `50 × (L−1) × L` XP。

## 6. 島嶼建造（MVP）

8×8 邏輯地圖，Compose Canvas 俯視像素風（12×12 精靈圖）。建築：島主小屋（不可移除）、石板路 5、木柵欄 8、岩石 10、花圃 15、椰子樹 20、松樹 25、長椅 30、路燈 40、帳篷 80、水井 120。放置檢查邊界／重疊／焦土／金幣，皆在單一資料庫交易內完成。移動免費、移除退半價、建造期間可復原（復原放置全額退費）。資料模型保留 `width/height` 擴充空間（目前皆 1×1）。

## 7. 礦坑（P3，v1.1 修訂）

每週一次，**玩家自選日期**；正向計時，每 15 分一層，最多計 120 分；中途結束保留已完成層數。隨機獎勵須揭露機率（台灣線上遊戲定型化契約）。

## 8. 商業化（P3，未實作）

沿用 v1.0 原則，另修正：鑽石大包單價不得高於小包；不出售專注成績或等級；所有付款需伺服器驗證。MVP 無任何付款程式碼、無網路權限。

## 9. 資料模型（實作版，Room v1，schema 匯出於 `app/schemas/`）

| 表 | 重點欄位 |
|---|---|
| `player` | xp, hp, coins, createdAtMs, lastDailyBonusDate, focusCoinsDate/Today, emergencyDate/CountToday, lastDisasterAtMs |
| `focus_session` | status, targetMinutes, wallStartMs, elapsedStartMs, bootCount, pausedTotalMs, pauseCount, pausesWall, endWallMs, activeMsAtEnd, crossedReboot, clockChanged, emergencyReason；結算欄位 settled, effectiveMinutes, xpGained, coinsGained, hpDelta, disaster, notes |
| `blocked_app` | packageName (PK), label, enabled |
| `focus_event` | sessionId, type, packageName, startMs, endMs, confidence, penalized；唯一索引 (sessionId, type, packageName, startMs) |
| `building` | type, x, y, createdAtMs |
| `tile` | (x, y) PK, terrain, damaged |
| `ledger` | currency, delta, reason, sessionId, idempotencyKey (unique), createdAtMs |

設定目前用 SharedPreferences（僅測試開關）；DataStore 待設定項目增加時導入。

## 10. 技術方案

- Kotlin 2.1 + Jetpack Compose (Material3)；Room 2.6 + KSP；minSdk 26、targetSdk 35。
- 分層：`domain/`（純 Kotlin，零 Android 依賴）→ `data/`（Room、Repository）→ `platform/`（UsageStats、鬧鐘、通知）→ `ui/`。
- 計時、違規判定、結算、島嶼規則皆為純函式，可注入 `TimeSource`。
- Manifest 沒有 `INTERNET` 權限。

## 11. 里程碑

| 階段 | 範圍 | 狀態 |
|---|---|---|
| P0 | 專案骨架、資料模型、Domain、狀態機測試 | ✅ |
| P1 MVP | 計時、黑名單、回頭查違規、獎勵、HP、災害／修復、8×8 建造、存檔 | ✅ 可試玩，待真機驗收 |
| P2 | 生產建築、NPC 任務、違規申訴／更正、使用時數趨勢 | 待做 |
| P3 | 礦坑、鑽石、訂閱、雲端同步 | 待做 |
| P4 | 探索、季節、好友港口 | 待做 |

## 12. 測試現況

- Domain 單元測試：計時（含改時間、重開機、暫停預算）、違規判定、結算、島嶼規則。
- Robolectric：Room Repository（重複結算冪等、交易原子性、清除資料）、完整 UI 流程（首頁 → 設定 → 1 分鐘專注 → 結算 → 建造 → 設定）、放棄流程。
- **尚缺真機驗收**（見 §13）。

## 13. 風險與待辦

- **真機驗證**：UsageStats 事件在各廠牌（小米、三星、OPPO）的延遲與漏報；Doze 下完成通知延遲。
- **已回報問題**：使用者實測開了封印 App，結算卻顯示「沒有使用」。程式邏輯未找到原因，v0.2 加入「偵測診斷」面板（測試工具開啟時於結算頁顯示系統原始事件）收集資料。
- 部分廠牌會在背景殺掉無障礙服務（需引導使用者關閉電池最佳化）。
- 違規申訴／更正 UI（P2）。
- Room migration 測試：目前只有 v1，下一次改 schema 時一併加入。
- 已知測試問題：同一個 Robolectric 測試類別內，前一個測試的資料庫內容會殘留到下一個；目前以固定執行順序繞過，需查明原因。
- 正式版需移除「1 分鐘專注」測試開關（或只在 debug build 顯示）。
- 經濟數值全為初值，需試玩與模擬調整。
