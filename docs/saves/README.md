# 示範存檔

| 檔案 | 內容 |
| --- | --- |
| `island-survival-lv100-town.json` | 島名「晨光港」：Lv100、HP 全滿、金幣 999,999、鑽石 9,999、開拓旗 50、每種道具 20 個、連續 100 天、故事全部看過。31×31（961 格）的領土蓋成城鎮：外圍柵欄、四個城門，兩條青石板大道在島主小屋前的粉紅廣場交會，每 5 格一條石板街，路口有路燈。街道切出的 4×4 街區每塊只放 3～5 棟，其餘留草地或原本的地形：東北是住宅區，西北是石板市集，東南是公園，西南是舊城區（塔樓、雕像）。約 150 棟建築，加上柵欄和地板。 |

| `island-survival-dragon.json` | 島名「直島黃龍」：Lv100，金幣、鑽石、道具和「晨光港」一樣。698 格的不規則島嶼，一條三格寬的**黃金巨龍**（黃金地磚，龍火燈當龍脊、龍旗當龍鰭）從西邊的龍血樹尾巴蜿蜒到東邊，在島主小屋上方拱起；龍頭是龍王像，兩棵龍血樹當龍角，前方大理石圓台上有一顆龍珠（龍戲珠）。小屋前是青石板廣場（玉龍、黃金噴泉、石燈籠），往南穿過龍門、紙燈籠到**荷花湖**（拱橋、龍泉、柳樹、烏龜、小鴨）；西邊是月門後的**竹林與茶園梯田**（茶屋、熊貓）；北邊是鳥居登上的**寶塔山**（五重塔、寶塔、龍塔、枯山水）；東邊是**燈籠市集街**（珍奶攤、茶屋、黃金盛宴攤、花燈、鯉魚旗、新年鼓、金閣）；東岬有龍神殿和龍之巢，西岬有青龍和鳳凰巢，海岸種櫻花。約 190 棟建築加 200 格地板。圖：`lv100-dragon.png`（整座島）、`lv100-dragon-close.png`（小屋附近）。 |

匯入：App 的「設定 → 存檔 → 匯入存檔」。**匯入會取代目前的整個存檔**，要保留的話先匯出。

重新產生（建築或規則改了之後）：

```bash
TOWN_SAVE_OUT=$PWD/docs/saves ./gradlew :app:testDebugUnitTest --tests '*TownSaveGenerator*'
```

產生器在 `app/src/test/java/com/islandsurvival/app/tools/TownSaveGenerator.kt`，透過 `GameRepository` 真的開拓、購買、擺放，再用 `Backup.export` 匯出，所以存檔一定符合當下的規則和資料庫版本。沒設 `TOWN_SAVE_OUT` 時會自動略過，平常的測試和 CI 不受影響。

直島黃龍是用佈局檔產生的：`tools/dragon_island.py` 排好地形、地板和建築（會印出文字版地圖預覽），寫成 `dragon-layout.json`，再由 `LayoutSaveGenerator` 透過 `GameRepository` 真的開拓、購買、擺放並匯出：

```bash
python3 tools/dragon_island.py docs/saves/dragon-layout.json
ISLAND_LAYOUT=$PWD/docs/saves/dragon-layout.json ./gradlew :app:testDebugUnitTest --tests '*LayoutSaveGenerator*'
```

要設計別的島，照 `tools/dragon_island.py` 寫一份產生佈局檔的程式（`name`、`land`、`floors`、`objects`，座標以島主小屋為原點）就可以用同一個產生器。

注意：飢餓是從產生存檔的時間開始算的，存檔放太久才匯入，島會餓。匯入後專注一場、或吃背包裡的食物就好。
