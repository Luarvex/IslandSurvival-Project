# 孤島重生（Island Rebirth）

把「少滑手機、多專注」變成一座像素小島的建造遊戲。Android 版，完全離線，沒有網路權限。

- 計畫書：[`docs/PLAN.md`](docs/PLAN.md)（v3.2 完整版）
- 版本：`0.6.0`（MVP + 封鎖模式 + 每日潮汐 + 3D 領土擴張 + 新介面，可試玩）
- 設計系統：[`docs/DESIGN.md`](docs/DESIGN.md)

## 玩法

1. 選擇要「封印」的 App（例如 IG、YouTube），設定專注時長。
2. 放下手機。時間到會收到一則提醒。
3. 開了「封鎖模式」的話，專注中打開封印的 App 會被「封印畫面」蓋住；要關掉它、暫停專注來用一下，由你決定。
4. 回到島上結算：獲得 XP、金幣、HP。沒開封鎖模式時，用了黑名單 App 超過 8 秒會扣 HP。
5. 用金幣花 1～3 分鐘蓋點東西，然後再去專注。

每天有專注目標、寶箱、3 個任務和連續天數；超過目標後收益遞減，所以每天來一點比一次刷很久划算。

島嶼是 3D 等角地圖：從 8×8 起步，用每日任務換來的開拓旗，一格一格把領土擴張到 16×16 的世界。

HP 歸零島上會起火，部分土地變焦黑；建築不會消失，完成專注或花金幣都能修復。

## 建置

需要 JDK 17+ 與 Android SDK（platform 35）。

```bash
echo "sdk.dir=/path/to/android-sdk" > local.properties
./gradlew :app:assembleDebug        # APK 在 app/build/outputs/apk/debug/
./gradlew :app:testDebugUnitTest    # 單元測試 + Robolectric UI 流程測試
```

UI 流程測試可以順便輸出截圖：`SCREENSHOT_DIR=$PWD/build/screenshots ./gradlew :app:testDebugUnitTest`。

## 專案結構

```
app/src/main/java/com/islandrebirth/app/
  domain/    純 Kotlin 規則：計時狀態機、違規判定、結算、島嶼規則（可單元測試）
  data/      Room 實體、DAO、Repository（冪等結算、交易）
  platform/  UsageStats、App 清單、完成鬧鐘與通知
  ui/        Compose 畫面與像素島嶼渲染
app/src/test/  domain 測試、Room 測試、Robolectric UI 流程測試
app/schemas/   Room schema 匯出（供日後 migration）
```

## 權限

| 權限 | 用途 | 拒絕時 |
|---|---|---|
| 使用情況存取（Usage Access） | 結算時查詢黑名單 App 在專注期間是否在前景 | 照常計時與領獎，不偵測違規、不扣 HP |
| 通知 | 專注結束提醒 | 不提醒，打開 App 時照樣結算 |
| 無障礙（封鎖模式） | 專注中把封印的 App 擋下來；只知道哪個 App 到前景，不讀畫面內容 | 不封鎖，改用使用情況存取在結束時檢查 |
