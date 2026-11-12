# 孤島求生 0.60.25 競賽版

### 登出和訪客模式
- **登出**：先把島上傳到雲端，再把島從這支手機上移除，回到登入頁。在登入頁：
  - 登入原本的帳號：島從雲端回來（不會再問你要用哪一份）。
  - 登入別的帳號：拿到那個帳號自己的島，還沒有島就建一座新的。
  - 先不登入，直接玩：從一座全新的島開始，有開場故事。
- **改用訪客模式（保留這座島）**（新按鈕，在登出上面）：先上傳到雲端，然後不登入、繼續在這支手機上玩這座島。這座島還是原本帳號的，別的帳號登入也拿不走；登入原本的帳號就能繼續同步。
- 兩種都要有網路才能做（要先上傳），沒網路時會提示你。
- 登出不用再等伺服器回應，按下去馬上完成。

### 島屬於誰，重裝 App 也記得
- 解除安裝再重裝、換手機轉移資料時，Android 會把島還原回來。現在連「這座島是哪個帳號的」也會一起還原，別的帳號登入一樣拿不走。

---

- Sign out: uploads the island, removes it from this phone and opens the sign-in page. Signing in to the same account brings it back; another account gets its own island; playing without signing in starts a new island.
- New "Play as a guest (keep this island)": uploads, signs out and keeps playing this island on this phone. It stays the account's island; other accounts can't take it.
- Whose island it is now goes along with Android's backup and phone-to-phone transfer, so a restored island still belongs to its account.
