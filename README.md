<!-- markdownlint-disable MD033 MD041 -->

<p align="center">
  <b>简体中文</b> ·
  <a href="./README.zh-TW.md">繁體中文</a> ·
  <a href="./README.en.md">English</a> ·
  <a href="./README.ja.md">日本語</a>
</p>

<div align="center">
  <img src="docs/icon/icon-512.png" width="150" alt="LUT 搜索器" />

# LUT 搜索器

  <p align="center">
    <em>🔍 浏览 · 筛选 · 下载 LUMIX Lab 社区 LUT</em>
    <br />
    <br />
    <a href="https://github.com/MangDao/LumixLutSearch/releases/latest"><strong>📥 下载最新版</strong></a>
    ·
    <a href="./CHANGELOG.md">📝 更新日志</a>
    ·
    <a href="https://github.com/MangDao/LumixLutSearch/issues">💬 反馈 Bug / 提建议</a>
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

官方 App 没有全文检索 · 不能多维筛选 · 看不到榜单
这个工具补上这些 🎉

</div>

<p align="center">
  <img src="docs/promo/01-封面.png" width="100%" alt="LUT 搜索器" />
</p>

> [!Caution]
> **本项目为非官方工具，与 Panasonic 无任何关联。** 请仅从 [GitHub Releases](https://github.com/MangDao/LumixLutSearch/releases) 下载。
> 数据来自 LUMIX Lab 公开接口，本仓库**不打包、不分发任何 LUT 文件**，所有下载均直连官方接口。

> [!Tip]
> **装了就能用，不需要找设置**：系统语言是 English / 日本語 就自动用对应语言，
> 是繁體中文就用繁體，其余语言回退英文。首次引导页顶部还有一排语言选择。
>
> 遇到套 LUT 效果不对、或者想加功能，欢迎去 [Issues](https://github.com/MangDao/LumixLutSearch/issues) 说一声。

---

## ✨ 为什么需要它

LUMIX Lab 官方 App 能看 LUT、能下载，但**找起来很费劲**：

- 🔎 **没有全文检索** —— 只能一页页翻
- 🎛️ **不能多维筛选** —— 想找「日本创作者拍的、VLOG 格调的风景片」只能靠眼睛
- 🏆 **看不到榜单** —— 下载量最高的那批好 LUT 沉在列表深处

这个工具把这些补上：本地镜像整个目录，检索、筛选、排序都在一条 SQL 上跑，
毫秒级出结果。**不到 250 KB 的数据库，装下全部 210 枚 LUT 的全部信息。**

---

## 🚀 功能一览

- 🔍 **全文检索 · 结果分组**
  - 标题、创作者、简介三个字段一起搜，边打边出建议
  - 结果分成「标题 / 创作者命中」和「简介中出现」两组 —— 搜 `port` 时前者 1 条、后者 15 条，一眼分清哪个才是你要的
  - 搜索历史可长按删除，热门词按真实下载量取前 12

- 🎛️ **多维筛选 · 分面计数**
  - 题材 × 格调 × 国家 × 排序，四组条件任意组合
  - **计数是跟着已选条件实时算的**：选中「视频」后，13 个格调里只有 VLOG 还能选，其余当场变 0 并置灰
  - 不这么算的话，选完照片再点还写着 95 的 VLOG，只会得到一片空白

- 🏆 **下载榜 · 题材切换**
  - 官方不给榜单，这里用真实 `download_number` 自己排
  - 全部 / 视频 / 照片三个口径随时切换，前三名高亮

- ⭐ **愿望清单 · 收藏与下载分离**
  - 没下载过的也能先收藏：「这条不错，先记下来，等要用再下」
  - `favorites` 与 `downloads` 两张独立表，一个 LUT 可以只收藏、也可以既收藏又下载

- 🖼️ **官方样张滑动对比**
  - 每条 LUT 都有官方提供的原图 + 效果图，拖动把手看差别
  - 可以换成自己的照片直接试，不用先下载

- 🎨 **内置 LUT 编辑器**
  - 照片和视频都能套：调整 / HSL / 色调分离 / 色调曲线 / 裁剪 / 相框 / 双 LUT 叠加
  - 支持 **V-Log**（自动识别松下 PhotoStyle），视频可套 LUT + 变速导出
  - 全程本地处理，不上传、不需要账号

- 🌏 **四语言界面**
  - 简体中文 / 繁體中文 / English / 日本語，App 内切换，立即生效不重启
  - 接口没有 `zh-TW`，繁體档位下 LUT 简介在本地做简转繁（297 组字对 + 16 条词级规则）

- 📦 **下载直连官方接口**
  - 取 33-grid `.cube`，落盘到公共 `下载/LUMIX_LUT/`
  - 后台跑，顶栏出细进度条，可以继续翻列表看别的

- 🔔 **检查更新**
  - 启动时静默查一天一次，发现新版只在「我的」挂个橙点，不弹窗打扰

---

## 📥 下载安装

到 [**Releases**](https://github.com/MangDao/LumixLutSearch/releases/latest) 下载 APK，
手机上允许「安装未知来源应用」即可。

| 文件 | 体积 | 说明 |
|---|---|---|
| `LumixLutSearch-3.1.0.apk` | 22.4 MB | **推荐**。官方构建，功能完整，不含调试素材 |

命名规则固定为 `LumixLutSearch-<版本号>.apk`，到 Releases 页面找最新的那个即可。
这个包和 v2.5 之后的包是同一个 debug 签名，可以覆盖安装、升级不丢数据。

**固定下载链接**（永远指向最新版，可直接分享）：

```
https://github.com/MangDao/LumixLutSearch/releases/latest/download/LumixLutSearch-latest.apk
```

> [!NOTE]
> **Android 8.0 及以上**，仅 **arm64-v8a**。编辑器需要 **OpenGL ES 3.0**
> （不支持时只会提示，不会崩）。

---

## 📸 界面预览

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
  <sub>真实界面（v3.1.0）</sub>
</p>

<p align="center">
  <img src="docs/screenshots/01-discover.png" width="19%" />
  <img src="docs/screenshots/02-ranking.png" width="19%" />
  <img src="docs/screenshots/03-filter-sheet.png" width="19%" />
  <img src="docs/screenshots/05-search.png" width="19%" />
  <img src="docs/screenshots/08-compare.png" width="19%" />
</p>

---

## 🌏 多语言

**简体中文 / 繁體中文 / English / 日本語**，App 内切换，立即生效不重启。

- **三个切换入口**：设置页「语言」（五档 2×3）、「我的」页快捷入口、首次引导页顶部一横排
- **首次打开自动匹配**：English / 日本語 用对应语言；zh-TW / zh-HK / zh-MO 用繁體中文；
  其余（法语、德语…）回退英文 —— 原来这种情况会显示中文，外国人首开满屏中文找不到切换入口
- **简介也跟着变**：接口按 `language` 参数返回对应语言的简介，切语言后打开详情自动补拉
- **翻译覆盖 327 条字符串 + 3 组数组 × 4 套语言**，127 个 `%1$s` 占位符逐条校验过

<table>
<tr>
<td width="33%" valign="top">
<img src="docs/screenshots/09-lang-picker.png" width="100%" /><br/>
<sub><b>语言选择</b> · 自绘底部弹层，不是系统原生单选列表</sub>
</td>
<td width="33%" valign="top">
<img src="docs/screenshots/10-lang-zh-tw.png" width="100%" /><br/>
<sub><b>繁體中文</b> · 影片 / 相片 / 搜尋 / 篩選（台湾用词，非字形直转）</sub>
</td>
<td width="33%" valign="top">
<img src="docs/screenshots/11-lang-ja.png" width="100%" /><br/>
<sub><b>日本語</b> · 動画 / 写真 / クリエイター / フォトスタイル（松下官方术语）</sub>
</td>
</tr>
</table>

> [!WARNING]
> **一个限制，写在明处**：LUMIX Lab 接口只提供 `zh-CN` / `ja` / `en` 三种简介语言，没有 `zh-TW`。
> 所以繁體中文档位下，LUT 的名称与简介是**本地简转繁**的结果，字形是繁体但用词未必是台湾习惯
> （例如「視頻」而非「影片」）。界面文案本身是手写繁体，不受此影响。

---

## 🎨 宣传素材（可自由取用）

欢迎拿去转发、写文章、做视频封面。

**横版**（`docs/promo/`，适合桌面 / 网页 / 博客）

| 文件 | 尺寸 |
|---|---|
| `01-封面.png` | 1280×640（GitHub 社交预览尺寸） |
| `02-功能总览.png` | 1400×980 |
| `03-发现.png` · `04-排行.png` · `05-筛选.png` · `06-搜索.png` | 1300×820 |
| `07-对比.png` · `08-收藏.png` | 1300×820 |

**竖版**（`docs/promo-vertical/`，适合手机分享）

| 文件 | 尺寸 |
|---|---|
| `竖版-01-封面.png` | 1080×1440 |
| `竖版-02-功能总览.png` | 1080×1660 |
| `竖版-03-发现.png` · `04-排行.png` · `05-筛选.png` · `06-搜索.png` | 1080×1440 |
| `竖版-07-长图.png` | 1080×4560（一张图讲完全部功能） |
| `竖版-08-对比.png` · `09-收藏.png` | 1080×1440 |

> 竖版统一 **3:4**，朋友圈、小红书、QQ 空间都能整张显示，不会被裁。
> 长图适合一次发完，不用发九宫格。

---

## 📖 更新记录

最新版本与更早版本的详细说明见 [**CHANGELOG.md**](CHANGELOG.md)。

<details>
<summary><b>展开查看最近两个版本</b></summary>

### v3.1.0（2026-12-08）— 多语言

简体中文 / 繁體中文 / English / 日本語，App 内切换，立即生效不重启。
切换延迟从 0.5 秒降到 10~30ms。顺带修掉 4 个 bug
（首次引导页永远不弹、语言弹窗选中项错位、英日文本换行失效、tab 硬编码中文）。

### v3.0.0（2026-12-07）— 收藏、后台下载、检查更新

收藏变成「愿望清单」，没下载过的也能先记下来；下载改后台跑不再锁界面；
启动时静默查更新，新版本只在「我的」挂个橙点。

</details>

---

## 🔧 构建

需要 **JDK 17** 和 **Android SDK（platform 34 / build-tools 34.0.0）**。

```bash
git clone https://github.com/MangDao/LumixLutSearch.git
cd LumixLutSearch

# 指向你的 SDK（这个文件已被 .gitignore 忽略）
echo "sdk.dir=/path/to/android-sdk" > local.properties

./gradlew assembleDebug
# 产物：app/build/outputs/apk/debug/app-debug.apk
```

Windows 下用 `gradlew.bat`。

**环境说明**：本项目**不依赖 androidx**，全部界面用原生 `View` 代码构建 ——
自动换行容器、底部弹层、图片加载器都是手写的。**唯一的第三方依赖**是
`ffmpeg-kit-min`（LGPL v3，不带外部编解码器，只用于视频转码，编码走系统 MediaCodec）。

做 GL 滤镜对拍时，测试素材放在仓库根 `fixtures/`，默认不进包：

```bash
./gradlew assembleDebug -PwithFixtures    # 需要素材时才加这个开关
```

---

## 🧠 一些实现说明

### 服务端没有检索、没有排序，全部在本地做

实测该接口：

- **忽略 `key`** —— 没有全文检索
- **忽略 `order.key`** —— 不支持排序
- 目录**全量 210 条**（2026-12 实测；`limit=200/500/1000` 返回一致，分页 `0→100`、`100→100`、`200→10`；
  用 5 个 region × 周/月共 1000 条榜单交叉验证，**0 条在目录之外**）
- 加上 25 周年专题的 3 条，本机库里是 **213 条**

所以启动时把目录镜像到本地 SQLite，之后所有检索/筛选/排序都跑在一条 SQL 上。

### 筛选维度全部是服务端真实字段

`genre_code`（movie/still）· `photo_style` · `country_code` · `download_number`。

**没有任何文本推断** —— 早先试过一个「按天气/色调猜格调」的推断层，
因为把 `lut_0060` 判错就整个删掉了。

> 顺带一提：服务端的国家代码**不是 ISO**，实际是
> `JA / CH / UK / US / IRL / FR / IND / CAN / AUS / SWE / HUN`。

### 分面计数（faceted counts）

筛选项上的条数是**跟着已选条件实时变的**：

```sql
-- 选「照片」后算格调分布：应用题材，但不应用格调自己
SELECT UPPER(photo_style), COUNT(*) FROM lut
WHERE genre_code = 'still'
GROUP BY 1
```

这不是锦上添花 —— 是必需品。因为**13 个格调与题材完全互斥**
（`VLOG` 只属于视频，其余 12 个只属于照片），若显示全局条数，
用户选完「照片」再点还写着「94」的 `VLOG`，就会得到 0 结果、一片空白。
现在计数为 0 且未选中的选项**直接置灰点不动**。

### 繁体简介为什么是本地转的

接口的 `language` 参数只认 `zh-CN` / `ja` / `en` 三个值 —— 传 `zh`、`zh_CN`、
`zh-Hans`、`cn`、`chs` 全部回退英文，传 `zh-TW` 也没有繁体返回值。

既然拿不到繁体原文，就在显示层用 `ZhTw.java` 转一遍：297 组单字映射
+ 16 条词级规则处理多音歧义字（`复杂→複雜` 但 `复古→復古`）。
作用范围只有接口返回的简介，界面文案是手写繁体，不经过这个转换。

---

## 🐛 开发过程中修掉的一些坑

都是「编译通过、运行时才炸」的类型，全部在真机上实测发现：

| 问题 | 根因 |
|---|---|
| 一进筛选 Tab 就 NPE | `Filter.keyword` 默认是 `null`，调用处写的是 `.isEmpty()` |
| 列表滚动后崩 `Failed to find view with ID text1` | 继承 `ArrayAdapter` 后 `removeAllViews()` 重建，把它依赖的 `text1/text2` 从视图树里删了 → 改用 `BaseAdapter` |
| 搜建议一打就崩 | `Store.suggest` 有**自己手写的一份列清单**，v1.2 给 `read()` 加了两列却忘了同步 → 越界。改成共用 `COLS` 常量 |
| 半个屏幕空白 | **`View.getDefaultSize()` 在 `AT_MOST/EXACTLY` 下直接返回 `specSize`** —— 裸 `View` 用 `WRAP_CONTENT` 会撑满全部可用空间 |
| chip 一行放不下就溢出屏幕 | 横向 `LinearLayout` 不会换行 → 自己写了 `WrapLayout` |
| 首次引导页永远不弹 | 判断条件用 `store.count() == 0`，但库里恒有 3 条 25 周年专题，永远不成立 |
| 语言弹窗选中项错位 | 档位值被当数组下标用，加入繁體后 `English` 会高亮到 `繁體中文` |

---

<details>
<summary><b>📁 项目结构</b></summary>

```
app/src/main/java/io/github/lumixlut/search/
├── MainActivity.java       主容器（发现 / 排行 / 筛选 / 我的）
├── SearchActivity.java     搜索页（实时建议 / 历史 / 分组结果）
├── DownloadsActivity.java  我的下载
├── FavoritesActivity.java  我的收藏
├── SettingsActivity.java   设置
├── SongyingActivity.java   25 周年专栏（58 条）
├── Api.java                接口封装（限流重试、退避）
├── Syncer.java             目录同步
├── Store.java              SQLite：镜像、检索、分面计数、下载记录
├── Lut.java                数据模型
├── Downloader.java         下载 + 解压 + 落盘
├── ImageLoader.java        异步图片加载（内存 LRU + 可选磁盘缓存）
├── Prefs.java              设置与搜索历史
├── Lang.java               多语言：档位解析、Context 包装、系统语言识别
├── TextLang.java           判断一段文字属于 zh / ja / en
├── ZhTw.java               简体 → 繁体（接口没有 zh-TW，本地转换）
├── Anniv25.java            25 周年专题数据（含三语简介与标题）
├── Anniv25Ui.java          专题页条带与详情
├── Updater.java            检查更新（GitHub API，限流时降级抓 HTML）
├── Toast2.java             自绘提示条（可打断，不排队）
├── Ui.java                 设计令牌与复用控件
├── WrapLayout.java         自动换行容器
├── CompareView.java        滑动对比控件
├── FilterSheet.java        底部弹层筛选
├── LutCardAdapter.java     卡片列表适配器
├── CreatorAdapter.java     创作者榜适配器
├── DlSql.java              下载记录表 SQL
├── FavSql.java             收藏表 SQL
├── LutSql.java             目录表 SQL
├── Shimmer.java            骨架屏微光
└── TouchExpand.java        触感反馈封装
```

编辑器在 `io.github.lumixlut.edit/` 下，是另一套界面。

</details>

---

## 🔌 接口

```
BASE  https://lumix-base.jpn.panasonic.com/lutapi/v2/
HEADER lutapp-api-key: 111
```

全部 POST，无鉴权。含 `filter` / `detail` / `top` / `download` 四个端点。
样张是公开静态资源，不需要鉴权：

```
/lut/images/lut/<code>/before.jpg   1080x720
/lut/images/lut/<code>/after.jpg
```

> [!NOTE]
> 服务端有限流（约 20 次快速请求后清空，约 45 秒恢复），代码里做了
> 800ms 节流 + 指数退避。

---

## ❤️ 致谢

- [**LUMIX Lab**](https://lumix-base.jpn.panasonic.com/) — 全部 LUT 数据与官方样张的来源
- [**ffmpeg-kit**](https://github.com/arthenica/ffmpeg-kit) — 视频转码（LGPL v3，唯一第三方依赖）
- 以及每一位点 Star、提 Issue、帮忙测试的朋友 ⭐

### 🤖 AI 协作

这个项目在开发过程中使用了 AI 编程助手。按 [LLVM 的 AI 工具政策](https://llvm.org/docs/AIToolPolicy.html)
的建议，凡是 AI 实质参与编写的提交，都在 commit message 末尾加 `Assisted-by` trailer 标明：

```
Assisted-by: DeepSeek:V4-Flash (DeepSeek)
```

**这里有三个刻意的区分：**

| | 含义 |
|---|---|
| `Assisted-by` | 什么工具帮了忙 —— 相当于配料表 |
| `Co-Authored-By` | 「我是这个团队的一员」—— 相当于给人发名牌，AI 不该拿 |
| `Signed-off-by` | 「我用密钥为这次提交担保」—— 永远只属于人 |

所以 AI **不进入 GitHub 的贡献者列表**（[deepseek-ai](https://github.com/deepseek-ai)
是官方组织，没有专用 bot 账号，本来也绑不上头像），代码的最终责任
始终由提交者承担 —— 每一行都经过人工审阅和真机实测。

> [!NOTE]
> 下面那张贡献者头像墙只认 GitHub 的真实 commit 记录，所以只有人类账号。
> AI 的参与记录在上面的 commit trailer 里，用 `git log --grep="Assisted-by"` 可以看到。

### 贡献者

感谢所有参与测试与反馈问题的朋友们！

<a href="https://github.com/MangDao/LumixLutSearch/graphs/contributors">
  <img src="https://contrib.rocks/image?repo=MangDao/LumixLutSearch" alt="Contributors" />
</a>

---

## 🧾 开源协议

本项目基于 [MIT License](./LICENSE) 开源。

---

## ⭐ Star History

如果 LUT 搜索器帮你省下了翻列表找 LUT 的时间，不妨点个右上角的 **Star** 支持一下 ⭐

<a href="https://www.star-history.com/?repos=MangDao%2FLumixLutSearch&type=date&legend=top-left">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/chart?repos=MangDao/LumixLutSearch&type=date&theme=dark&legend=top-left" />
    <source media="(prefers-color-scheme: light)" srcset="https://api.star-history.com/chart?repos=MangDao/LumixLutSearch&type=date&legend=top-left" />
    <img alt="Star History Chart" src="https://api.star-history.com/chart?repos=MangDao/LumixLutSearch&type=date&legend=top-left" />
  </picture>
</a>

---

## ⚖️ 免责声明

本项目为个人学习用途，通过公开接口访问数据，**不托管、不打包、不分发任何 LUT 文件**，
所有下载均直连官方接口。与 Panasonic 及 LUMIX Lab 无任何关联。
「LUMIX」为 Panasonic 的商标，此处仅作描述性使用。
