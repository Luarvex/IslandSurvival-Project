# 孤島求生 0.85.10 競賽版

內容同 0.85.9，換成工作室的網域：

- **服務條款和隱私權政策搬到 luarvex.com**：我的 → 設定 → 關於，以及登入按鈕下方的連結，改開
  - 服務條款：https://luarvex.com/products/islandsurvival/terms/
  - 隱私權政策：https://luarvex.com/products/islandsurvival/privacy/
- **聯絡信箱改成 support@luarvex.com**：伺服器收不到問題回報或建議回饋時，App 會改開寄信 App，收件人換成這個信箱。

不用執行新的 SQL。

**發布前**：先確認上面兩個網址在手機瀏覽器打得開（luarvex.com 的 Cloudflare Pages 專案和自訂網域要先設定好）。

**發布後，Play Console 要改的地方**：

- 應用程式內容 → 隱私權政策：`https://luarvex.com/products/islandsurvival/privacy/`
- 應用程式內容 → 資料安全性 → 刪除帳號網址：`https://luarvex.com/products/islandsurvival/privacy/#delete-account`
- 商店資訊的聯絡電子郵件（如果要一起換）：`support@luarvex.com`

舊版 App 開的是 islandsurvival-terms／privacy.pages.dev，那兩個網站之後會自動轉到新網址，所以舊版也打得開。
