<!-- markdownlint-disable MD033 MD041 -->

<p align="center">
  <a href="./README.md">简体中文</a> ·
  <a href="./README.zh-TW.md">繁體中文</a> ·
  <b>English</b> ·
  <a href="./README.ja.md">日本語</a>
</p>

<div align="center">
  <img src="docs/icon/icon-512.png" width="150" alt="LUT Search" />

# LUT Search

  <p align="center">
    <em>🔍 Browse · Filter · Download LUMIX Lab community LUTs</em>
    <br />
    <br />
    <a href="https://github.com/MangDao/LumixLutSearch/releases/latest"><strong>📥 Download latest</strong></a>
    ·
    <a href="./CHANGELOG.md">📝 Changelog</a>
    ·
    <a href="https://github.com/MangDao/LumixLutSearch/issues">💬 Report a bug / Request a feature</a>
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

The official app has no full-text search · no multi-facet filtering · no leaderboard
This tool fills those gaps 🎉

</div>

<p align="center">
  <img src="docs/promo/01-封面.png" width="100%" alt="LUT Search" />
</p>

> [!Caution]
> **This is an unofficial tool with no affiliation to Panasonic.** Please download only from [GitHub Releases](https://github.com/MangDao/LumixLutSearch/releases).
> Data comes from the public LUMIX Lab API. This repository **does not bundle or redistribute any LUT files** — every download goes directly to the official endpoint.

> [!Tip]
> **It just works out of the box — no need to hunt for settings**: if your system language is English or 日本語, the app uses it automatically;
> 繁體中文 users get Traditional Chinese; everything else falls back to English. The first-run guide also has a language row at the top.
>
> If a LUT looks wrong on your footage, or you want a new feature, just open an [Issue](https://github.com/MangDao/LumixLutSearch/issues).

---

## ✨ Why this exists

The official LUMIX Lab app lets you browse and download LUTs, but **finding what you want is painful**:

- 🔎 **No full-text search** — you can only page through
- 🎛️ **No multi-facet filtering** — looking for "a VLOG-style landscape shot by a Japanese creator" means eyeballing every row
- 🏆 **No leaderboard** — the most-downloaded LUTs are buried deep in the list

This tool fills those gaps: it mirrors the whole catalog locally, so search, filter, and sort all run on a single SQL query,
returning in milliseconds. **A database under 250 KB holds every field of all 210 LUTs.**

---

## 🚀 Features

- 🔍 **Full-text search · grouped results**
  - Searches title, creator, and description together, with suggestions as you type
  - Results split into "title / creator matches" and "appears in description" — search `port` and you get 1 and 15 respectively, so you can tell at a glance which one you actually want
  - Search history is deletable with a long press; trending terms are the real top 12 by download count

- 🎛️ **Multi-facet filtering · faceted counts**
  - Genre × Photo Style × Country × Sort — combine any four
  - **Counts are recalculated live against your current selection**: pick "Video" and only VLOG remains selectable among the 13 styles; the rest drop to 0 and grey out
  - Without this, picking "Still" and then tapping a VLOG that still reads 95 gives you an empty result

- 🏆 **Download leaderboard · genre switch**
  - The official API offers no ranking, so this ranks by the real `download_number` field
  - Switch between All / Video / Still at any time; the top three are highlighted

- ⭐ **Wishlist · favorites decoupled from downloads**
  - You can favorite a LUT before downloading it: "this one looks good, save it for later"
  - `favorites` and `downloads` are separate tables — a LUT can be favorited only, or both favorited and downloaded

- 🖼️ **Official sample swipe comparison**
  - Every LUT ships with an official Original + Result image pair; drag the handle to compare
  - You can swap in your own photo to try the LUT directly, without downloading first

- 🎨 **Built-in LUT editor**
  - Applies to both photos and videos: Adjust / HSL / Split Toning / Tone Curve / Crop / Frame / Dual LUT stacking
  - Supports **V-Log** (auto-detects Panasonic PhotoStyle); videos can be graded and exported with speed change
  - Everything runs locally — no upload, no account

- 🌏 **Four interface languages**
  - 简体中文 / 繁體中文 / English / 日本語, switchable in-app, effective immediately with no restart
  - The API has no `zh-TW`, so in the Traditional Chinese slot LUT descriptions are converted from Simplified locally (297 character pairs + 16 word-level rules)

- 📦 **Downloads straight from the official API**
  - Fetches 33-grid `.cube` files, saved to the public `Download/LUMIX_LUT/` folder
  - Runs in the background with a thin progress bar in the top bar, so you can keep browsing

- 🔔 **Update check**
  - Silently checks once a day on launch; a new version only adds an orange dot on the "Me" tab, no popup

---

## 📥 Download & install

Grab the APK from [**Releases**](https://github.com/MangDao/LumixLutSearch/releases/latest)
and allow "install from unknown sources" on your phone.

| File | Size | Notes |
|---|---|---|
| `LumixLutSearch-3.1.0.apk` | 22.4 MB | **Recommended.** Official build, full features, no debug fixtures |

Naming is fixed as `LumixLutSearch-<version>.apk` — just grab the newest one on the Releases page.
This build shares the same debug signing key as everything since v2.5, so it installs over the top without losing data.

**Stable download link** (always points to the latest version, safe to share):

```
https://github.com/MangDao/LumixLutSearch/releases/latest/download/LumixLutSearch-latest.apk
```

> [!NOTE]
> **Android 8.0 or later**, **arm64-v8a only**. The editor needs **OpenGL ES 3.0**
> (if unsupported it shows a message instead of crashing).

---

## 📸 Screenshots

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
  <sub>Actual interface (v3.1.0)</sub>
</p>

<p align="center">
  <img src="docs/screenshots/01-discover.png" width="19%" />
  <img src="docs/screenshots/02-ranking.png" width="19%" />
  <img src="docs/screenshots/03-filter-sheet.png" width="19%" />
  <img src="docs/screenshots/05-search.png" width="19%" />
  <img src="docs/screenshots/08-compare.png" width="19%" />
</p>

---

## 🌏 Languages

**简体中文 / 繁體中文 / English / 日本語**, switchable in-app, effective immediately with no restart.

- **Three entry points**: the "Language" row in Settings (5 options in a 2×3 grid), a shortcut on the "Me" tab, and a language row at the top of the first-run guide
- **Auto-match on first launch**: English / 日本語 use their own language; zh-TW / zh-HK / zh-MO get Traditional Chinese;
  everything else (French, German…) falls back to English — previously these showed Chinese, leaving foreign users stuck on a screen they could not read, with no way to find the language switch
- **Descriptions follow too**: the API returns descriptions in the language passed via the `language` parameter; switching language and opening a detail sheet re-fetches automatically
- **Translation covers 327 strings + 3 arrays × 4 languages**, with all 127 `%1$s` placeholders verified one by one

<table>
<tr>
<td width="33%" valign="top">
<img src="docs/screenshots/09-lang-picker.png" width="100%" /><br/>
<sub><b>Language picker</b> · a custom bottom sheet, not the stock radio list</sub>
</td>
<td width="33%" valign="top">
<img src="docs/screenshots/10-lang-zh-tw.png" width="100%" /><br/>
<sub><b>繁體中文</b> · 影片 / 相片 / 搜尋 / 篩選 (Taiwan wording, not just glyph conversion)</sub>
</td>
<td width="33%" valign="top">
<img src="docs/screenshots/11-lang-ja.png" width="100%" /><br/>
<sub><b>日本語</b> · 動画 / 写真 / クリエイター / フォトスタイル (official Panasonic terms)</sub>
</td>
</tr>
</table>

> [!WARNING]
> **One limitation, stated plainly**: the LUMIX Lab API only returns descriptions in `zh-CN` / `ja` / `en` — there is no `zh-TW`.
> So in the Traditional Chinese slot, LUT names and descriptions are the result of a **local Simplified-to-Traditional conversion**:
> the glyphs are Traditional but the wording may not match Taiwan usage
> (e.g. 「視頻」 instead of 「影片」). The interface strings themselves are hand-written Traditional and are unaffected.

---

## 🎨 Promo assets (free to use)

Feel free to repost these, use them in articles, or as video covers.

**Landscape** (`docs/promo/`, for desktop / web / blogs)

| File | Size |
|---|---|
| `01-封面.png` | 1280×640 (GitHub social preview size) |
| `02-功能总览.png` | 1400×980 |
| `03-发现.png` · `04-排行.png` · `05-筛选.png` · `06-搜索.png` | 1300×820 |
| `07-对比.png` · `08-收藏.png` | 1300×820 |

**Portrait** (`docs/promo-vertical/`, for phone sharing)

| File | Size |
|---|---|
| `竖版-01-封面.png` | 1080×1440 |
| `竖版-02-功能总览.png` | 1080×1660 |
| `竖版-03-发现.png` · `04-排行.png` · `05-筛选.png` · `06-搜索.png` | 1080×1440 |
| `竖版-07-长图.png` | 1080×4560 (one image covering every feature) |
| `竖版-08-对比.png` · `09-收藏.png` | 1080×1440 |

> Portrait assets are all **3:4**, so they display uncropped on WeChat Moments, RED, and QQ Zone.
> The long image is for posting everything at once instead of a nine-grid.

---

## 📖 Changelog

Full notes for this and earlier versions are in [**CHANGELOG.md**](CHANGELOG.md).

<details>
<summary><b>Expand to see the last two versions</b></summary>

### v3.1.0 (2026-12-08) — Multilingual

简体中文 / 繁體中文 / English / 日本語, switchable in-app, effective immediately with no restart.
Language switch latency dropped from 0.5 s to 10–30 ms. Also fixed 4 bugs
(first-run guide never showing, wrong item highlighted in the language picker, broken line breaks in English/Japanese text, hardcoded Chinese in the bottom tab).

### v3.0.0 (2026-12-07) — Favorites, background downloads, update check

Favorites became a "wishlist" so you can save a LUT before downloading it; downloads moved to the background so the UI no longer blocks;
a silent update check on launch that only adds an orange dot on the "Me" tab.

</details>

---

## 🔧 Building

Requires **JDK 17** and **Android SDK (platform 34 / build-tools 34.0.0)**.

```bash
git clone https://github.com/MangDao/LumixLutSearch.git
cd LumixLutSearch

# Point at your SDK (this file is gitignored)
echo "sdk.dir=/path/to/android-sdk" > local.properties

./gradlew assembleDebug
# Output: app/build/outputs/apk/debug/app-debug.apk
```

On Windows use `gradlew.bat`.

**Environment note**: this project **does not depend on androidx** — every screen is built with raw `View` code.
The wrapping container, bottom sheet, and image loader are all hand-written. **The only third-party dependency** is
`ffmpeg-kit-min` (LGPL v3, no external codecs, used only for video transcoding — encoding goes through the system MediaCodec).

For GL filter comparison work, test fixtures live in `fixtures/` at the repo root and are excluded by default:

```bash
./gradlew assembleDebug -PwithFixtures    # only add this flag when you need the fixtures
```

---

## 🧠 Implementation notes

### The server has no search and no sorting — all of it happens locally

Measured against the API:

- **`key` is ignored** — no full-text search
- **`order.key` is ignored** — no sorting support
- The catalog is **210 entries total** (measured 2026-12; `limit=200/500/1000` return the same, pagination goes `0→100`, `100→100`, `200→10`;
  cross-checked against 5 regions × weekly/monthly for 1000 leaderboard entries, with **0 outside the catalog**)
- Plus the 3 entries from the 25th-anniversary feature, the local database holds **213 rows**

So on launch the catalog is mirrored into local SQLite, and every search / filter / sort afterwards runs on a single SQL query.

### Every filter dimension is a real server-side field

`genre_code` (movie/still) · `photo_style` · `country_code` · `download_number`.

**No text inference whatsoever** — an earlier attempt at a "guess the style from weather/tone" layer was
deleted entirely after it misclassified `lut_0060`.

> Incidentally: the server's country codes **are not ISO**. They are actually
> `JA / CH / UK / US / IRL / FR / IND / CAN / AUS / SWE / HUN`.

### Faceted counts

The numbers on filter chips **change live with your current selection**:

```sql
-- Compute style distribution after picking "Still": apply genre, but not style itself
SELECT UPPER(photo_style), COUNT(*) FROM lut
WHERE genre_code = 'still'
GROUP BY 1
```

This is not a nice-to-have — it is essential. Because **the 13 styles are fully mutually exclusive with genre**
(`VLOG` belongs only to video, the other 12 only to still), if you displayed global counts,
a user who picked "Still" and then tapped a `VLOG` still reading "94" would get 0 results and a blank screen.
Now options with a count of 0 that aren't selected **grey out and become untappable**.

### Why Traditional descriptions are converted locally

The API's `language` parameter accepts only `zh-CN` / `ja` / `en` — passing `zh`, `zh_CN`,
`zh-Hans`, `cn`, or `chs` all fall back to English, and `zh-TW` returns no Traditional text either.

Since no Traditional source exists, the display layer runs `ZhTw.java` over it: 297 character mappings
plus 16 word-level rules for ambiguous polyphonic characters (`复杂→複雜` but `复古→復古`).
This applies only to descriptions returned by the API — interface strings are hand-written Traditional and skip the conversion.

---

## 🐛 Bugs fixed during development

All of these are "compiles fine, blows up at runtime" types, all found on real hardware:

| Problem | Root cause |
|---|---|
| NPE the moment you open the Filter tab | `Filter.keyword` defaults to `null`, but the caller used `.isEmpty()` |
| Crash after scrolling: `Failed to find view with ID text1` | Subclassing `ArrayAdapter` and rebuilding with `removeAllViews()` deleted the `text1/text2` it depends on from the view tree → switched to `BaseAdapter` |
| Crash as soon as you type in search suggestions | `Store.suggest` kept **its own hand-written column list**; v1.2 added two columns to `read()` but forgot to sync → out of bounds. Now shares a `COLS` constant |
| Half the screen blank | **`View.getDefaultSize()` returns `specSize` directly under `AT_MOST/EXACTLY`** — a bare `View` with `WRAP_CONTENT` expands to fill all available space |
| Chips overflow the screen when a row fills up | Horizontal `LinearLayout` doesn't wrap → wrote `WrapLayout` |
| First-run guide never shows | The condition used `store.count() == 0`, but the database always holds 3 anniversary entries, so it was never true |
| Wrong item highlighted in the language picker | Slot values were used as array indices; after adding Traditional, `English` highlighted `繁體中文` |

---

<details>
<summary><b>📁 Project structure</b></summary>

```
app/src/main/java/io/github/lumixlut/search/
├── MainActivity.java       Main container (Discover / Ranking / Filter / Me)
├── SearchActivity.java     Search page (live suggestions / history / grouped results)
├── DownloadsActivity.java  My downloads
├── FavoritesActivity.java  My favorites
├── SettingsActivity.java   Settings
├── SongyingActivity.java   25th-anniversary feature (58 entries)
├── Api.java                API wrapper (rate-limit retry, backoff)
├── Syncer.java             Catalog sync
├── Store.java              SQLite: mirror, search, faceted counts, download records
├── Lut.java                Data model
├── Downloader.java         Download + unzip + write to disk
├── ImageLoader.java        Async image loading (memory LRU + optional disk cache)
├── Prefs.java              Settings and search history
├── Lang.java               i18n: slot parsing, Context wrapping, system language detection
├── TextLang.java           Detect whether a string is zh / ja / en
├── ZhTw.java               Simplified → Traditional (no zh-TW in the API, so local)
├── Anniv25.java            25th-anniversary data (with descriptions in 3 languages)
├── Anniv25Ui.java          Anniversary strip and detail
├── Updater.java            Update check (GitHub API, falls back to scraping HTML when rate-limited)
├── Toast2.java             Custom snackbar (interruptible, no queue)
├── Ui.java                 Design tokens and reusable widgets
├── WrapLayout.java         Wrapping container
├── CompareView.java        Swipe comparison widget
├── FilterSheet.java        Bottom-sheet filters
├── LutCardAdapter.java     Card list adapter
├── CreatorAdapter.java     Creator leaderboard adapter
├── DlSql.java              Download records table SQL
├── FavSql.java             Favorites table SQL
├── LutSql.java             Catalog table SQL
├── Shimmer.java            Skeleton shimmer
└── TouchExpand.java        Haptic feedback wrapper
```

The editor lives under `io.github.lumixlut.edit/` and is a separate set of screens.

</details>

---

## 🔌 API

```
BASE  https://lumix-base.jpn.panasonic.com/lutapi/v2/
HEADER lutapp-api-key: 111
```

All POST, no authentication. Four endpoints: `filter` / `detail` / `top` / `download`.
Sample images are public static assets and need no auth:

```
/lut/images/lut/<code>/before.jpg   1080x720
/lut/images/lut/<code>/after.jpg
```

> [!NOTE]
> The server is rate-limited (clears after roughly 20 rapid requests, recovers in about 45 s).
> The code applies 800 ms throttling plus exponential backoff.

---

## ❤️ Credits

- [**LUMIX Lab**](https://lumix-base.jpn.panasonic.com/) — source of all LUT data and official samples
- [**ffmpeg-kit**](https://github.com/arthenica/ffmpeg-kit) — video transcoding (LGPL v3, the only third-party dependency)
- And everyone who starred, filed an issue, or helped test ⭐

### 🤖 AI collaboration

This project was developed with the help of an AI coding assistant. Following the
[LLVM AI tool policy](https://llvm.org/docs/AIToolPolicy.html), any commit where AI materially contributed
carries an `Assisted-by` trailer at the end of the commit message:

```
Assisted-by: DeepSeek:V4-Flash (DeepSeek)
```

**Three deliberate distinctions:**

| | Meaning |
|---|---|
| `Assisted-by` | Which tool helped — the ingredient list |
| `Co-Authored-By` | "I'm part of this team" — a name badge, which AI shouldn't wear |
| `Signed-off-by` | "I vouch for this commit with my key" — always human |

So AI **does not appear in GitHub's contributor list** ([deepseek-ai](https://github.com/deepseek-ai)
is an organization with no dedicated bot account, so it couldn't bind a avatar anyway). Final responsibility
for the code always rests with the committer — every line has been reviewed by a human and tested on real hardware.

> [!NOTE]
> The contributor wall below only reflects real GitHub commit records, so it lists human accounts only.
> AI involvement is recorded in the commit trailers above — run `git log --grep="Assisted-by"` to see it.

### Contributors

Thanks to everyone who tested and reported issues!

<a href="https://github.com/MangDao/LumixLutSearch/graphs/contributors">
  <img src="https://contrib.rocks/image?repo=MangDao/LumixLutSearch" alt="Contributors" />
</a>

---

## 🧾 License

Released under the [MIT License](./LICENSE).

---

## ⭐ Star History

If LUT Search saved you from paging through lists looking for LUTs, consider hitting **Star** in the top right ⭐

<a href="https://www.star-history.com/?repos=MangDao%2FLumixLutSearch&type=date&legend=top-left">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/chart?repos=MangDao/LumixLutSearch&type=date&theme=dark&legend=top-left" />
    <source media="(prefers-color-scheme: light)" srcset="https://api.star-history.com/chart?repos=MangDao/LumixLutSearch&type=date&legend=top-left" />
    <img alt="Star History Chart" src="https://api.star-history.com/chart?repos=MangDao/LumixLutSearch&type=date&legend=top-left" />
  </picture>
</a>

---

## ⚖️ Disclaimer

This project is for personal study. It accesses data through a public API and **does not host, bundle, or redistribute
any LUT files** — all downloads go directly to the official endpoint. It is not affiliated with Panasonic or LUMIX Lab.
「LUMIX」 is a trademark of Panasonic, used here descriptively only.
