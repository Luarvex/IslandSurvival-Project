# 孤島求生 0.80.8 競賽版

### Google Play 的「無邊框畫面」提醒
Play Console 對 0.80.1 提出兩則「使用者體驗」提醒：「可能不會向所有使用者顯示無邊框畫面」和「應用程式使用已淘汰的無邊框 API 或參數」。

- App 本來就有呼叫 `enableEdgeToEdge()`，各畫面也都有處理系統列的插邊（`safeDrawingPadding` 等），所以 Android 15 以上的畫面沒有問題。
- 我們自己的程式裡用到的兩個已淘汰設定這版拿掉了：
  - 主題的 `android:statusBarColor`、`android:navigationBarColor`（Android 15 起淘汰）。啟動畫面的狀態列改用 `colorPrimaryDark` 給海的顏色，進 App 後一樣是透明的。
  - 封印畫面的 `LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES`：Android 11 以上改用 `ALWAYS`，封印畫面一樣蓋滿整個螢幕（包含鏡頭挖孔那一塊）。
- 掃描 APK 的 bytecode 後，剩下的已淘汰呼叫（`Window.setStatusBarColor`、`setNavigationBarColor`、`setDecorFitsSystemWindows`）都在 Google 自己的 AndroidX 函式庫裡：`androidx.activity` 的 `EdgeToEdgeApi23/26/29` 和 `androidx.core` 的 `WindowCompat`。它們只在 Android 14 以下執行，是 `enableEdgeToEdge()` 為了舊版手機的相容做法。最新的 `androidx.activity` 1.13.0 也還有，所以升級函式庫消不掉，Play 上的第二則提醒可能還會留著。這只是建議，不會擋上架。

### 其他
- 通知上的「暫停／繼續專注」按鈕的接收器在測試裡直接呼叫時不會再丟出例外（之前會讓別的測試偶爾失敗）。
