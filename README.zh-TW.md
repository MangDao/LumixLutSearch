<!-- markdownlint-disable MD033 MD041 -->

<p align="center">
  <a href="./README.md">简体中文</a> ·
  <b>繁體中文</b> ·
  <a href="./README.en.md">English</a> ·
  <a href="./README.ja.md">日本語</a>
</p>

<div align="center">
  <img src="docs/icon/icon-512.png" width="150" alt="LUT 搜尋器" />

# LUT 搜尋器

  <p align="center">
    <em>🔍 瀏覽 · 篩選 · 下載 LUMIX Lab 社群 LUT</em>
    <br />
    <br />
    <a href="https://github.com/MangDao/LumixLutSearch/releases/latest"><strong>📥 下載最新版</strong></a>
    ·
    <a href="./CHANGELOG.md">📝 更新記錄</a>
    ·
    <a href="https://github.com/MangDao/LumixLutSearch/issues">💬 回報問題 / 許願功能</a>
  </p>

  <p align="center">
    <img alt="Platform" src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white" />
    <img alt="Language" src="https://img.shields.io/badge/Java-100%25-007396?style=flat-square&logo=openjdk&logoColor=white" />
    <a href="./LICENSE"><img alt="License" src="https://img.shields.io/github/license/MangDao/LumixLutSearch?style=flat-square&color=00c8c8" /></a>
    <br />
    <a href="https://github.com/MangDao/LumixLutSearch/releases/latest"><img alt="Release" src="https://img.shields.io/github/v/release/MangDao/LumixLutSearch?style=flat-square&label=release&color=00c8c8" /></a>
    <a href="https://github.com/MangDao/LumixLutSearch/releases"><img alt="Downloads" src="https://img.shields.io/github/downloads/MangDao/LumixLutSearch/total?style=flat-square&color=00c8c8" /></a>
    <img alt="Dependencies" src="https://img.shields.io/badge/deps-ffmpeg--kit--min%20only-00c8c8?style=flat-square" />
    <br />
    <img alt="Commit Activity" src="https://img.shields.io/github/commit-activity/m/MangDao/LumixLutSearch?style=flat-square&color=00c8c8" />
    <a href="https://github.com/MangDao/LumixLutSearch/stargazers"><img alt="Stars" src="https://img.shields.io/github/stars/MangDao/LumixLutSearch?style=flat-square&logo=github&color=00c8c8" /></a>
  </p>

官方 App 沒有全文檢索 · 不能多維篩選 · 看不到排行榜
這個工具把這些補上 🎉

</div>

<p align="center">
  <img src="docs/promo/01-封面.png" width="100%" alt="LUT 搜尋器" />
</p>

