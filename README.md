# LUT 搜索器 · LumixLutSearch

> 浏览、筛选、下载 [LUMIX Lab](https://lumix-base.jpn.panasonic.com/) 社区 LUT 的 Android 工具。
> 官方 App 没有全文检索、不能多维筛选、看不到榜单 —— 这个工具补上这些。

**非官方项目，与 Panasonic 无任何关联。** 数据来自 LUMIX Lab 公开接口，本仓库不打包、不分发任何 LUT 文件。

<p align="center">
  <img src="docs/promo/01-封面.png" width="100%" alt="LUT 搜索器" />
</p>

<p align="center">
  <a href="https://github.com/MangDao/LumixLutSearch/releases/latest">
    <img src="https://img.shields.io/github/v/release/MangDao/LumixLutSearch?style=flat-square&color=00c8c8" alt="Release" />
  </a>
  <img src="https://img.shields.io/badge/Android-8.0%2B-00c8c8?style=flat-square" alt="Android 8.0+" />
  <img src="https://img.shields.io/badge/deps-ffmpeg--kit%20min%20(LGPL)-00c8c8?style=flat-square" alt="唯一依赖：ffmpeg-kit-min" />
  <img src="https://img.shields.io/badge/license-MIT-00c8c8?style=flat-square" alt="MIT" />
</p>

<p align="center">
  <img src="docs/promo/02-功能总览.png" width="100%" alt="六个核心功能" />
</p>

---

## 更新（v3.1.0，2026-12-08）

**多语言**：简体中文 / 繁體中文 / English / 日本語，App 内切换，立即生效不重启。

- **三个切换入口**：设置页「语言」（五档 2×3）、「我的」页快捷入口（副标题直接显示当前语言）、
  首次引导页顶部一横排
- **首次打开自动匹配**：系统是 English / 日本語 就用对应语言；zh-TW / zh-HK / zh-MO 用繁體中文；
  其余（法语、德语…）回退英文 —— 原来这种情况会显示中文，外国人首开满屏中文找不到切换入口
- **简介也跟着变**：接口按 `language` 参数返回对应语言的 LUT 简介，切语言后打开详情自动补拉
- **切换无延迟**：原来 0.5 秒，现在 10~30ms（去掉了 240ms 淡入动画和分帧填充）
- **翻译覆盖 327 条字符串 + 3 组数组 × 4 套语言**，占位符逐条校验过（127 个 `%1$s`，无遗漏）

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

> **一个限制，写在明处**：LUMIX Lab 接口只提供 `zh-CN` / `ja` / `en` 三种简介语言，没有 `zh-TW`。
> 所以繁體中文档位下，LUT 的名称与简介是**本地简转繁**的结果（297 组字对 + 16 条词级规则），
> 字形是繁体但用词未必是台湾习惯（例如「視頻」而非「影片」）。界面文案本身是手写繁体，不受此影响。

<details>
<summary><b>更早的版本（v3.0.0 及以前）</b></summary>

### v3.0.0（2026-12-07）

收藏变成「愿望清单」、下载不再卡住界面、检查更新。

- **收藏：没下载过的也能收藏**。原来星标只能标已下载的条目，但真实用法往往是
  「这条不错，先记下来，等要用再下」。现在开了一张独立的 `fav` 表，收藏和下载彻底分开。
- **下载：后台跑，不锁界面**。原来点下载会弹一个不可取消的对话框，几秒到十几秒里什么都干不了。
  现在详情弹层立即关闭，顶栏出一条细进度条，可以继续翻列表。
- **提示条：可打断**。系统 Toast 是排队的，连点三次收藏要等前两条播完。换成自绘提示条。
- **25 周年专题也能收藏**。那 3 条原来硬编码在代码里、不在数据库，现在一并写进 `lut` 表。
- **检查更新**。启动时静默查一天一次，发现新版只在「我的」挂个橙点，不弹窗打扰。

### v2.5.1（2026-10-21）

三个「套 LUT 用不了 / 出来不一样」的修复，没有新功能：

- **V-Log 不再由 LUT 的声明自动触发**。`#LUMIXPHOTOSTYLE VLOG` 说明的是这条 LUT 的制作基底，
  不是「每次都得先把画面转成 V-Log」。旧逻辑会因此把整张图压进 log 域，和直通差 38 dB。
- **「我的 LUT」里每条都点不动**。读 `MediaStore.Downloads` 的 content:// 需要权限声明，
  下载完当场能用、app 重启后再点必抛 `SecurityException`。现在另存一份私有副本。
- **LUT 列表被顶出可视区**。原来排在槽信息、浓度条、视频入口后面，打开 LUT 页一条都看不见。

### v2.5（2026-10-21）

把 LUT 从「找 + 下」推进到「用」：**内置 LUT 编辑器**，照片和视频都能套 ——
调整 / HSL / 色调分离 / 色调曲线 / 裁剪 / 相框 / 双 LUT 叠加，新增 **V-Log** 支持，
视频还能套 LUT + 变速导出；详情页右上角可以**挑自己的照片**套当前 LUT 做分屏对比。

</details>

详细说明见 [CHANGELOG.md](CHANGELOG.md)。

---

## 功能

<table>
<tr>
<td width="50%" valign="top">
<img src="docs/promo/03-发现.png" width="100%" />
</td>
<td width="50%" valign="top">
<img src="docs/promo/04-排行.png" width="100%" />
</td>
</tr>
<tr>
<td width="50%" valign="top">
<img src="docs/promo/05-筛选.png" width="100%" />
</td>
<td width="50%" valign="top">
<img src="docs/promo/06-搜索.png" width="100%" />
</td>
</tr>
</table>

### 下载安装

到 [Releases](https://github.com/MangDao/LumixLutSearch/releases/latest) 下载 APK，手机上允许
「安装未知来源应用」即可。**Android 8.0 及以上**，仅 **arm64-v8a**；编辑器需要 **OpenGL ES 3.0**
（不支持时只会提示，不会崩）。

| 文件 | 体积 | 说明 |
|---|---|---|
| `LumixLutSearch-3.1.0.apk` | 22.4 MB | **推荐**。官方构建，功能完整，不含调试素材 |

命名规则固定为 `LumixLutSearch-<版本号>.apk`，到 Releases 页面找最新的那个即可。

这个包和 v2.5 之后的包是同一个 debug 签名，可以覆盖安装、升级不丢数据。

### 界面截图

<p align="center">
  <img src="docs/screenshots/01-discover.png" width="19%" />
  <img src="docs/screenshots/02-ranking.png" width="19%" />
  <img src="docs/screenshots/03-filter-sheet.png" width="19%" />
  <img src="docs/screenshots/05-search.png" width="19%" />
  <img src="docs/screenshots/08-compare.png" width="19%" />
</p>

### 宣传素材（可自由取用）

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

### 功能明细

| 页面 | 内容 |
|---|---|---|
| **发现** | 搜索入口 · 快捷题材 chips · 格调分类宫格（可收起）· 热门推荐两列竖排 · 创作者榜 |
| **排行** | 下载榜，按 全部 / 视频 / 照片 切换，前三名高亮，带缩略图 |
| **筛选** | 底部弹层多选。题材 · 格调 · 国家，**分面计数**，排序 |
| **搜索** | 实时建议 · 搜索历史 · 热门词 · **结果分组**（标题/创作者命中 vs 仅简介命中） |
| **对比** | 官方样张滑动对比（原图 ↔ 套用效果） |
| **下载** | 走官方接口取 33-grid `.cube`，落盘到公共 `下载/LUMIX_LUT/` |
| **我的下载** | 已下载列表，置顶收藏 / 打开 / 分享 / 删除记录 |
| **我的收藏** | 愿望清单，没下载过的也能收藏；已下载的会多一个「✓ 已下载」标记 |
| **编辑器** | 内置 LUT 编辑器：调整 / HSL / 色调分离 / 色调曲线 / 裁剪 / 相框 / 双 LUT 叠加，支持 V-Log 与视频转码导出 |
| **设置** | **语言**（简 / 繁 / 英 / 日 / 跟随系统）· 自动更新频率 · 离线样张缓存 · 触觉反馈 · 外观 |
| **25 周年专栏** | 四个分类 58 条：官方对比图、格调、官网简介、WARM/COOL 拆卡、`.cube`/`.vlt` 下载 |


---

## 构建

需要 **JDK 17** 和 **Android SDK（platform 34 / build-tools 34.0.0）**。

```bash
git clone https://github.com/<你的用户名>/LumixLutSearch.git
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

## 一些实现说明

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

---

## 开发过程中修掉的一些坑

都是「编译通过、运行时才炸」的类型，全部在模拟器上实测发现：

| 问题 | 根因 |
|---|---|
| 一进筛选 Tab 就 NPE | `Filter.keyword` 默认是 `null`，调用处写的是 `.isEmpty()` |
| 列表滚动后崩 `Failed to find view with ID text1` | 继承 `ArrayAdapter` 后 `removeAllViews()` 重建，把它依赖的 `text1/text2` 从视图树里删了 → 改用 `BaseAdapter` |
| 搜建议一打就崩 | `Store.suggest` 有**自己手写的一份列清单**，v1.2 给 `read()` 加了两列却忘了同步 → 越界。改成共用 `COLS` 常量 |
| 半个屏幕空白 | **`View.getDefaultSize()` 在 `AT_MOST/EXACTLY` 下直接返回 `specSize`** —— 裸 `View` 用 `WRAP_CONTENT` 会撑满全部可用空间。分割线因此变成 1048px 高，把带 weight 的 ScrollView 挤成 0 |
| chip 一行放不下就溢出屏幕 | 横向 `LinearLayout` 不会换行 → 自己写了 `WrapLayout` |
| 点首页 chips 闪退 | `tabViews` 按需增长，启动时 size 只有 1，`set(2, null)` 越界 → 加 `dropTab()` |
| 点「收起」后按钮跑出屏幕 | 用重建 Tab 的方式实现折叠，滚动位置被重置 → 改成原地切可见性 |

---

## 项目结构

```
app/src/main/java/io/github/lumixlut/search/
├── MainActivity.java       主容器（发现 / 排行 / 筛选 / 我的）
├── SearchActivity.java     搜索页（实时建议 / 历史 / 分组结果）
├── DownloadsActivity.java  我的下载
├── SettingsActivity.java   设置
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
├── FavoritesActivity.java  我的收藏
├── SongyingActivity.java   25 周年专栏（58 条）
├── DlSql.java              下载记录表 SQL
├── FavSql.java             收藏表 SQL
├── LutSql.java             目录表 SQL
├── Shimmer.java            骨架屏微光
└── TouchExpand.java        触感反馈封装
```

---

## 接口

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

> 服务端有限流（约 20 次快速请求后清空，约 45 秒恢复），代码里做了
> 800ms 节流 + 指数退避。

---

## 许可

[MIT](LICENSE)

## 免责

本项目为个人学习用途，通过公开接口访问数据，**不托管、不打包、不分发任何 LUT 文件**，
所有下载均直连官方接口。与 Panasonic 及 LUMIX Lab 无任何关联。
「LUMIX」为 Panasonic 的商标，此处仅作描述性使用。
