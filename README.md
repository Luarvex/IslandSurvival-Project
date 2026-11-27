# 孤島求生（Island Survival）

把「少滑手機、多專注」變成一座像素小島的建造遊戲。Android 版，遊戲完全離線。測試版只為了 App 內更新連到 GitHub，不會傳送任何遊戲資料；之後上架的正式版沒有網路權限。

> **這是 `competition` 分支：2026 全國 AI 專題創意競賽的參賽版本。**
> 依競賽須知「參賽作品未達商品化階段」，這個版本拿掉了所有營利功能：沒有任何真錢付費（儲值、禮包、島主月卡、豪華通行證、付費送禮）、沒有廣告。原本的會員限定建築改成一般建築（「榮耀」系列），用金幣就能買。改了什麼、比賽後怎麼合併回 `main`，見 [`docs/COMPETITION.md`](docs/COMPETITION.md)。
> 這個版本目前也在 Google Play **封閉測試**（不公開，只有名單內的測試者）。封閉測試算不算「商品化」，請對照競賽規定。

- 版本：`0.85.0` 競賽版（以正式版 0.59.0 為基礎；改了什麼見 [`docs/releases/`](docs/releases/) 裡 `competition-` 開頭的說明）
- 下載：
  - **Google Play 封閉測試**：名單內的測試者從 Play 安裝，之後由 Play 更新。
  - **GitHub Releases** 裡 `competition-v` 開頭的版本：測試金鑰簽的 APK，要手動下載覆蓋安裝（App 不會自己檢查 GitHub 新版）。和 Play 版的簽章不同，兩者不能互相覆蓋安裝。
  - ⚠ **只從 Google Play 或這個 repo 的 Releases 安裝。** 別人另外傳給你的孤島求生 APK 不要裝：測試金鑰是公開的，假的 APK 也能覆蓋安裝並讀到你的登入資料。
- 送審準備：[`docs/play/`](docs/play/)（隱私權政策、資料安全性、權限說明、商店資訊）
- 語言：繁體中文與英文（0.60.21）。「設定 → 外觀與音效 → 語言」可選跟隨系統、繁體中文、English；跟隨系統時，繁體中文手機用中文，其他語言都用英文
- 遊戲內容：專注與封印 App、3D 等角島嶼、Lv1～100、500 多款建築、大型 2×2 建築、會走動的島民與動物（輪流出門回家）、三種桌面小工具、問題回報與建議回饋、檢舉與封鎖、每日任務與月通行證、成就與圖鑑、章節故事、好友參觀與送禮、排行榜；0.80 起有互動式新手教學（嚮導露米）、摯友與鄰居島（幫忙蓋、沒有摯友時是 NPC 汐川的島）、島嶼留言板、釣魚小遊戲（蓄力拋竿、收線拉鋸）、每日幸運轉盤、10 種每日島上事件小遊戲、島民好感度、專注子分類、管理員回覆回報並送處理謝禮
- 宣傳與上架素材：[`assets/`](assets/)（logo、背景音樂、音效、建築與角色圖、遊戲截圖、Google Play 圖示／主題圖片／截圖）
- 計畫書：[`docs/PLAN.md`](docs/PLAN.md)（開發紀錄，含正式版的規劃）
- 設計系統：[`docs/DESIGN.md`](docs/DESIGN.md)
- 帳號與雲端存檔的後端：[`docs/supabase/`](docs/supabase/)（SQL 與登入設定）
- 交接筆記：[`docs/HANDOFF.md`](docs/HANDOFF.md)（建置環境、發布流程、Google Play 的 AAB、踩過的坑、還沒在真機上驗的東西）

## 截圖

底部 5 個分頁：島嶼、任務（0.80.6 以前叫「今日」）、背包、商店、我的；專注從島嶼頁的「專注」按鈕進去。下面的截圖是舊版畫面，分頁名稱和現在不同。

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

介面採用 Material 3 Expressive（`material3` 1.5.0-alpha18）：預設是琥珀色主題（0.60.20 起；以前 Android 12 以上預設 Material You 動態配色）。動態配色可以在「設定 → 外觀與音效」打開，也可以從 9 種主題配色（琥珀原版、櫻花、珊瑚、抹茶、森林、薄荷、海洋、薰衣草、石墨）挑一種。截圖由自動化 UI 測試（Robolectric）產生，用的是測試環境預設的桌布配色；測試環境沒有安裝 Instagram，所以封印畫面中間顯示的是替代字母，實機上會是 App 的圖示。

## 玩法

1. 選擇要「封印」的 App（例如 IG、YouTube），設定專注時長。
2. 放下手機。專注中通知欄有倒數和進度條（Android 16 會顯示在狀態列），時間到會收到一則提醒。
3. 開了「封鎖模式」的話，專注中打開封印的 App 會被「封印畫面」蓋住；要關掉它、暫停專注來用一下，由你決定。
4. 回到島上結算：獲得 XP、金幣、HP。沒開封鎖模式時，用了黑名單 App 超過 8 秒會扣 HP。
5. 用金幣花 1～3 分鐘蓋點東西，然後再去專注。
6. 專注之間可以去釣魚（專注越多魚餌越多）、轉每日幸運轉盤、玩每天的島上事件、找島民聊天，或按「鄰居 ›」到摯友（或 NPC 汐川）的島幫忙蓋、在留言板寫字（0.80）。

每天有專注目標、寶箱、3 個任務和連續天數；超過目標後收益遞減，所以每天來一點比一次刷很久划算。

