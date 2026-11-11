# 孤島求生（Island Survival）

把「少滑手機、多專注」變成一座像素小島的建造遊戲。Android 版。

> **這是 `competition` 分支：2026 全國 AI 專題創意競賽的參賽版本。**
> 依競賽須知「參賽作品未達商品化階段」，這個版本拿掉了所有營利與上架相關的功能：沒有任何真錢付費（儲值、禮包、島主月卡、豪華通行證、付費送禮）、沒有廣告、沒有 Google Play 上架用的建置與文件。原本的會員限定建築改成一般建築（「榮耀」系列），用金幣就能買。改了什麼、比賽後怎麼合併回 `main`，見 [`docs/COMPETITION.md`](docs/COMPETITION.md)。

- 版本：`0.60.24` 競賽版（以正式版 0.59.0 為基礎；改了什麼見 [`docs/releases/`](docs/releases/) 裡 `competition-` 開頭的說明）
- 下載：GitHub Releases 裡 `competition-v` 開頭的版本（App 不會自己檢查 GitHub 新版，要手動下載覆蓋安裝；之後上架後由 Google Play 更新）
- 送審準備：[`docs/play/`](docs/play/)（隱私權政策、資料安全性、權限說明、商店資訊）
- 語言：繁體中文與英文（0.60.21）。「設定 → 外觀與音效 → 語言」可選跟隨系統、繁體中文、English；跟隨系統時，繁體中文手機用中文，其他語言都用英文
- 遊戲內容：專注與封印 App、3D 等角島嶼、Lv1～100、500 多款建築、大型 2×2 建築、會走動的島民與動物（輪流出門回家）、三種桌面小工具、問題回報與建議回饋、檢舉與封鎖、每日任務與月通行證、成就與圖鑑、章節故事、好友參觀與送禮、排行榜
- 宣傳與上架素材：[`assets/`](assets/)（logo、背景音樂、音效、建築與角色圖、遊戲截圖、Google Play 圖示／主題圖片／截圖）
- 計畫書：[`docs/PLAN.md`](docs/PLAN.md)（開發紀錄，含正式版的規劃）
- 設計系統：[`docs/DESIGN.md`](docs/DESIGN.md)
- 帳號與雲端存檔的後端：[`docs/supabase/`](docs/supabase/)（SQL 與登入設定）
- 交接筆記：[`docs/HANDOFF.md`](docs/HANDOFF.md)（建置環境、發布流程、踩過的坑）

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

第一次打開：

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/onboarding.png" width="180" alt="第一次打開：通知、使用情況存取、封鎖模式三個權限"><br>權限設定</td>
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

介面採用 Material 3 Expressive（`material3` 1.5.0-alpha18）：預設是琥珀色主題（0.60.20 起；以前 Android 12 以上預設 Material You 動態配色）。動態配色可以在「設定 → 外觀與音效」打開，也可以從 9 種主題配色（琥珀原版、櫻花、珊瑚、抹茶、森林、薄荷、海洋、薰衣草、石墨）挑一種。截圖由自動化 UI 測試（Robolectric）產生，用的是測試環境預設的桌布配色；測試環境沒有安裝 Instagram，所以封印畫面中間顯示的是替代字母，實機上會是 App 的圖示。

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
| 通知 | 專注結束提醒、飢餓與晚間提醒 | 不提醒，打開 App 時照樣結算 |
| 顯示在其他應用程式上層（封印守護） | 專注與睡眠時用封印畫面蓋住封印的 App | 不封鎖，只在結束時用使用情況存取檢查 |