> [!Caution]
> **本專案為非官方工具，與 Panasonic 無任何關聯。** 請僅從 [GitHub Releases](https://github.com/MangDao/LumixLutSearch/releases) 下載。
> 資料來自 LUMIX Lab 公開 API，本儲存庫**不打包、不散佈任何 LUT 檔案**，所有下載皆直連官方端點。

> [!Tip]
> **裝了就能用，不用翻設定**：系統語言是 English / 日本語 就自動用對應語言，
> 是繁體中文就用繁體，其餘語言回退英文。首次引導頁頂端還有一排語言選擇。
>
> 套 LUT 效果不對、或想加功能，歡迎到 [Issues](https://github.com/MangDao/LumixLutSearch/issues) 說一聲。

---

## ✨ 為什麼需要它

LUMIX Lab 官方 App 能看 LUT、能下載，但**找起來很費勁**：

- 🔎 **沒有全文檢索** —— 只能一頁一頁翻
- 🎛️ **不能多維篩選** —— 想找「日本創作者拍的、VLOG 風格的風景片」只能靠眼睛
- 🏆 **看不到排行榜** —— 下載量最高的那批好 LUT 沉在清單深處

這個工具把這些補上：本機鏡像整個目錄，檢索、篩選、排序全部跑在同一條 SQL 上，
毫秒級出結果。**不到 250 KB 的資料庫，裝下全部 210 支 LUT 的所有資訊。**

---

## 🚀 功能一覽

- 🔍 **全文檢索 · 結果分組**
  - 標題、創作者、簡介三個欄位一起搜，邊打邊出建議
  - 結果分成「標題 / 創作者命中」和「簡介中出現」兩組 —— 搜 `port` 時前者 1 筆、後者 15 筆，一眼分清哪個才是你要的
  - 搜尋記錄可長按刪除，熱門詞依真實下載量取前 12

- 🎛️ **多維篩選 · 分面計數**
  - 題材 × 風格 × 國家 × 排序，四組條件任意組合
  - **計數是跟著已選條件即時算的**：選了「影片」之後，13 種風格裡只有 VLOG 還能選，其餘當場變 0 並反灰
  - 不這樣算的話，選完相片再點還寫著 95 的 VLOG，只會得到一片空白

- 🏆 **下載排行榜 · 題材切換**
  - 官方不給排行榜，這裡用真實的 `download_number` 自己排
  - 全部 / 影片 / 相片三種口徑隨時切換，前三名高亮

- ⭐ **願望清單 · 收藏與下載分離**
  - 沒下載過的也能先收藏：「這支不錯，先記下來，要用再下」
  - `favorites` 與 `downloads` 兩張獨立資料表，一支 LUT 可以只收藏、也可以既收藏又下載

- 🖼️ **官方樣張滑動對比**
  - 每支 LUT 都有官方提供的原圖 + 效果圖，拖動把手看差異
  - 可以換成自己的相片直接試，不必先下載

- 🎨 **內建 LUT 編輯器**
  - 相片和影片都能套：調整 / HSL / 色調分離 / 色調曲線 / 裁切 / 相框 / 雙 LUT 疊加
  - 支援 **V-Log**（自動辨識松下 PhotoStyle），影片可套 LUT + 變速匯出
  - 全程本機處理，不上傳、不需要帳號

- 🌏 **四種介面語言**
  - 简体中文 / 繁體中文 / English / 日本語，App 內切換，立即生效不重啟
  - API 沒有 `zh-TW`，繁體欄位下 LUT 簡介在本機做簡轉繁（297 組字對 + 16 條詞級規則）

- 📦 **下載直連官方 API**
  - 取 33-grid `.cube`，存到公用 `Download/LUMIX_LUT/`
  - 背景執行，頂端出細進度條，可以繼續翻清單看別的

- 🔔 **檢查更新**
  - 啟動時靜默查一天一次，發現新版只在「我的」掛個橘點，不彈窗打擾

---

## 📥 下載安裝

到 [**Releases**](https://github.com/MangDao/LumixLutSearch/releases/latest) 下載 APK，
手機上允許「安裝未知來源應用程式」即可。

| 檔案 | 大小 | 說明 |
|---|---|---|
| `LumixLutSearch-3.1.0.apk` | 22.4 MB | **推薦**。官方建置，功能完整，不含除錯素材 |

命名規則固定為 `LumixLutSearch-<版本號>.apk`，到 Releases 頁面找最新的那個即可。
這個包和 v2.5 之後的包是同一個 debug 簽章，可以覆蓋安裝、升級不遺失資料。

**固定下載連結**（永遠指向最新版，可直接分享）：

```
https://github.com/MangDao/LumixLutSearch/releases/latest/download/LumixLutSearch-latest.apk
```

> [!NOTE]
> **Android 8.0 以上**，僅 **arm64-v8a**。編輯器需要 **OpenGL ES 3.0**
> （不支援時只會提示，不會當掉）。

---

## 📸 介面預覽

<table>
<tr>
<td width="33%" valign="top">
<img src="docs/promo/03-发现.png" width="100%" />
</td>
<td width="33%" valign="top">
<img src="docs/promo/04-排行.png" width="100%" />
</td>
<td width="33%" valign="top">
<img src="docs/promo/05-筛选.png" width="100%" />
</td>
</tr>
<tr>
<td width="33%" valign="top">
<img src="docs/promo/06-搜索.png" width="100%" />
</td>
<td width="33%" valign="top">
<img src="docs/promo/07-对比.png" width="100%" />
</td>
<td width="33%" valign="top">
<img src="docs/promo/08-收藏.png" width="100%" />
</td>
</tr>
</table>

<p align="center">
  <sub>真實介面（v3.1.0）</sub>
</p>

<p align="center">
  <img src="docs/screenshots/01-discover.png" width="19%" />
  <img src="docs/screenshots/02-ranking.png" width="19%" />
  <img src="docs/screenshots/03-filter-sheet.png" width="19%" />
  <img src="docs/screenshots/05-search.png" width="19%" />
  <img src="docs/screenshots/08-compare.png" width="19%" />
</p>

---

## 🌏 多語言

**简体中文 / 繁體中文 / English / 日本語**，App 內切換，立即生效不重啟。

- **三個切換入口**：設定頁「語言」（五檔 2×3）、「我的」頁快捷入口、首次引導頁頂端一橫排
- **首次開啟自動比對**：English / 日本語 用對應語言；zh-TW / zh-HK / zh-MO 用繁體中文；
  其餘（法語、德語…）回退英文 —— 原本這種情況會顯示中文，外國人首開滿滿中文找不到切換入口
- **簡介也跟著變**：API 依 `language` 參數回傳對應語言的簡介，切換語言後開啟詳情會自動補抓
- **翻譯涵蓋 327 條字串 + 3 組陣列 × 4 套語言**，127 個 `%1$s` 佔位符逐條驗證過

<table>
<tr>
<td width="33%" valign="top">
<img src="docs/screenshots/09-lang-picker.png" width="100%" /><br/>
<sub><b>語言選擇</b> · 自繪底部彈層，不是系統原生單選清單</sub>
</td>
<td width="33%" valign="top">
<img src="docs/screenshots/10-lang-zh-tw.png" width="100%" /><br/>
<sub><b>繁體中文</b> · 影片 / 相片 / 搜尋 / 篩選（台灣用詞，非字形直轉）</sub>
</td>
<td width="33%" valign="top">
<img src="docs/screenshots/11-lang-ja.png" width="100%" /><br/>
<sub><b>日本語</b> · 動画 / 写真 / クリエイター / フォトスタイル（松下官方術語）</sub>
</td>
</tr>
</table>

> [!WARNING]
> **一個限制，寫在明處**：LUMIX Lab API 只提供 `zh-CN` / `ja` / `en` 三種簡介語言，沒有 `zh-TW`。
> 所以繁體中文欄位下，LUT 的名稱與簡介是**本機簡轉繁**的結果，字形是繁體但用詞未必符合台灣習慣
> （例如「視頻」而非「影片」）。介面文案本身是手寫繁體，不受此影響。

---

## 🎨 宣傳素材（可自由取用）

歡迎拿去轉發、寫文章、做影片封面。

**橫版**（`docs/promo/`，適合桌機 / 網頁 / 部落格）

| 檔案 | 尺寸 |
|---|---|
| `01-封面.png` | 1280×640（GitHub 社群預覽尺寸） |
| `02-功能总览.png` | 1400×980 |
| `03-发现.png` · `04-排行.png` · `05-筛选.png` · `06-搜索.png` | 1300×820 |
| `07-对比.png` · `08-收藏.png` | 1300×820 |

**直式**（`docs/promo-vertical/`，適合手機分享）

| 檔案 | 尺寸 |
|---|---|
| `竖版-01-封面.png` | 1080×1440 |
| `竖版-02-功能总览.png` | 1080×1660 |
| `竖版-03-发现.png` · `04-排行.png` · `05-筛选.png` · `06-搜索.png` | 1080×1440 |
| `竖版-07-长图.png` | 1080×4560（一張圖講完所有功能） |
| `竖版-08-对比.png` · `09-收藏.png` | 1080×1440 |

> 直式統一 **3:4**，LINE 群組、Instagram、Facebook 都能整張顯示，不會被裁切。
> 長圖適合一次發完，不用發九宮格。

---

## 📖 更新記錄

最新版本與更早版本的詳細說明見 [**CHANGELOG.md**](CHANGELOG.md)。

<details>
<summary><b>展開查看最近兩個版本</b></summary>

### v3.1.0（2026-12-08）— 多語言

简体中文 / 繁體中文 / English / 日本語，App 內切換，立即生效不重啟。
切換延遲從 0.5 秒降到 10~30ms。順帶修掉 4 個 bug
（首次引導頁永遠不彈、語言彈窗選取項錯位、英日文字換行失效、底部頁籤寫死中文）。

### v3.0.0（2026-12-07）— 收藏、背景下載、檢查更新

收藏變成「願望清單」，沒下載過的也能先記下來；下載改為背景執行不再卡介面；
啟動時靜默檢查更新，新版本只在「我的」掛個橘點。

</details>

---

## 🔧 建置

需要 **JDK 17** 和 **Android SDK（platform 34 / build-tools 34.0.0）**。

```bash
git clone https://github.com/MangDao/LumixLutSearch.git
cd LumixLutSearch

# 指向你的 SDK（這個檔案已被 .gitignore 忽略）
echo "sdk.dir=/path/to/android-sdk" > local.properties

./gradlew assembleDebug
# 產物：app/build/outputs/apk/debug/app-debug.apk
```

Windows 下用 `gradlew.bat`。

**環境說明**：本專案**不依賴 androidx**，所有介面用原生 `View` 程式碼建構 ——
自動換行容器、底部彈層、圖片載入器都是手寫的。**唯一的第三方依賴**是
`ffmpeg-kit-min`（LGPL v3，不含外部編解碼器，只用於影片轉檔，編碼走系統 MediaCodec）。

做 GL 濾鏡對拍時，測試素材放在儲存庫根目錄 `fixtures/`，預設不進包：

```bash
./gradlew assembleDebug -PwithFixtures    # 需要素材時才加這個開關
```

---

## 🧠 一些實作說明

### 伺服器沒有檢索、沒有排序，全部在本機做

實測該 API：

- **忽略 `key`** —— 沒有全文檢索
- **忽略 `order.key`** —— 不支援排序
- 目錄**全量 210 筆**（2026-12 實測；`limit=200/500/1000` 回傳一致，分頁 `0→100`、`100→100`、`200→10`；
  用 5 個 region × 週/月共 1000 筆排行榜交叉驗證，**0 筆在目錄之外**）
- 加上 25 週年紀念專題的 3 筆，本機資料庫是 **213 筆**

所以啟動時把目錄鏡像到本機 SQLite，之後所有檢索/篩選/排序都跑在同一條 SQL 上。

### 篩選維度全部是伺服器真實欄位

`genre_code`（movie/still）· `photo_style` · `country_code` · `download_number`。

**沒有任何文字推測** —— 早先試過一個「依天氣/色調猜風格」的推測層，
因為把 `lut_0060` 判斷錯就整個刪掉了。

> 順帶一提：伺服器的國家代碼**不是 ISO**，實際是
> `JA / CH / UK / US / IRL / FR / IND / CAN / AUS / SWE / HUN`。

### 分面計數（faceted counts）

篩選項目上的筆數是**跟著已選條件即時變動的**：

```sql
-- 選「相片」後算風格分佈：套用題材，但不套用風格本身
SELECT UPPER(photo_style), COUNT(*) FROM lut
WHERE genre_code = 'still'
GROUP BY 1
```

這不是錦上添花 —— 是必需品。因為**13 種風格與題材完全互斥**
（`VLOG` 只屬於影片，其餘 12 種只屬於相片），若顯示全域筆數，
使用者選完「相片」再點還寫著「94」的 `VLOG`，就會得到 0 結果、一片空白。
現在計數為 0 且未選取的選項**直接反灰點不動**。

### 繁體簡介為什麼是本機轉的

API 的 `language` 參數只認 `zh-CN` / `ja` / `en` 三個值 —— 傳 `zh`、`zh_CN`、
`zh-Hans`、`cn`、`chs` 全部回退英文，傳 `zh-TW` 也沒有繁體回傳值。

既然拿不到繁體原文，就在顯示層用 `ZhTw.java` 轉一遍：297 組單字對應
+ 16 條詞級規則處理多音歧義字（`复杂→複雜` 但 `复古→復古`）。
作用範圍只有 API 回傳的簡介，介面文案是手寫繁體，不經過這個轉換。

---

## 🐛 開發過程中修掉的一些坑

都是「編譯通過、執行時才炸」的類型，全部在實機上實測發現：

| 問題 | 根本原因 |
|---|---|
| 一進篩選頁籤就 NPE | `Filter.keyword` 預設是 `null`，呼叫處寫的是 `.isEmpty()` |
| 清單捲動後當掉 `Failed to find view with ID text1` | 繼承 `ArrayAdapter` 後用 `removeAllViews()` 重建，把它依賴的 `text1/text2` 從檢視樹裡刪了 → 改用 `BaseAdapter` |
| 搜尋建議一打就當 | `Store.suggest` 有**自己手寫的一份欄位清單**，v1.2 給 `read()` 加了兩欄卻忘了同步 → 越界。改成共用 `COLS` 常數 |
| 半個畫面空白 | **`View.getDefaultSize()` 在 `AT_MOST/EXACTLY` 下直接回傳 `specSize`** —— 裸 `View` 用 `WRAP_CONTENT` 會撐滿全部可用空間 |
| chip 一行放不下就溢出畫面 | 橫向 `LinearLayout` 不會換行 → 自己寫了 `WrapLayout` |
| 首次引導頁永遠不彈 | 判斷條件用 `store.count() == 0`，但資料庫恆有 3 筆 25 週年專題，永遠不成立 |
| 語言彈窗選取項錯位 | 欄位值被當陣列索引用，加入繁體後 `English` 會高亮到 `繁體中文` |

---

<details>
<summary><b>📁 專案結構</b></summary>

```
app/src/main/java/io/github/lumixlut/search/
├── MainActivity.java       主容器（發現 / 排行 / 篩選 / 我的）
├── SearchActivity.java     搜尋頁（即時建議 / 記錄 / 分組結果）
├── DownloadsActivity.java  我的下載
├── FavoritesActivity.java  我的收藏
├── SettingsActivity.java   設定
├── SongyingActivity.java   25 週年紀念專欄（58 筆）
├── Api.java                API 封裝（限流重試、退避）
├── Syncer.java             目錄同步
├── Store.java              SQLite：鏡像、檢索、分面計數、下載記錄
├── Lut.java                資料模型
├── Downloader.java         下載 + 解壓 + 存檔
├── ImageLoader.java        非同步圖片載入（記憶體 LRU + 選用磁碟快取）
├── Prefs.java              設定與搜尋記錄
├── Lang.java               多語言：欄位解析、Context 包裝、系統語言辨識
├── TextLang.java           判斷一段文字屬於 zh / ja / en
├── ZhTw.java               簡體 → 繁體（API 沒有 zh-TW，本機轉換）
├── Anniv25.java            25 週年專題資料（含三語簡介與標題）
├── Anniv25Ui.java          專題頁橫幅與詳情
├── Updater.java            檢查更新（GitHub API，限流時降級抓 HTML）
├── Toast2.java             自繪提示條（可打斷，不排隊）
├── Ui.java                 設計權杖與可重用元件
├── WrapLayout.java         自動換行容器
├── CompareView.java        滑動對比元件
├── FilterSheet.java        底部彈層篩選
├── LutCardAdapter.java     卡片清單適配器
├── CreatorAdapter.java     創作者排行榜適配器
├── DlSql.java              下載記錄表 SQL
├── FavSql.java             收藏表 SQL
├── LutSql.java             目錄表 SQL
├── Shimmer.java            骨架屏微光
└── TouchExpand.java        觸覺回饋封裝
```

編輯器在 `io.github.lumixlut.edit/` 底下，是另一套介面。

</details>

---

## 🔌 API

```
BASE  https://lumix-base.jpn.panasonic.com/lutapi/v2/
HEADER lutapp-api-key: 111
```

全部 POST，無驗證。含 `filter` / `detail` / `top` / `download` 四個端點。
樣張是公開靜態資源，不需要驗證：

```
/lut/images/lut/<code>/before.jpg   1080x720
/lut/images/lut/<code>/after.jpg
```

> [!NOTE]
> 伺服器有限流（約 20 次快速請求後清空，約 45 秒恢復），程式碼裡做了
> 800ms 節流 + 指數退避。

---

## ❤️ 致謝

- [**LUMIX Lab**](https://lumix-base.jpn.panasonic.com/) — 所有 LUT 資料與官方樣張的來源
- [**ffmpeg-kit**](https://github.com/arthenica/ffmpeg-kit) — 影片轉檔（LGPL v3，唯一第三方依賴）
- 以及每一位點 Star、提 Issue、幫忙測試的朋友 ⭐

### 🤖 AI 協作

本專案在開發過程中使用了 AI 程式設計助理。依照 [LLVM 的 AI 工具政策](https://llvm.org/docs/AIToolPolicy.html)
的建議，凡是 AI 實質參與撰寫的提交，都在 commit message 末尾加 `Assisted-by` trailer 標明：

```
Assisted-by: DeepSeek:V4-Flash (DeepSeek)
```

**這裡有三個刻意的區分：**

| | 含義 |
|---|---|
| `Assisted-by` | 什麼工具幫了忙 —— 相當於成分標示 |
| `Co-Authored-By` | 「我是這個團隊的一員」—— 相當於給人發識別證，AI 不該拿 |
| `Signed-off-by` | 「我用金鑰為這次提交背書」—— 永遠只屬於人 |

所以 AI **不進入 GitHub 的貢獻者清單**（[deepseek-ai](https://github.com/deepseek-ai)
是官方組織，沒有專用 bot 帳號，本來也綁不上頭像），程式碼的最終責任
始終由提交者承擔 —— 每一行都經過人工審閱與實機測試。

> [!NOTE]
> 下面那面貢獻者頭像牆只認 GitHub 的真實 commit 記錄，所以只有人類帳號。
> AI 的參與記錄在上面的 commit trailer 裡，用 `git log --grep="Assisted-by"` 可以看到。

### 貢獻者

感謝所有參與測試與回報問題的朋友！

<a href="https://github.com/MangDao/LumixLutSearch/graphs/contributors">
  <img src="https://contrib.rocks/image?repo=MangDao/LumixLutSearch" alt="Contributors" />
</a>

---

## 🧾 授權條款

本專案基於 [MIT License](./LICENSE) 開源。

---

## ⭐ Star History

如果 LUT 搜尋器幫你省下了翻清單找 LUT 的時間，不妨點個右上角的 **Star** 支持一下 ⭐

<a href="https://www.star-history.com/?repos=MangDao%2FLumixLutSearch&type=date&legend=top-left">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/chart?repos=MangDao/LumixLutSearch&type=date&theme=dark&legend=top-left" />
    <source media="(prefers-color-scheme: light)" srcset="https://api.star-history.com/chart?repos=MangDao/LumixLutSearch&type=date&legend=top-left" />
    <img alt="Star History Chart" src="https://api.star-history.com/chart?repos=MangDao/LumixLutSearch&type=date&legend=top-left" />
  </picture>
</a>

---

## ⚖️ 免責聲明

本專案為個人學習用途，透過公開 API 存取資料，**不託管、不打包、不散佈任何 LUT 檔案**，
所有下載皆直連官方端點。與 Panasonic 及 LUMIX Lab 無任何關聯。
「LUMIX」為 Panasonic 的商標，此處僅作描述性使用。
