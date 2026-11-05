# 示範存檔

| 檔案 | 內容 |
| --- | --- |
| `island-survival-lv100-town.json` | 島名「晨光港」：Lv100、HP 全滿、金幣 999,999、鑽石 9,999、開拓旗 50、每種道具 20 個、連續 100 天、故事全部看過。21×21 的領土蓋成城鎮：外圍柵欄、四個城門，兩條青石板大道在島主小屋前的廣場交會，半路一圈環狀道路；東北是住宅區，西北是市集，東南是公園，西南是舊城區（塔樓、雕像）。共 600 多棟建築。 |

匯入：App 的「設定 → 存檔 → 匯入存檔」。**匯入會取代目前的整個存檔**，要保留的話先匯出。

重新產生（建築或規則改了之後）：

```bash
TOWN_SAVE_OUT=$PWD/docs/saves ./gradlew :app:testDebugUnitTest --tests '*TownSaveGenerator*'
```

產生器在 `app/src/test/java/com/islandsurvival/app/tools/TownSaveGenerator.kt`，透過 `GameRepository` 真的開拓、購買、擺放，再用 `Backup.export` 匯出，所以存檔一定符合當下的規則和資料庫版本。沒設 `TOWN_SAVE_OUT` 時會自動略過，平常的測試和 CI 不受影響。
