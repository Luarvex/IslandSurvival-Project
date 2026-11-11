# 素材（宣傳影片、Google Play 上架用）

孤島求生的 logo、背景音樂、音效、遊戲美術和截圖。**全部是這個遊戲自己的東西**：美術是 App 用程式畫的像素圖（匯出成 PNG），音樂和音效是 `tools/generate_music.py`、`tools/generate_sfx.py` 合成的原創作品，沒有用任何外部素材，可以自由用在宣傳影片、商店頁和比賽資料裡。

這個資料夾不會被打包進 App。

## 直接上傳到 Google Play 的

`google-play/`

| 檔案 | Play Console 欄位 | 規格 |
| --- | --- | --- |
| `icon-512.png` | 應用程式圖示 | 512 × 512 PNG |
| `feature-graphic-1024x500.png` | 主題圖片 | 1024 × 500 PNG |
| `phone-screenshots/01.png`～`08.png` | 手機螢幕截圖 | 1080 × 1920（9:16），上方有說明文字 |
| `tablet-screenshots/` | 7 吋／10 吋平板螢幕截圖（選填） | 原始截圖 |

手機截圖的說明文字：01 放下手機，小島就會長大／02 專注計時／03 封印分心 App／04 上百款像素建築／05 每日任務與通行證／06 攤位營業／07 升級獎勵／08 清晨到深夜。

## logo

`logo/`

| 檔案 | 用途 |
| --- | --- |
| `icon-1024.png`、`icon-512-google-play.png`、`icon-192.png` | 方形圖示（App 圖示的可見範圍） |
| `icon-round-1024.png` | 圓形圖示（影片片頭、簡報） |
| `adaptive-foreground-1080.png` | 圖示前景（島、小屋、椰子樹），透明背景，可以單獨拿來疊在畫面上 |
| `adaptive-background-1080.png` | 圖示背景（天空與海） |

## 音樂與音效

`audio/music/`：5 首原創 8-bit 背景音樂，都可以無縫循環。

| 曲子 | 遊戲裡什麼時候播 | 檔案 |
| --- | --- | --- |
| `bgm_title` | 登入、第一次開啟、故事 | `.ogg`（遊戲原檔）、`.mp3`、`_2min.mp3` |
| `bgm_island` | 島嶼・白天 | 同上 |
| `bgm_night` | 島嶼・夜晚與深夜 | 同上 |
| `bgm_focus` | 專注 | 同上 |
| `bgm_shop` | 商店 | 同上 |

`_2min.mp3` 是循環接成約 2 分鐘、最後 3 秒淡出的版本，剪影片直接鋪底用。

`audio/sfx/`：14 種 8-bit 音效，`.ogg`（遊戲原檔）和 `.wav`（剪輯軟體用）。

| 檔案 | 什麼時候 |
| --- | --- |
| `sfx_tap` | 按任何按鈕 |
| `sfx_focus_start`／`sfx_focus_complete` | 專注開始／完成 |
| `sfx_abandon` | 放棄專注 |
| `sfx_coin`、`sfx_purchase` | 拿到金幣、購買 |
| `sfx_place`、`sfx_expand` | 放置建築、開拓土地 |
| `sfx_chest`、`sfx_item` | 開寶箱、使用道具 |
| `sfx_level_up` | 升級 |
| `sfx_error` | 不能做的操作 |
| `sfx_fire`、`sfx_game_over` | 大火、Game Over |

## 遊戲美術

`images/`（都是透明背景的 PNG，像素清晰，可以再放大）

| 資料夾 | 內容 |
| --- | --- |
| `buildings/<分類>/` | 全部 525 款建築和動物，每張 512 × 512，依商店分類放（植物、家具、房屋、攤位、動物……）。`buildings/index.csv` 列出每個檔案的中英文名稱、分類、解鎖等級和價格（Excel 可直接開） |
| `characters/` | 島民（漁夫等）、村民、小動物（貓、狗、雞、兔子……）和玩家預設造型，每個角色兩張走路動畫（`_1`、`_2`），影片裡交替播放就會走路。`index.csv` 是中英文名稱 |
| `icons/` | 道具與介面的像素圖示（金幣、鑽石、開拓旗、寶箱、藥水……），256 × 256。`items.csv` 列出每個道具用哪個圖示 |
| `island/` | Lv100 展示島（`docs/saves/` 那份存檔）在清晨、白天、下午、夜晚、深夜的遊戲畫面，每個時段三種距離：`default`（一般）、`close`（拉近）、`whole`（整座島） |

## 遊戲截圖

`screenshots/`：UI 測試自動拍的原始截圖（1233 × 2673），影片裡帶過各個畫面用。

| 資料夾 | 內容 |
| --- | --- |
| `phone/` | 手機各畫面：登入、新手引導、故事、島嶼、專注、封印畫面、結算、今日、背包、商店、好友、排行榜、設定、Game Over、大火…… |
| `dark-theme/` | 深色模式 |
| `tablet/`、`tablet-portrait/` | 平板橫向、直向 |
| `english/` | 英文介面 |
| `large-text/` | 大字體 |

只有管理員看得到的畫面（管理員回報列表、測試工具）沒有放進來。截圖是測試用的新島嶼（Lv1），要拍熱鬧的島請用 `images/island/`，或在手機上用自己的島錄影。

## 重新產生

App 的畫面或美術改了之後，在 repo 根目錄執行（需要 Android 建置環境、ffmpeg、Python 的 Pillow，見 `docs/HANDOFF.md`）：

```bash
python3 tools/export_assets.py
```

它會跑 `app/src/test/java/com/islandsurvival/app/tools/AssetExporter.kt`（用 App 自己的繪圖程式匯出 logo、建築、角色、圖示和展示島）和全部 UI 測試（拍截圖），再整理成這個資料夾，並重做 Google Play 的主題圖片和加上說明文字的截圖。說明文字和挑哪幾張截圖在 `tools/export_assets.py` 的 `PLAY_SHOTS`。
