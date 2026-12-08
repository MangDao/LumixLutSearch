<!-- markdownlint-disable MD033 MD041 -->

<p align="center">
  <a href="./README.md">简体中文</a> ·
  <a href="./README.zh-TW.md">繁體中文</a> ·
  <a href="./README.en.md">English</a> ·
  <b>日本語</b>
</p>

<div align="center">
  <img src="docs/icon/icon-512.png" width="150" alt="LUT サーチャー" />

# LUT サーチャー

  <p align="center">
    <em>🔍 閲覧 · 絞り込み · ダウンロード — LUMIX Lab コミュニティ LUT</em>
    <br />
    <br />
    <a href="https://github.com/MangDao/LumixLutSearch/releases/latest"><strong>📥 最新版をダウンロード</strong></a>
    ·
    <a href="./CHANGELOG.md">📝 更新履歴</a>
    ·
    <a href="https://github.com/MangDao/LumixLutSearch/issues">💬 不具合報告 / 要望</a>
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

公式アプリには全文検索も · 複数条件の絞り込みも · ランキングもありません
このツールがその穴を埋めます 🎉

</div>

<p align="center">
  <img src="docs/promo/01-封面.png" width="100%" alt="LUT サーチャー" />
</p>

> [!Caution]
> **本プロジェクトは非公式ツールであり、Panasonic とは一切関係ありません。** [GitHub Releases](https://github.com/MangDao/LumixLutSearch/releases) からのみダウンロードしてください。
> データは LUMIX Lab の公開 API から取得しています。本リポジトリは **LUT ファイルを同梱・再配布しません**。ダウンロードはすべて公式エンドポイントへ直接アクセスします。

> [!Tip]
> **インストールすればすぐ使えます — 設定を探す必要はありません**：システム言語が English / 日本語 なら自動的にその言語、
> 繁體中文 なら繁体字、それ以外は英語になります。初回ガイドの上部にも言語選択の行があります。
>
> LUT の適用結果がおかしい、機能を追加してほしい、といった場合は [Issues](https://github.com/MangDao/LumixLutSearch/issues) までお気軽にどうぞ。

---

## ✨ なぜ必要なのか

LUMIX Lab 公式アプリでは LUT を閲覧・ダウンロードできますが、**目的のものを探すのがとても大変**です：

- 🔎 **全文検索がない** — 1 ページずつめくるしかない
- 🎛️ **複数条件で絞り込めない** — 「日本人クリエイターが撮った VLOG 調の風景写真」を探すには、目視で探すしかない
- 🏆 **ランキングが見えない** — ダウンロード数が多い優良 LUT ほど一覧の奥に埋もれている

このツールはそこを埋めます。カタログ全体をローカルにミラーリングするので、検索・絞り込み・並べ替えはすべて 1 本の SQL で完結し、
ミリ秒で結果が出ます。**250 KB 未満のデータベースに、全 210 本の LUT のすべての情報が収まります。**

---

## 🚀 機能一覧

- 🔍 **全文検索 · 結果のグループ化**
  - タイトル・クリエイター・説明文の 3 項目をまとめて検索。入力しながら候補が出ます
  - 結果は「タイトル / クリエイター一致」と「説明文に含まれる」の 2 グループに分かれます — `port` で検索すると前者 1 件・後者 15 件、どちらが目的のものか一目で分かります
  - 検索履歴は長押しで削除可能。人気ワードは実際のダウンロード数上位 12 件

- 🎛️ **複数条件の絞り込み · ファセットカウント**
  - ジャンル × フォトスタイル × 国 × 並び順、4 つの条件を自由に組み合わせ
  - **件数は選択中の条件に応じてリアルタイムに再計算されます**：動画」を選ぶと、13 種類のフォトスタイルのうち VLOG だけが選択可能になり、残りは 0 になってグレーアウトします
  - これをやらないと、写真」を選んだあとに「95」と表示されたままの VLOG をタップして、結果 0 件の真っ白な画面になるだけです

- 🏆 **ダウンロードランキング · ジャンル切替**
  - 公式 API にランキングはないため、実際の `download_number` をそのまま並べています
  - すべて / 動画 / 写真 の 3 種類をいつでも切替可能。上位 3 件はハイライト表示

- ⭐ **ウィッシュリスト · お気に入りとダウンロードの分離**
  - ダウンロード前でもお気に入りに追加できます：「これ良さそう、あとで使うときに落とそう」
  - `favorites` と `downloads` は独立した 2 つのテーブル。お気に入りのみ、または両方、どちらも可能

- 🖼️ **公式サンプル画像のスワイプ比較**
  - 各 LUT には公式の元画像 + 適用後画像のペアがあり、ハンドルをドラッグして違いを確認できます
  - 自分の写真に差し替えて直接試すこともでき、先にダウンロードする必要はありません

- 🎨 **内蔵 LUT エディター**
  - 写真も動画も適用可能：調整 / HSL / カラーグレーディング / トーンカーブ / トリミング / フレーム / 2 つの LUT の重ね掛け
  - **V-Log** 対応（Panasonic の PhotoStyle を自動判別）。動画は LUT 適用 + 速度変更して書き出し可能
  - すべてローカル処理。アップロード不要、アカウント不要

- 🌏 **4 言語のインターフェース**
  - 简体中文 / 繁體中文 / English / 日本語、アプリ内で切替、再起動不要ですぐ反映
  - API に `zh-TW` がないため、繁體中文 の枠では LUT の説明文をローカルで簡体字から繁体字に変換しています（297 組の文字対応 + 16 条の語単位ルール）

- 📦 **公式 API からの直接ダウンロード**
  - 33-grid の `.cube` を取得し、公開フォルダ `Download/LUMIX_LUT/` に保存
  - バックグラウンドで実行。上部に細いプログレスバーが出るので、一覧を眺めながら待てます

- 🔔 **アップデート確認**
  - 起動時に 1 日 1 回静かに確認。新バージョンがあっても「マイページ」にオレンジのドットが付くだけで、ポップアップは出しません

---

## 📥 ダウンロードとインストール

[**Releases**](https://github.com/MangDao/LumixLutSearch/releases/latest) から APK をダウンロードし、
端末で「提供元不明のアプリ」のインストールを許可してください。

| ファイル | サイズ | 説明 |
|---|---|---|
| `LumixLutSearch-3.1.0.apk` | 22.4 MB | **推奨**。公式ビルド、全機能、デバッグ素材なし |

命名規則は `LumixLutSearch-<バージョン>.apk` で固定です。Releases ページで最新のものを取得してください。
このパッケージは v2.5 以降と同じ debug 署名なので、上書きインストールしてもデータは失われません。

**固定ダウンロードリンク**（常に最新版を指すため、共有に便利）：

```
https://github.com/MangDao/LumixLutSearch/releases/latest/download/LumixLutSearch-latest.apk
```

> [!NOTE]
> **Android 8.0 以上**、**arm64-v8a のみ**。エディターには **OpenGL ES 3.0** が必要です
> （非対応の場合はクラッシュせず、メッセージを表示します）。

---

## 📸 スクリーンショット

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
  <sub>実際の画面（v3.1.0）</sub>
</p>

<p align="center">
  <img src="docs/screenshots/01-discover.png" width="19%" />
  <img src="docs/screenshots/02-ranking.png" width="19%" />
  <img src="docs/screenshots/03-filter-sheet.png" width="19%" />
  <img src="docs/screenshots/05-search.png" width="19%" />
  <img src="docs/screenshots/08-compare.png" width="19%" />
</p>

---

## 🌏 多言語対応

**简体中文 / 繁體中文 / English / 日本語**、アプリ内で切替、再起動不要ですぐ反映されます。

- **切替は 3 か所**：設定の「言語」（5 択を 2×3 配置）、「マイページ」のショートカット、初回ガイド上部の横一列
- **初回起動時は自動判別**：English / 日本語 はその言語。zh-TW / zh-HK / zh-MO は繁體中文。
  それ以外（フランス語、ドイツ語など）は英語にフォールバック — 以前はこうした場合に中国語が表示され、外国語ユーザーは中国語の画面で言語切替の入口すら見つけられませんでした
- **説明文も連動**：API は `language` パラメータに応じた言語で説明文を返します。言語を切り替えて詳細を開くと自動で再取得します
- **翻訳は 327 文字列 + 3 つの配列 × 4 言語**、127 個の `%1$s` プレースホルダーを 1 件ずつ検証済み

<table>
<tr>
<td width="33%" valign="top">
<img src="docs/screenshots/09-lang-picker.png" width="100%" /><br/>
<sub><b>言語選択</b> · システム標準のラジオリストではなく自作のボトムシート</sub>
</td>
<td width="33%" valign="top">
<img src="docs/screenshots/10-lang-zh-tw.png" width="100%" /><br/>
<sub><b>繁體中文</b> · 影片 / 相片 / 搜尋 / 篩選（台湾の用語。字形変換だけではない）</sub>
</td>
<td width="33%" valign="top">
<img src="docs/screenshots/11-lang-ja.png" width="100%" /><br/>
<sub><b>日本語</b> · 動画 / 写真 / クリエイター / フォトスタイル（Panasonic 公式用語）</sub>
</td>
</tr>
</table>

> [!WARNING]
> **1 つの制約を明記します**：LUMIX Lab の API が返せる説明文の言語は `zh-CN` / `ja` / `en` の 3 つのみで、`zh-TW` はありません。
> そのため 繁體中文 の枠では、LUT の名前と説明文は**ローカルでの簡体字→繁体字変換**の結果です。字形は繁体字ですが、用語が台湾の慣習と一致しない場合があります
> （例：「視頻」であって「影片」ではない）。インターフェースの文言自体は手書きの繁体字なので、この変換の影響は受けません。

---

## 🎨 プロモーション素材（自由にご利用ください）

転載、記事での使用、動画のサムネイルなどにどうぞ。

**横長**（`docs/promo/`、デスクトップ / Web / ブログ向け）

| ファイル | サイズ |
|---|---|
| `01-封面.png` | 1280×640（GitHub ソーシャルプレビュー用サイズ） |
| `02-功能总览.png` | 1400×980 |
| `03-发现.png` · `04-排行.png` · `05-筛选.png` · `06-搜索.png` | 1300×820 |
| `07-对比.png` · `08-收藏.png` | 1300×820 |

**縦長**（`docs/promo-vertical/`、スマホでの共有向け）

| ファイル | サイズ |
|---|---|
| `竖版-01-封面.png` | 1080×1440 |
| `竖版-02-功能总览.png` | 1080×1660 |
| `竖版-03-发现.png` · `04-排行.png` · `05-筛选.png` · `06-搜索.png` | 1080×1440 |
| `竖版-07-长图.png` | 1080×4560（全機能を 1 枚にまとめた長図） |
| `竖版-08-对比.png` · `09-收藏.png` | 1080×1440 |

> 縦長はすべて **3:4** なので、WeChat モーメンツ・小紅書・QQ 空間で切られずにそのまま表示されます。
> 長図は九分割投稿をせずに一度にまとめて投稿したいときに便利です。

---

## 📖 更新履歴

最新版および過去バージョンの詳細は [**CHANGELOG.md**](CHANGELOG.md) をご覧ください。

<details>
<summary><b>直近 2 バージョンを展開して表示</b></summary>

### v3.1.0（2026-12-08）— 多言語対応

简体中文 / 繁體中文 / English / 日本語、アプリ内で切替、再起動不要ですぐ反映。
切替時の遅延を 0.5 秒から 10〜30ms に短縮しました。あわせて 4 件の不具合を修正
（初回ガイドが表示されない、言語ダイアログの選択項目がずれる、英語・日本語テキストの改行が効かない、下部タブが中国語でハードコード）。

### v3.0.0（2026-12-07）— お気に入り、バックグラウンドダウンロード、更新確認

お気に入りを「ウィッシュリスト」に変更し、ダウンロード前でも保存できるように。ダウンロードはバックグラウンド実行に変わり UI をブロックしません。
起動時に静かに更新確認を行い、新バージョンは「マイページ」のオレンジのドットのみで通知します。

</details>

---

## 🔧 ビルド

**JDK 17** と **Android SDK（platform 34 / build-tools 34.0.0）** が必要です。

```bash
git clone https://github.com/MangDao/LumixLutSearch.git
cd LumixLutSearch

# SDK の場所を指定（このファイルは .gitignore 済み）
echo "sdk.dir=/path/to/android-sdk" > local.properties

./gradlew assembleDebug
# 出力：app/build/outputs/apk/debug/app-debug.apk
```

Windows では `gradlew.bat` を使用してください。

**環境について**：本プロジェクトは **androidx に依存していません**。すべての画面を素の `View` コードで構築しています。
折り返しコンテナ、ボトムシート、画像ローダーはすべて自作です。**唯一のサードパーティ依存**は
`ffmpeg-kit-min`（LGPL v3、外部コーデックなし、動画トランスコード専用。エンコードはシステムの MediaCodec を使用）。

GL フィルターの比較検証を行う場合、テスト素材はリポジトリ直下の `fixtures/` に置かれ、既定ではパッケージに含まれません：

```bash
./gradlew assembleDebug -PwithFixtures    # 素材が必要なときだけこのフラグを追加
```

---

## 🧠 実装上の補足

### サーバーには検索も並べ替えもなく、すべてローカルで処理

API を実測した結果：

- **`key` は無視される** — 全文検索なし
- **`order.key` は無視される** — 並べ替え非対応
- カタログは**全 210 件**（2026-12 実測。`limit=200/500/1000` すべて同じ結果、ページングは `0→100`、`100→100`、`200→10`。
  5 つの region × 週次/月次で計 1000 件のランキングと突き合わせ、**カタログ外は 0 件**）
- 25 周年特集の 3 件を加えると、ローカル DB は **213 件**

そのため起動時にカタログをローカルの SQLite にミラーリングし、以降の検索・絞り込み・並べ替えはすべて 1 本の SQL で実行します。

### 絞り込みの軸はすべてサーバー側の実フィールド

`genre_code`（movie/still）· `photo_style` · `country_code` · `download_number`。

**テキストからの推測は一切ありません** — 以前「天気や色調からスタイルを推測する」レイヤーを試しましたが、
`lut_0060` を誤判定したため丸ごと削除しました。

> ちなみに：サーバーの国コードは **ISO ではありません**。実際は
> `JA / CH / UK / US / IRL / FR / IND / CAN / AUS / SWE / HUN` です。

### ファセットカウント

絞り込み項目の件数は**選択中の条件に応じてリアルタイムに変わります**：

```sql
-- 「写真」を選んだ後にスタイル分布を計算：ジャンルは適用し、スタイル自身は適用しない
SELECT UPPER(photo_style), COUNT(*) FROM lut
WHERE genre_code = 'still'
GROUP BY 1
```

これは飾りではなく必須です。**13 種類のスタイルはジャンルと完全に排他的**だからです
（`VLOG` は動画のみ、残り 12 種類は写真のみ）。グローバルな件数を表示すると、
「写真」を選んだあとに「94」と表示されたままの `VLOG` をタップして、結果 0 件の真っ白な画面になります。
現在は件数 0 かつ未選択の項目は**グレーアウトしてタップできません**。

### 繁体字の説明文をローカル変換している理由

API の `language` パラメータが受け付けるのは `zh-CN` / `ja` / `en` の 3 つのみです。`zh`、`zh_CN`、
`zh-Hans`、`cn`、`chs` はすべて英語にフォールバックし、`zh-TW` を渡しても繁体字は返ってきません。

繁体字の原文が取得できない以上、表示層で `ZhTw.java` による変換を行っています：297 組の文字マッピング
+ 16 条の語単位ルールで多音字の曖昧さに対処（`复杂→複雜` だが `复古→復古`）。
適用範囲は API が返す説明文のみで、インターフェースの文言は手書きの繁体字なので変換を通りません。

---

## 🐛 開発中に潰したバグ

いずれも「コンパイルは通るが実行時に落ちる」タイプで、すべて実機で確認したものです：

| 問題 | 原因 |
|---|---|
| 絞り込みタブを開いた瞬間に NPE | `Filter.keyword` の既定値が `null` なのに、呼び出し側が `.isEmpty()` を書いていた |
| リストをスクロールすると `Failed to find view with ID text1` で落ちる | `ArrayAdapter` を継承し `removeAllViews()` で再構築したため、依存していた `text1/text2` をビュー木から消してしまった → `BaseAdapter` に変更 |
| 検索候補を入力するとすぐ落ちる | `Store.suggest` が**独自のカラム一覧を手書きで持っていた**。v1.2 で `read()` に 2 列追加したが同期し忘れて範囲外アクセス → `COLS` 定数を共有する形に変更 |
| 画面の半分が真っ白 | **`View.getDefaultSize()` は `AT_MOST/EXACTLY` で `specSize` をそのまま返す** — 素の `View` に `WRAP_CONTENT` を指定すると利用可能な領域すべてに広がってしまう |
| chip が 1 行に収まらず画面からはみ出す | 横方向の `LinearLayout` は折り返さない → `WrapLayout` を自作 |
| 初回ガイドが永久に表示されない | 判定条件が `store.count() == 0` だったが、DB には常に 25 周年特集の 3 件があるため成立しない |
| 言語ダイアログの選択項目がずれる | 枠の値を配列の添字として使っていたため、繁體を追加した後 `English` が `繁體中文` をハイライトした |

---

<details>
<summary><b>📁 プロジェクト構成</b></summary>

```
app/src/main/java/io/github/lumixlut/search/
├── MainActivity.java       メインコンテナ（発見 / ランキング / 絞り込み / マイページ）
├── SearchActivity.java     検索画面（リアルタイム候補 / 履歴 / グループ化結果）
├── DownloadsActivity.java  マイダウンロード
├── FavoritesActivity.java  マイお気に入り
├── SettingsActivity.java   設定
├── SongyingActivity.java   25 周年特集（58 件）
├── Api.java                API ラッパー（レート制限リトライ、バックオフ）
├── Syncer.java             カタログ同期
├── Store.java              SQLite：ミラー、検索、ファセットカウント、DL 記録
├── Lut.java                データモデル
├── Downloader.java         ダウンロード + 解凍 + 保存
├── ImageLoader.java        非同期画像読み込み（メモリ LRU + 任意のディスクキャッシュ）
├── Prefs.java              設定と検索履歴
├── Lang.java               多言語：枠の解析、Context ラップ、システム言語判定
├── TextLang.java           文字列が zh / ja / en のどれかを判定
├── ZhTw.java               簡体字 → 繁体字（API に zh-TW がないためローカル変換）
├── Anniv25.java            25 周年特集データ（3 言語の説明文とタイトルを含む）
├── Anniv25Ui.java          特集のストリップと詳細
├── Updater.java            更新確認（GitHub API、制限時は HTML 取得にフォールバック）
├── Toast2.java             自作スナックバー（割り込み可能、キューなし）
├── Ui.java                 デザイントークンと再利用ウィジェット
├── WrapLayout.java         折り返しコンテナ
├── CompareView.java        スワイプ比較ウィジェット
├── FilterSheet.java        ボトムシートの絞り込み
├── LutCardAdapter.java     カード一覧アダプター
├── CreatorAdapter.java     クリエイターランキングアダプター
├── DlSql.java              DL 記録テーブル SQL
├── FavSql.java             お気に入りテーブル SQL
├── LutSql.java             カタログテーブル SQL
├── Shimmer.java            スケルトンシマー
└── TouchExpand.java        触覚フィードバックのラッパー
```

エディターは `io.github.lumixlut.edit/` 以下にあり、別系統の画面群です。

</details>

---

## 🔌 API

```
BASE  https://lumix-base.jpn.panasonic.com/lutapi/v2/
HEADER lutapp-api-key: 111
```

すべて POST、認証なし。`filter` / `detail` / `top` / `download` の 4 エンドポイント。
サンプル画像は公開静的リソースで認証不要です：

```
/lut/images/lut/<code>/before.jpg   1080x720
/lut/images/lut/<code>/after.jpg
```

> [!NOTE]
> サーバーにはレート制限があります（高速リクエスト約 20 回でクリアされ、約 45 秒で回復）。
> コードでは 800ms のスロットリング + 指数バックオフを実装しています。

---

## ❤️ 謝辞

- [**LUMIX Lab**](https://lumix-base.jpn.panasonic.com/) — すべての LUT データと公式サンプル画像の提供元
- [**ffmpeg-kit**](https://github.com/arthenica/ffmpeg-kit) — 動画トランスコード（LGPL v3、唯一のサードパーティ依存）
- そして Star を付けてくださった方、Issue を立ててくださった方、テストに協力してくださった方々 ⭐

### 🤖 AI との協働

本プロジェクトは開発過程で AI コーディングアシスタントを使用しました。[LLVM の AI ツールポリシー](https://llvm.org/docs/AIToolPolicy.html)
に従い、AI が実質的に関与したコミットには、コミットメッセージ末尾に `Assisted-by` トレーラーを付けています：

```
Assisted-by: DeepSeek:V4-Flash (DeepSeek)
```

**3 つの意図的な区別があります：**

| | 意味 |
|---|---|
| `Assisted-by` | どのツールが助力したか — 原材料表示に相当 |
| `Co-Authored-By` | 「私はこのチームの一員だ」— 名札を渡すことに相当し、AI が受け取るべきものではない |
| `Signed-off-by` | 「私は鍵でこのコミットを保証する」— 常に人間のみ |

したがって AI は **GitHub のコントリビューター一覧には入りません**（[deepseek-ai](https://github.com/deepseek-ai)
は組織アカウントで専用 bot を持たないため、そもそもアバターを紐付けられません）。コードの最終責任は
常にコミットした人間にあります — すべての行が人によるレビューと実機テストを経ています。

> [!NOTE]
> 下のコントリビューターのアバター一覧は GitHub の実際のコミット記録のみを反映するため、人間のアカウントだけが並びます。
> AI の関与は上記のコミットトレーラーに記録されており、`git log --grep="Assisted-by"` で確認できます。

### コントリビューター

テストと不具合報告に協力してくださったすべての方に感謝します！

<a href="https://github.com/MangDao/LumixLutSearch/graphs/contributors">
  <img src="https://contrib.rocks/image?repo=MangDao/LumixLutSearch" alt="Contributors" />
</a>

---

## 🧾 ライセンス

本プロジェクトは [MIT License](./LICENSE) で公開されています。

---

## ⭐ Star History

LUT サーチャーが一覧をめぐる時間を節約してくれたなら、右上の **Star** で応援していただけると嬉しいです ⭐

<a href="https://www.star-history.com/?repos=MangDao%2FLumixLutSearch&type=date&legend=top-left">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/chart?repos=MangDao/LumixLutSearch&type=date&theme=dark&legend=top-left" />
    <source media="(prefers-color-scheme: light)" srcset="https://api.star-history.com/chart?repos=MangDao/LumixLutSearch&type=date&legend=top-left" />
    <img alt="Star History Chart" src="https://api.star-history.com/chart?repos=MangDao/LumixLutSearch&type=date&legend=top-left" />
  </picture>
</a>

---

## ⚖️ 免責事項

本プロジェクトは個人学習目的です。公開 API を通じてデータへアクセスし、**LUT ファイルのホスティング・同梱・再配布は一切行いません**。
ダウンロードはすべて公式エンドポイントへ直接アクセスします。Panasonic および LUMIX Lab とは一切関係ありません。
「LUMIX」は Panasonic の商標であり、ここでは説明的にのみ使用しています。
