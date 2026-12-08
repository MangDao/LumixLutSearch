# 宣传图渲染

`render_promo.py` 生成 `docs/promo/`（横版 8 张）和 `docs/promo-vertical/`（竖版 9 张）。

## 为什么有这个脚本

原来那批图是一次性做的，改界面之后就没法重做。这里把版式、配色、文案都固化成代码，
以后界面变了只需要换截图再跑一遍。

配色是从旧图反推的，不是随手选的：

| 用途 | 色值 |
|---|---|
| 背景渐变 | `#0e1116` → `#171b23` |
| 强调色 | `#00c8c8` |
| 正文灰 | `#9fa6af` |

## 怎么用

**准备截图**。放在 `.promo_shots/`（已被 .gitignore 忽略），文件名固定：

```
c_discover.png   发现页
c_rank.png       排行页
c_filter2.png    筛选弹层（已选中一项，展示分面计数）
c_search.png     搜索结果（分组结果）
c_detail.png     LUT 详情（滑动对比）
c_fav.png        我的收藏
```

或用环境变量指到别处：

```bash
PROMO_SHOTS=D:/shots python tools/render_promo.py
```

**截图必须裁掉系统状态栏和底部手势条**，否则会露出运营商、电量、时间。
这台设备（1080×2400）的边界是：

```python
TOP = 138      # 状态栏以下
BOT = 2356     # 手势条以上
Image.open(src).crop((0, TOP, W, BOT))
```

换设备的话先截一张，用 `getpixel` 扫一遍找分界。

**生成**：

```bash
python tools/render_promo.py      # 全部 17 张
python tools/render_promo.py h    # 只横版
python tools/render_promo.py v    # 只竖版
```

依赖只有 Pillow 和微软雅黑（`C:/Windows/Fonts/msyh.ttc`）。

## 改文案

文案在 `PAGES` 列表里，每项一个页面。改完重跑即可 —— 数字（210 枚 / 13 种格调）
也要跟着接口实际数据走，别写死过时的值。
