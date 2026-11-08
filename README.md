# 孤島求生（Island Survival）

把「少滑手機、多專注」變成一座像素小島的建造遊戲。Android 版，遊戲完全離線。測試版只為了 App 內更新連到 GitHub，不會傳送任何遊戲資料；之後上架的正式版沒有網路權限。

- 計畫書：[`docs/PLAN.md`](docs/PLAN.md)（v3.2 完整版）
- 版本：`0.59.0`（6 款佔 2×2 的大型建築；12 款搞笑建築、12 種會走動的動物、村民變多、4 種新地形、點建築看名字；長按拖曳建造、島主外觀自訂、中後期金幣變多、升級變快；島嶼畫面修正（天空在島後、海浪跟著移動、圖層、島民走遍全島、拿掉點兩下回中心）、商店分類優化與尚未擁有篩選、收藏品不在商店、Lv30 季節限定全年開放、禮包碼；上架計畫見 docs/LAUNCH_PLAN.md；最小鑽石方案改 80 顆 40 元，所有商品不低於 30 元；Google Play 付款與伺服器驗證已備好（預設關閉）；目標 Android 16、閃退匿名自動回報、伺服器防作弊（不合理存檔不上排行榜、免費禮物需滿 3 天 Lv5）、經濟數值驗算報告、服務條款草稿；島主月卡會員鑽石、金幣儲值 8 折；管理員送禮頁與休息券也顯示無限；排行榜（前 500 名、自己的名次、管理員不計）、好友互看專注紀錄；升級送 HP／飢餓上限、每 5 級鑽石，島主月卡加成；公告開 App 跳出、設定 → 信箱保留 20 則；新帳號先取玩家 ID；管理員數量顯示無限；好友送禮改成完整送禮頁：金幣、鑽石、隨機禮包每天免費送 1 次，島主月卡、豪華通行證付費不限次數；好友只能參觀、不能共建；章節故事擴寫成每章 4～6 頁、角色貫穿全篇，到達等級的每一章都自動播放；豪華通行證 NT$250、折扣價顯示原價刪除線；提示文字全面精簡、介面修正；商店儲值圖由少到多、禮包各有圖；只用 Google 登入＋玩家 ID、拿掉匯出／匯入、重設遊戲資料、推薦碼無上限；上架準備：刪除帳號、回報問題、推薦碼、商店版不含模擬付款／廣告／測試工具、Play 上傳簽章與 AAB、上架文件 docs/play；建造面板的金幣／開拓旗移到提示那一行，工具列（含開拓）完整顯示；Admin 通行證改回要累積點數才能領獎（豪華版仍自動開通）；關閉建造時浮動列不再跳動、提示訊息改從上方滑下、海面連續流動；設定頁圖示統一為圓形單色；好友：參觀島嶼、送禮；道具頁對齊；每 5 級一章劇情、建造面板可收合、設定頁改成 Expressive 分組、縮放不掉幀；放大地圖也流暢；檢查更新移到「關於」；禮包卡片對齊；大島地圖更流暢：整座島快取成一張貼圖；帳號可用「.」且註冊後不能改、註冊填暱稱與安全提問、更改密碼、忘記密碼；島嶼畫面效能大幅改善、不再顯示身份組；身份組 Admin／Glory／一般、公告；專注每 5 分鐘通行證 +3 點、每天最多 200 點；通行證獎勵越後面越豐富，加入經驗值、永久最大 HP／飢餓上限、建物禮包；月通行證 50 階、每週目標、豪華版 NT$200、月卡 NT$300 含豪華版；今日頁上方加書籤：今日／任務／成就／紀錄；設定頁改成分類，點進去才看到詳細設定；中文名稱改回孤島求生；遊戲改名孤島求生、套件名稱改為 com.islandsurvival.app（會裝成新的 App，舊島用匯出／匯入或帳號搬過來）；開啟 App 先到登入頁，再播開場故事、權限設定；Google 登入；帳號登入（Google、帳號密碼）與雲端存檔；每次打開 App 都檢查更新；App 內更新：用自己的 GitHub token 從私有 repo 下載最新測試版；舊存檔 HP 超過上限時自動修正；島嶼上方資訊列對齊；故事動畫（開場、Lv10／25／50／75 章節、Lv100 結局）、幫島取名、大島上有島民與動物走動、鑽石降價、首購 75 折／第二次 8 折、移除番茄鐘、Supabase 資料庫腳本；專注最長 180 分鐘、升級多送隨機道具、小火動畫、新圖示、封印 App 只擋不罰；測試工具改等級也播升級動畫；專注計時圈絲滑前進；升級動畫、初始 HP 改回 50；專注計時圈改細、跟隨主題色；平板版面：側邊導覽列、內容置中、可橫放；封印守護修正：快速回主畫面再打開不再能繞過、ColorOS 滑掉 App 後守護會回來；琥珀主題不再有薄荷綠；升級送金幣與開拓旗、HP 上限提高；攤位收成、島民、成就、建築圖鑑；番茄鐘循環、晚間提醒、桌面小工具、違規申訴、新手教學、分享島嶼；專注統計、專注標籤；存檔匯出／匯入、飢餓提醒、測試工具預設隱藏；拿掉轉向、柵欄分方向販賣；封印全面改用封印守護、睡眠模式可用；背包變成底部分頁；開拓併入建造；ColorOS 等系統改用懸浮窗守護封印；儲值價格約 ×1.3；禮包先看內容再付款；連續天數看每日任務、休假券；改名孤島求生、禮包卡片格子、買好提示；地板平鋪、可和建築疊在同一格；50 款冬季限定建築；建造只放背包裡的建築；五個日夜時段各有不同樣貌；10 種禮包；建造與開拓都可上一步／下一步、一次購買多個、禮包依內容定價、測試用的等級設定；9 種主題配色、每個道具都有自己的圖示；Material 3 Expressive 介面；音效、首次開啟的權限設定、模擬付款頁；Material You 動態配色；最高 Lv100、473 款建築、道具商店、新手任務、島主月卡、星期一礦坑、飢餓與休息券，可試玩）
- 設計系統：[`docs/DESIGN.md`](docs/DESIGN.md)
- 帳號與雲端存檔的後端：[`docs/supabase/`](docs/supabase/)（SQL 與登入設定）
- 交接筆記：[`docs/HANDOFF.md`](docs/HANDOFF.md)（建置環境、發布流程、踩過的坑、待決策）
- 下載：[Releases](https://github.com/fyi100630/game/releases)（測試版 APK）

## 截圖

底部 5 個分頁：島嶼、今日、專注、商店、設定。

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/island.png" width="180" alt="島嶼分頁：3D 等角島嶼地圖"><br>島嶼</td>
    <td align="center"><img src="docs/screenshots/today.png" width="180" alt="今日分頁：今日目標、連續天數、今日任務"><br>今日</td>
    <td align="center"><img src="docs/screenshots/focus.png" width="180" alt="專注分頁：選擇時長與封印 App"><br>專注</td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/shop.png" width="180" alt="商店分頁：建築分類與價格"><br>商店</td>
    <td align="center"><img src="docs/screenshots/settings.png" width="180" alt="設定分頁：每日目標、封鎖與權限"><br>設定</td>
    <td align="center"><img src="docs/screenshots/shield.png" width="180" alt="封印畫面：蓋在被封印的 App 上"><br>封印畫面</td>
  </tr>
</table>

第一次打開與模擬付款：

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/onboarding.png" width="180" alt="第一次打開：通知、使用情況存取、封鎖模式三個權限"><br>權限設定</td>
    <td align="center"><img src="docs/screenshots/checkout.png" width="180" alt="模擬付款：商品卡、測試卡與付款方式"><br>結帳</td>
    <td align="center"><img src="docs/screenshots/checkout-success.png" width="180" alt="付款成功：已取得的商品與收據"><br>付款成功</td>
    <td align="center"><img src="docs/screenshots/bundles.png" width="180" alt="儲值：可滑動的組合禮包卡片"><br>組合禮包</td>
  </tr>
</table>

專注流程與島嶼操作：

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/running.png" width="180" alt="專注中：倒數圈與暫停按鈕"><br>專注中</td>
    <td align="center"><img src="docs/screenshots/result.png" width="180" alt="結算：經驗、金幣、HP 與今日進度"><br>結算</td>
    <td align="center"><img src="docs/screenshots/expand.png" width="180" alt="開拓模式：相鄰土地插旗閃爍"><br>開拓領土</td>
    <td align="center"><img src="docs/screenshots/build.png" width="180" alt="建造模式：商店與收藏面板"><br>建造</td>
    <td align="center"><img src="docs/screenshots/level-up.png" width="180" alt="升級動畫：星星、新等級與升級禮"><br>升級</td>
  </tr>
</table>

平板（橫放時分頁移到左側，島嶼與商店滿版，其他頁面置中）：

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/tablet-island.png" width="360" alt="平板橫放：左側導覽列與滿版島嶼"><br>島嶼</td>
    <td align="center"><img src="docs/screenshots/tablet-today.png" width="360" alt="平板橫放：今日頁內容置中"><br>今日</td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/tablet-shop.png" width="360" alt="平板橫放：商店建築格子滿版"><br>商店</td>
    <td align="center"><img src="docs/screenshots/tablet-portrait-shop.png" width="180" alt="平板直放：商店"><br>商店（直放）</td>
  </tr>
</table>

深色主題（跟隨手機設定）：

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/dark-island.png" width="150" alt="深色主題：島嶼"><br>島嶼</td>
    <td align="center"><img src="docs/screenshots/dark-today.png" width="150" alt="深色主題：今日"><br>今日</td>
    <td align="center"><img src="docs/screenshots/dark-focus.png" width="150" alt="深色主題：專注"><br>專注</td>
    <td align="center"><img src="docs/screenshots/dark-shop.png" width="150" alt="深色主題：商店"><br>商店</td>
    <td align="center"><img src="docs/screenshots/dark-settings.png" width="150" alt="深色主題：設定"><br>設定</td>
  </tr>
</table>

介面採用 Material 3 Expressive（`material3` 1.5.0-alpha18）：Android 12 以上預設使用 Material You 動態配色，跟著桌布變色，可以在「設定 → 外觀與音效」關掉，或從 9 種主題配色（琥珀原版、櫻花、珊瑚、抹茶、森林、薄荷、海洋、薰衣草、石墨）挑一種。截圖由自動化 UI 測試（Robolectric）產生，用的是測試環境預設的桌布配色；測試環境沒有安裝 Instagram，所以封印畫面中間顯示的是替代字母，實機上會是 App 的圖示。

## 玩法

1. 選擇要「封印」的 App（例如 IG、YouTube），設定專注時長。
2. 放下手機。時間到會收到一則提醒。
3. 開了「封鎖模式」的話，專注中打開封印的 App 會被「封印畫面」蓋住；要關掉它、暫停專注來用一下，由你決定。
4. 回到島上結算：獲得 XP、金幣、HP。沒開封鎖模式時，用了黑名單 App 超過 8 秒會扣 HP。
5. 用金幣花 1～3 分鐘蓋點東西，然後再去專注。

每天有專注目標、寶箱、3 個任務和連續天數；超過目標後收益遞減，所以每天來一點比一次刷很久划算。

島嶼是 3D 等角地圖：從 5×5 起步，用每日任務換來的開拓旗往任何方向擴張，土地沒有上限。商店有 473 款建築（含 50 款每年 11 月到 2 月販售的冬季限定），一路解鎖到 Lv100；建築在商店買進背包後再放到島上，地板平鋪在地格上，可以和建築疊在同一格；鑽石只能在星期一礦坑挖到，可以買鑽石建築。商店也賣傷藥、土地營養劑、食物、防火護符等道具。

太久沒專注島嶼會餓：飢餓值每小時上升，到達上限（隨等級提高）後每 10 分鐘扣 10 HP；使用休息券當天不會飢餓。

HP 歸零島上會起火，部分土地變焦黑；建築不會消失，完成專注或花金幣都能修復。

## 音效

所有音效都由 [`tools/generate_sfx.py`](tools/generate_sfx.py) 用程式合成（正弦波、三角波、方波與濾波雜訊），沒有使用任何外部錄音或素材，可自由使用。重新產生：`python3 tools/generate_sfx.py`（需要 numpy 與 ffmpeg）。遊戲內可在「設定 → 外觀與音效」關閉。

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
app/src/main/java/com/islandsurvival/app/
  domain/    純 Kotlin 規則：計時狀態機、違規判定、結算、島嶼規則（可單元測試）
  data/      Room 實體、DAO、Repository（冪等結算、交易）
  platform/  UsageStats、App 清單、完成鬧鐘與通知
  ui/        Compose 畫面（5 個分頁）、3D 等角地圖、封印畫面、設計系統
app/src/test/  domain 測試、Room 測試、Robolectric UI 流程測試
app/schemas/   Room schema 匯出（供日後 migration）
docs/          計畫書、設計系統、截圖
```

## 權限

| 權限 | 用途 | 拒絕時 |
|---|---|---|
| 使用情況存取（Usage Access） | 結算時查詢黑名單 App 在專注期間是否在前景 | 照常計時與領獎，不偵測違規、不扣 HP |
| 通知 | 專注結束提醒 | 不提醒，打開 App 時照樣結算 |
| 顯示在其他應用程式上層（封印守護） | 專注與睡眠時用封印畫面蓋住封印的 App | 不封鎖，只在結束時用使用情況存取檢查 |
