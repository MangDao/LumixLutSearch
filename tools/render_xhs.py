#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
小红书图文生成器（1080x1440，3:4）

白底 + 大字，符合小红书信息流的阅读习惯：
  第 1 页是封面，要在缩略图里就能读清标题
  每页只讲一件事，大标题 + 一句解释 + 手机截图

用法：
  PROMO_SHOTS=/path/to/shots python tools/render_xhs.py
"""
import os
import sys
from PIL import Image, ImageDraw, ImageFont, ImageFilter

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SHOTS = os.environ.get("PROMO_SHOTS") or os.path.join(ROOT, ".promo_shots")
OUT = os.path.join(ROOT, "docs", "xiaohongshu")

W, H = 1080, 1440

# 配色：白底为主，青色做强调
WHITE = (255, 255, 255)
INK = (26, 26, 26)
GRAY = (107, 114, 128)
LIGHT = (243, 244, 246)
ACCENT = (0, 200, 200)
ACCENT_DARK = (0, 150, 150)

FONT_DIR = "C:/Windows/Fonts"


def font(size, bold=False):
    name = "msyhbd.ttc" if bold else "msyh.ttc"
    try:
        return ImageFont.truetype(os.path.join(FONT_DIR, name), size)
    except Exception:
        return ImageFont.truetype(os.path.join(FONT_DIR, "simhei.ttf"), size)


NO_LINE_START = "，。！？、；：」』）】…—·"   # 避头：不能出现在行首


def wrap(d, s, f, max_w):
    """按宽度折行。中文标点做避头处理，避免行首出现逗号句号。"""
    lines, cur = [], ""
    for ch in s:
        if ch == "\n":
            lines.append(cur)
            cur = ""
            continue
        trial = cur + ch
        if d.textlength(trial, font=f) > max_w and cur:
            # 标点不能放行首：把上一行最后一个字挪下来陪着它
            if ch in NO_LINE_START and len(cur) > 1:
                lines.append(cur[:-1])
                cur = cur[-1] + ch
            else:
                lines.append(cur)
                cur = ch
        else:
            cur = trial
    if cur:
        lines.append(cur)
    return lines


def rounded(im, r):
    mask = Image.new("L", im.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, im.size[0] - 1, im.size[1] - 1],
                                           radius=r, fill=255)
    out = im.convert("RGBA")
    out.putalpha(mask)
    return out


def phone(shot, width, radius=24, border=0):
    """截图套成手机样式，白底用细边框而不是深色外框。"""
    im = Image.open(os.path.join(SHOTS, shot)).convert("RGB")
    sw, sh = im.size
    bh = int(sh * width / sw)
    body = im.resize((width, bh), Image.LANCZOS)
    if border:
        canvas = Image.new("RGBA", (width + border * 2, bh + border * 2), (0, 0, 0, 0))
        d = ImageDraw.Draw(canvas)
        d.rounded_rectangle([0, 0, canvas.size[0] - 1, canvas.size[1] - 1],
                            radius=radius + border, fill=(226, 228, 232, 255))
        canvas.paste(rounded(body, radius), (border, border),
                     rounded(body, radius))
        return canvas
    return rounded(body, radius)


def shadow_paste(canvas, obj, xy, blur=26, alpha=52):
    x, y = xy
    sh = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(sh)
    d.rounded_rectangle([x - 4, y + 10, x + obj.size[0] + 4, y + obj.size[1] + 14],
                        radius=36, fill=(0, 0, 0, alpha))
    sh = sh.filter(ImageFilter.GaussianBlur(blur))
    canvas.alpha_composite(sh)
    canvas.alpha_composite(obj, (x, y))


def base():
    im = Image.new("RGBA", (W, H), WHITE)
    d = ImageDraw.Draw(im)
    return im, d


def footer(d, idx, total=9):
    """底部页码 + 水印，弱化到不抢戏。"""
    d.text((72, H - 66), "LUT 搜索器 · 免费开源", font=font(22), fill=(190, 194, 200))
    d.text((W - 72, H - 66), f"{idx}/{total}", font=font(22), fill=(190, 194, 200),
           anchor="ra")


def cover(out):
    """封面：大标题 + 副标题 + 手机，标题要在缩略图里也能读。"""
    im, d = base()

    # 顶部小标签
    tag = "松下相机用户看过来"
    tw = d.textlength(tag, font=font(26))
    d.rounded_rectangle([72, 96, 72 + tw + 44, 152], radius=28, fill=(232, 250, 250))
    d.text((94, 110), tag, font=font(26), fill=ACCENT_DARK)

    # 主标题
    d.text((72, 190), "找 LUT", font=font(104, True), fill=INK)
    d.text((72, 316), "终于不用", font=font(104, True), fill=INK)
    d.text((72, 442), "一页页翻了", font=font(104, True), fill=INK)

    # 强调条
    d.rounded_rectangle([72, 574, 232, 588], radius=7, fill=ACCENT)

    # 副标题
    d.text((72, 620), "210 款社区 LUT", font=font(44, True), fill=INK)
    d.text((72, 682), "能搜 · 能筛 · 能对比 · 能直接套", font=font(30), fill=GRAY)

    # 手机：放在标题右侧空白区，完整露出不被裁
    ph = phone("c_discover.png", 430, radius=28, border=6)
    shadow_paste(im, ph, (600, 700), blur=26, alpha=40)

    d = ImageDraw.Draw(im)
    footer(d, 1)

    im.convert("RGB").save(out, "PNG", optimize=True)
    print("  ✓", os.path.basename(out))


def page(out, idx, kicker, title_lines, sub, shot, shot_w=410,
         shot_xy=(600, 620), note=None):
    """通用内页：小标签 + 大标题 + 一句解释 + 手机截图（右下）。

    所有元素都要留安全边距 —— 截图右下角不能超出画布底边 1440。
    """
    im, d = base()

    if kicker:
        kw = d.textlength(kicker, font=font(26))
        d.rounded_rectangle([72, 96, 72 + kw + 44, 152], radius=28, fill=(232, 250, 250))
        d.text((94, 110), kicker, font=font(26), fill=ACCENT_DARK)

    y = 210
    f_title = font(74, True)
    for line in title_lines:
        d.text((72, y), line, font=f_title, fill=INK)
        y += 104

    # 强调条
    d.rounded_rectangle([72, y + 10, 200, y + 22], radius=6, fill=ACCENT)

    # 解释
    y += 62
    for ln in wrap(d, sub, font(27), 480):
        d.text((72, y), ln, font=font(27), fill=GRAY)
        y += 42

    # 左下方的补充说明卡，填掉空白
    if note:
        ny = max(y + 40, 560)
        lines_n = note["lines"]
        bh = 92 + len(lines_n) * 46
        d.rounded_rectangle([72, ny, 540, ny + bh], radius=18, fill=LIGHT)
        d.text((104, ny + 30), note["title"], font=font(24, True), fill=ACCENT_DARK)
        ly = ny + 70
        for ln in lines_n:
            d.text((104, ly), ln, font=font(24), fill=INK)
            ly += 46

    if shot:
        ph = phone(shot, shot_w, radius=28, border=6)
        # 保证不超出底边：底部留 90px 给页脚
        x, wy = shot_xy
        max_y = H - 90 - ph.size[1]
        yy = min(wy, max_y)
        shadow_paste(im, ph, (x, yy), blur=26, alpha=40)

    d = ImageDraw.Draw(im)
    footer(d, idx)

    im.convert("RGB").save(out, "PNG", optimize=True)
    print("  ✓", os.path.basename(out))


def build_all():
    os.makedirs(OUT, exist_ok=True)
    print("小红书九图：")
    n = lambda i: os.path.join(OUT, f"{i:02d}-{['封面','痛点','搜索','筛选','排行','对比','多语言','下载','结尾'][i-1]}.png")

    # 1 封面
    cover(n(1))

    # 2 痛点：官方 App 的三个问题
    im, d = base()
    tw = d.textlength("你是不是也这样", font=font(26))
    d.rounded_rectangle([72, 96, 72 + tw + 44, 152], radius=28, fill=(255, 240, 240))
    d.text((94, 110), "你是不是也这样", font=font(26), fill=(214, 90, 90))

    d.text((72, 200), "210 款 LUT", font=font(68, True), fill=INK)
    d.text((72, 320), "翻到第几十页", font=font(68, True), fill=INK)
    d.text((72, 440), "还是没找到想要的", font=font(68, True), fill=INK)

    items = [
        ("❌", "不能搜", "只能一页页往下划，不知道想要的在哪"),
        ("❌", "不能筛", "想找「日本创作者拍的 VLOG 风景片」只能靠眼睛"),
        ("❌", "没榜单", "下载量最高的那批好 LUT，全沉在列表深处"),
    ]
    y = 600
    for mark, title, desc in items:
        d.rounded_rectangle([72, y, 1008, y + 162], radius=20, fill=LIGHT)
        d.text((108, y + 32), title, font=font(38, True), fill=INK)
        for ln in wrap(d, desc, font(28), 800):
            d.text((108, y + 94), ln, font=font(28), fill=GRAY)
        y += 190

    d.text((72, 1200), "所以我做了个工具", font=font(40, True), fill=ACCENT_DARK)
    footer(d, 2)
    im.convert("RGB").save(n(2), "PNG", optimize=True)
    print("  ✓", os.path.basename(n(2)))

    # 3 搜索
    page(n(3), 3, "功能一", ["全文搜索", "还能分组"],
         "标题、创作者、简介一起搜。搜 port 时，标题命中 1 条、简介命中 15 条 —— 一眼看出哪个才是你要的。",
         "c_search.png", shot_w=410, shot_xy=(598, 640),
         note={"title": "能搜什么",
               "lines": ["标题 · 创作者 · 简介", "支持实时建议与搜索历史", "热门词按真实下载量排"]})

    # 4 筛选
    page(n(4), 4, "功能二", ["13 种格调", "随你组合"],
         "题材、格调、国家，三个维度随便叠。筛完的列表直接按你关心的方式排好，一眼看到关键的几项。",
         "c_filter.png", shot_w=410, shot_xy=(598, 640),
         note={"title": "筛选能组合什么",
               "lines": ["题材：视频 / 照片", "格调：VLOG / LAND / NAT …", "国家：JA / CH / UK / US …", "每项都显示实时条数"]})

    # 5 排行
    page(n(5), 5, "功能三", ["真实的", "下载排行榜"],
         "官方不给榜单，这里按下量自己排。视频 / 照片随时切换，前三名高亮。好用的 LUT 不用再靠猜。",
         "c_rank.png", shot_w=410, shot_xy=(598, 640),
         note={"title": "榜单怎么来的",
               "lines": ["用接口里的真实下载量", "没有推算、没有人工干预", "全部 / 视频 / 照片 可切换"]})

    # 6 对比
    page(n(6), 6, "功能四", ["滑动对比", "看清楚再下"],
         "每条 LUT 都有官方原图 + 效果图，拖中间的把手就能对比。还能换成自己的照片直接试。",
         "c_compare.png", shot_w=410, shot_xy=(598, 640),
         note={"title": "还能换自己的照片",
               "lines": ["点右上角挑一张自己的图", "当场看这条 LUT 合不合适", "不用先下到手机里"]})

    # 7 多语言
    page(n(7), 7, "功能五", ["四种语言", "随手就能换"],
         "简体、繁體、English、日本語。切完界面立刻变，不用重启、不用重装。",
         "c_lang.png", shot_w=440, shot_xy=(590, 560),
         note={"title": "首次打开就自动匹配",
               "lines": ["English / 日本語 → 对应语言", "繁中系统 → 繁體中文", "其他语言 → 回退英文"]})

    # 8 下载与收藏
    im, d = base()
    tw = d.textlength("功能六、七", font=font(26))
    d.rounded_rectangle([72, 96, 72 + tw + 44, 152], radius=28, fill=(232, 250, 250))
    d.text((94, 110), "功能六、七", font=font(26), fill=ACCENT_DARK)

    d.text((72, 210), "下载不卡界面", font=font(72, True), fill=INK)
    d.text((72, 316), "还能先收藏", font=font(72, True), fill=INK)
    d.rounded_rectangle([72, 404, 200, 416], radius=6, fill=ACCENT)

    lines = [
        ("下载直连官方接口", "33-grid .cube，存到「下载/LUMIX_LUT/」"),
        ("后台跑，顶栏出进度条", "可以继续翻列表看别的"),
        ("收藏当愿望清单", "没下载也能先记下来，要用再下"),
        ("后台批量下载", "下完只弹一条底部提示，不打扰"),
        ("启动时静默查更新", "有新版只在「我的」挂个橙点，不弹窗"),
        ("全程本地处理", "不上传照片、不需要注册账号"),
    ]
    y = 476
    for title, desc in lines:
        d.text((72, y), title, font=font(32, True), fill=INK)
        d.text((72, y + 46), desc, font=font(26), fill=GRAY)
        y += 132

    footer(d, 8)
    im.convert("RGB").save(n(8), "PNG", optimize=True)
    print("  ✓", os.path.basename(n(8)))

    # 9 结尾 CTA
    im, d = base()
    d.text((72, 150), "完全免费", font=font(72, True), fill=INK)
    d.text((72, 236), "没有广告", font=font(72, True), fill=INK)
    d.text((72, 322), "不要注册", font=font(72, True), fill=INK)
    d.rounded_rectangle([72, 424, 200, 436], radius=6, fill=ACCENT)

    d.text((72, 490), "22 MB 的 APK，装上就能用", font=font(32), fill=GRAY)

    # 链接框
    d.rounded_rectangle([72, 570, 1008, 880], radius=24, fill=LIGHT)
    d.text((112, 606), "GitHub 搜索", font=font(26), fill=GRAY)
    d.text((112, 648), "LumixLutSearch", font=font(52, True), fill=INK)
    d.text((112, 724), "或扫码 / 直接访问", font=font(26), fill=GRAY)
    d.text((112, 768), "github.com/MangDao/LumixLutSearch", font=font(28), fill=ACCENT_DARK)

    # 三条说明：用画的勾，不依赖 emoji 字体
    notes = [
        "开源免费，MIT 协议",
        "不打包、不分发任何 LUT 文件",
        "所有下载直连 Panasonic 官方接口",
    ]
    y = 946
    for t in notes:
        # 圆形底 + 白色勾
        d.ellipse([72, y + 4, 108, y + 40], fill=(232, 250, 250))
        d.line([(82, y + 22), (90, y + 30), (100, y + 14)], fill=ACCENT_DARK, width=4)
        d.text((126, y), t, font=font(29), fill=INK)
        y += 64

    d.text((72, 1168), "觉得有用的话，去仓库点个 Star 就好", font=font(32), fill=ACCENT_DARK)
    d.text((72, 1222), "你的 Star 是继续更新的动力", font=font(26), fill=GRAY)

    footer(d, 9)
    im.convert("RGB").save(n(9), "PNG", optimize=True)
    print("  ✓", os.path.basename(n(9)))

    print("完成 →", OUT)



if __name__ == "__main__":
    build_all()
