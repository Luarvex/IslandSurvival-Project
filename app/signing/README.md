# 測試用簽章

`test.keystore` 只用來簽測試版 APK（debug 與 release）。所有測試版都用同一把金鑰，所以新版可以直接覆蓋安裝，島嶼進度不會不見。

- 密碼與別名都是 `islandrebirth-test`，寫在 `app/build.gradle.kts`。
- 金鑰是公開的，**不能用來上架 Google Play**。上架時要另外產生正式金鑰，放在 GitHub Secrets，不要提交進 repo。
