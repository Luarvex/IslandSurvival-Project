# 孤島求生｜UI 設計系統

> **0.60.0 視覺改版「島嶼黃昏」**（沒有改功能）：預設改用自己的配色而不是桌布動態配色（設定裡仍可開）；淺色是沙色紙面＋墨青文字＋銅橙主色＋潟湖青第二色，深色是日落後的海＋燈火金。字階與圓角集中在 `Type.kt`：大標題與數字用襯線，內文用無襯線，卡片 24 dp。卡片一律平面＋1 dp 髮絲線（`outlineVariant`），不用陰影；每個區塊標題前有一條銅色小標。導覽列、專注頁底欄、島嶼面板與商店卡片用同一種髮絲線語言。下方的色票表是舊版琥珀，以 `Theme.kt` 的 `AmberLight`／`AmberDark` 為準。

> 0.13.0 起介面改用 **Material 3 Expressive**（`MaterialExpressiveTheme`、`MotionScheme.expressive()`；`material3` 1.5.0-alpha18）。0.11.0 起為 Material Design 3：Material You 動態配色、M3 字級與圓角、M3 元件與 Material 圖示。0.6.0 起的介面規範。以 [ui-ux-pro-max](https://github.com/nextlevelbuilder/ui-ux-pro-max-skill) skill 產生方向，再依產品調整。程式碼位置：`app/src/main/java/com/islandsurvival/app/ui/Theme.kt`、`MaterialSymbols.kt`、`PixelIcons.kt`、`Components.kt`。

## 方向

| 項目 | skill 查詢結果 | 採用 |
| --- | --- | --- |
| 產品類型 | `habit tracker gamification mobile` → Habit Tracker | 活潑的方塊風格（Vibrant & Block-based），圓角卡片、粗體數字 |
| 配色 | `streak progress reward` → 連續天數琥珀橘＋習慣綠 | 主色琥珀、次色翠綠、第三色海藍 |
| 遊戲畫面 | `pixel art retro game` → Pixel Art | 地圖、建築、圖示用像素風；文字仍用系統字型以保可讀性 |
| 技術棧 | `--stack jetpack-compose` | Material 3 tokens、StateFlow、LazyColumn、測試用 testTag |

## 色票（兩套主題，跟隨系統）

Android 12 以上預設用 Material You 動態配色（`dynamicLightColorScheme`／`dynamicDarkColorScheme`），顏色取自桌布。關閉動態配色（或 Android 11 以下）時，使用玩家在「設定 → 外觀與音效」選的主題配色（`ThemePalette`，9 種）：預設「琥珀」就是下表的原版品牌色系；其餘 8 種（櫻花、珊瑚、抹茶、森林、薄荷、海洋、薰衣草、石墨）由種子色相與彩度依 M3 色調規則產生（`Palettes.kt`：CIELAB 明度當色調，各角色固定色調），`PalettesTest` 檢查每種配色淺色／深色的文字對比都 ≥ 4.5:1。

| 角色 | 淺色 | 深色 |
| --- | --- | --- |
| 背景 | `#FFF8EC` 沙色 | `#071C2E` 深海 |
| 卡片 | `#FFFFFF` | `#0F2C46` |
| 主要文字 | `#1C1917` | `#F1F5F9` |
| 次要文字 | `#57534E` | `#B8C7D6` |
| 主色（按鈕、強調） | `#B45309` | `#FBBF24` |
| 次色（進度、完成） | `#047857` | `#34D399` |
| 錯誤 | `#B91C1C` | `#FCA5A5` |

- 所有文字配色對比 ≥ 4.5:1（已用程式量測 22 組，最低 4.76）。
- 遊戲數值色（金幣、連續天數、HP）只用在圖示與進度條，不拿來當文字顏色。
- 地圖與封印畫面固定為「夜晚海面」，不隨主題變色；地圖上的資訊放在半透明深色底上。

## 間距、字級、形狀

- 間距只用 4／8／12／16／24／32 dp。
- 字級一律用 `MaterialTheme.typography`，不寫死 sp；內文 16sp，最小 12sp。
- 字級與圓角：Material 3 預設值（`Typography()`、`Shapes()`；卡片 12、底部面板 28 dp）。
- 圖示尺寸 token：16／20／24／32 dp。

## 圖示

- 介面圖示（`Glyph`）用 Material 圖示（實心款、24dp 格線，路徑資料放在 `MaterialSymbols.kt`，不引入 material-icons-extended），跟隨主題著色。
- 遊戲數值（金幣、HP、鑽石…）用自繪 12×12 像素徽章 `Badge`；地圖與建築也維持像素風。不用 emoji。
- 元件：卡片 `ElevatedCard`（extraLarge 圓角）、清單 `ListItem`、頁首 `TopAppBar`、分頁 `ShortNavigationBar`（選中指示用 primaryContainer，跟著主題主色）、商店分頁 `PrimaryTabRow`、提示 `Snackbar`。
- Expressive 元件：進度用 `LinearWavyProgressIndicator`／`CircularWavyProgressIndicator`（地圖 HUD 小於 8dp 的進度條維持平的）；島嶼動作用 `HorizontalFloatingToolbar`；單選時長與目標用 `ToggleButton`；主要按鈕用 `ButtonDefaults.shapes()` 按下變形；載入用 `LoadingIndicator`／`ContainedLoadingIndicator`；重點標題用 `*Emphasized` 字級。
- 與文字並列的裝飾圖示不給無障礙說明；單獨表達意思的圖示一定要有 `contentDescription`。

## 導覽

| 分頁 | 內容 |
| --- | --- |
| 島嶼 | 全螢幕 3D 地圖、數值列、建造／開拓面板、地圖按鈕（放大、縮小、回中心） |
| 今日 | 今日目標與寶箱、連續天數、今日任務、最近紀錄 |
| 專注 | 時長、封印 App、封鎖模式狀態、規則；開始按鈕固定在底部 |
| 收藏 | 領土進度、漂流物、里程碑、商店建築圖鑑 |
| 設定 | 每日目標、封鎖與權限、隱私、測試工具、清除資料 |

- 第一次打開先顯示權限設定頁（通知 → 使用情況存取 → 封鎖模式），每項都說明用途、都可略過；完成後才進入分頁。
- 專注中、結算、選擇封印 App、結帳為全螢幕頁面，不顯示分頁列。
- 返回鍵：全螢幕頁 → 分頁；建造／開拓模式 → 地圖；其他分頁 → 島嶼；島嶼 → 離開 App。

## 互動與無障礙

- 音效（`platform/Sounds.kt`）只在有意義的事件播放：開始／完成／放棄專注、升級、領獎、開寶箱、建造、開拓、購買、使用道具、失敗、起火，以及切換分頁的輕點聲；跟隨媒體音量，可在設定關閉。音檔由 `tools/generate_sfx.py` 合成。

- 可點元件 ≥ 48dp；按壓都有漣漪回饋。
- 地圖是唯一有手勢的區域（不放在可捲動頁面裡），所有手勢都有按鈕替代。
- 系統開啟「移除動畫」時：海浪、星星、閃爍旗子、面板滑動、分頁淡入都停止。
- 系統字體 1.5 倍時版面仍可用（有自動化截圖測試）。
- 狀態不只靠顏色表達（HP 有數字、封鎖狀態有文字）。

## 上線前檢查（摘自 skill 的 Pre-Delivery Checklist）

- [x] 沒有 emoji 圖示；同一套圖示家族
- [x] 語意化色票，沒有各畫面自訂的寫死顏色
- [x] 淺色、深色主題分別截圖驗證
- [x] 文字對比 ≥ 4.5:1（兩套主題）
- [x] 觸控目標 ≥ 48dp
- [x] 手勢有按鈕替代
- [x] 減少動態效果、大字體
- [x] 分頁列與底部按鈕不遮住內容；遵守安全區域
- [ ] 真機上的螢幕閱讀器（TalkBack）巡覽順序
- [ ] 平板與橫向（目前鎖定直向）