島嶼是 3D 等角地圖：從 5×5 起步，用每日任務換來的開拓旗往任何方向擴張，土地沒有上限。商店有 473 款建築（含 50 款每年 11 月到 2 月販售的冬季限定），一路解鎖到 Lv100；建築在商店買進背包後再放到島上，地板平鋪在地格上，可以和建築疊在同一格；鑽石只能在星期一礦坑挖到，可以買鑽石建築。商店也賣傷藥、土地營養劑、食物、防火護符等道具。

太久沒專注島嶼會餓：飢餓值每小時上升，到達上限（隨等級提高）後每 10 分鐘扣 10 HP；使用休息券當天不會飢餓。從吃飽到挨餓大約 2～4 天，等級越高撐越久（0.71.1）。要離開幾天可以開「我的 → 度假模式」：飢餓暫停、不會扣 HP，度假期間只能結束度假。島嶼頂欄顯示的是「飽足度」（0.71.0 起）：吃飽時那條是滿的，越餓越短，跟 HP 一樣。

HP 歸零島上會起火，部分土地變焦黑；建築不會消失，完成專注或花金幣都能修復。

## 帳號與雲端存檔

不登入也能完整遊玩，島只存在這支手機上。用 Google 登入後，離開 App 時會自動備份到雲端，換手機登入就能拿回島。

**一座島只屬於一個帳號**（0.60.23 起），不會跑到別的帳號：

| 情況 | 結果 |
|---|---|
| 換成另一個帳號登入 | 拿到那個帳號自己的島；它還沒有島，就從一座新島和開場故事開始 |
| 設定 → 帳號與雲端存檔 → **登出** | 先上傳，再把島從這支手機移除，回到登入頁。登回原帳號，島就回來 |
| 設定 → 帳號與雲端存檔 → **改用訪客模式（保留這座島）** | 先上傳，登出，繼續在這支手機上離線玩這座島。島還是原帳號的，別的帳號拿不走 |
| 解除安裝再重裝、換手機轉移 | Android 的備份會把島和「島是誰的」一起還原 |

登出和訪客模式都要先上傳成功，沒有網路時不能登出。

## 公告與信箱

管理員發的公告會在玩家打開 App 時跳出一次，之後收在 **我的 → 信箱**。信件可以一封一封刪除，或一次「刪除已讀」（0.71.6）。管理員可以排程發布、編輯、收回公告，並看到確認率（0.71.6～0.71.7，伺服器設定見 [`docs/supabase/README.md`](docs/supabase/README.md) 第 10a 節）。

## 音效

所有音效都由 [`tools/generate_sfx.py`](tools/generate_sfx.py) 用程式合成（正弦波、三角波、方波與濾波雜訊），沒有使用任何外部錄音或素材，可自由使用。重新產生：`python3 tools/generate_sfx.py`（需要 numpy 與 ffmpeg）。遊戲內可在「設定 → 外觀與音效」關閉。

## 建置

需要 JDK 17+ 與 Android SDK（platform 36）。

```bash
echo "sdk.dir=/path/to/android-sdk" > local.properties
./gradlew :app:assembleDebug        # APK 在 app/build/outputs/apk/debug/
./gradlew :app:testDebugUnitTest    # 單元測試 + Robolectric UI 流程測試
```

UI 流程測試可以順便輸出截圖：`SCREENSHOT_DIR=$PWD/build/screenshots ./gradlew :app:testDebugUnitTest`。

`assembleRelease` 和 GitHub 上的 APK 都用 repo 裡的測試金鑰（`app/signing/`）簽，**不能上 Google Play**。Play 用的 AAB 要用上傳金鑰簽：在 Android Studio 用 Build → Generate Signed App Bundle，或讓 GitHub Actions 的「Build AAB」用 Secrets 裡的金鑰包。做法和目前的狀況見 [`docs/HANDOFF.md`](docs/HANDOFF.md) 第 3a 節。

## 專案結構

```
app/src/main/java/com/islandsurvival/app/
  domain/    純 Kotlin 規則：計時狀態機、違規判定、結算、島嶼規則（可單元測試）
  data/      Room 實體、DAO、Repository（冪等結算、交易）
  platform/  UsageStats、App 清單、完成鬧鐘與通知、封印守護、雲端（Supabase）、自動存檔、小工具
  ui/        Compose 畫面（5 個分頁）、3D 等角地圖、封印畫面、設計系統
app/src/test/  domain 測試、Room 測試、Robolectric UI 流程測試
app/schemas/   Room schema 匯出（供日後 migration）
docs/          計畫書、設計系統、交接筆記、各版說明、Google Play 送審文件、Supabase SQL、截圖
```

## 權限

| 權限 | 用途 | 拒絕時 |
|---|---|---|
| 使用情況存取（Usage Access） | 結算時查詢黑名單 App 在專注期間是否在前景 | 照常計時與領獎，不偵測違規、不扣 HP |
| 通知 | 專注中的倒數（Android 16 是狀態列的即時更新）、專注結束提醒、飢餓與晚間提醒 | 沒有倒數也不提醒，打開 App 時照樣結算 |
| 顯示在其他應用程式上層（封印守護） | 專注與睡眠時用封印畫面蓋住封印的 App | 不封鎖，只在結束時用使用情況存取檢查 |

封印守護只需要上面後兩項：使用情況存取和顯示在其他應用程式上層（0.70.2 起不再列電池和背景執行，很多手機開不起來）。

匿名閃退紀錄（只有版本、手機型號和錯誤內容）第一次設定時會問，同意才傳，之後可在 設定 → 關於 更改（0.70.1 起）。
