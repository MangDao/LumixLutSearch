#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
宣传图渲染器。

设计语言（从 v3.0.0 的旧图反推，保持一致）：
  背景   深色渐变 #0e1116 → #171b23，叠一层网格线
  强调   #00c8c8 青色
  版式   左侧手机截图（圆角 + 深色边框 + 阴影）／右侧编号 + 大标题
         + 青色短下划线 + 副标题 + 要点列表；底部页脚

用法：
  python tools/render_promo.py          生成全部
  python tools/render_promo.py hero     只生成某一张
"""
import os
import sys
from PIL import Image, ImageDraw, ImageFont, ImageFilter, ImageChops

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
# 截图来源目录。放 App 的原始截图（已裁掉状态栏与手势条）。
# 可用环境变量覆盖：PROMO_SHOTS=/path/to/shots python tools/render_promo.py
SHOTS = os.environ.get("PROMO_SHOTS") or os.path.join(ROOT, ".promo_shots")
OUT_H = os.path.join(ROOT, "docs", "promo")
OUT_V = os.path.join(ROOT, "docs", "promo-vertical")

# ---------------------------------------------------------------- 配色
BG_TOP = (14, 17, 22)
BG_BOT = (23, 27, 35)
ACCENT = (0, 200, 200)
WHITE = (255, 255, 255)
TEXT = (159, 166, 175)
TEXT_DIM = (110, 118, 128)
GRID = (26, 31, 40)
FOOT = (95, 103, 113)

# ---------------------------------------------------------------- 字体
FONT_DIR = "C:/Windows/Fonts"


def font(size, bold=False):
    name = "msyhbd.ttc" if bold else "msyh.ttc"
    try:
        return ImageFont.truetype(os.path.join(FONT_DIR, name), size)
    except Exception:
        return ImageFont.truetype(os.path.join(FONT_DIR, "simhei.ttf"), size)


# ---------------------------------------------------------------- 底图
def make_bg(w, h):
    """竖直渐变 + 网格线 + 左上角青色辉光。"""
    im = Image.new("RGB", (w, h), BG_TOP)
    d = ImageDraw.Draw(im)
    for y in range(h):
        t = y / max(1, h - 1)
        r = int(BG_TOP[0] + (BG_BOT[0] - BG_TOP[0]) * t)
        g = int(BG_TOP[1] + (BG_BOT[1] - BG_TOP[1]) * t)
        b = int(BG_TOP[2] + (BG_BOT[2] - BG_TOP[2]) * t)
        d.line([(0, y), (w, y)], fill=(r, g, b))

    # 左上角辉光：单独的暗色层上画椭圆，模糊后 additive 叠上去
    glow = Image.new("RGB", (w, h), (0, 0, 0))
    gd = ImageDraw.Draw(glow)
    gd.ellipse([-w * 0.30, -h * 0.60, w * 0.38, h * 0.45], fill=(0, 24, 27))
    glow = glow.filter(ImageFilter.GaussianBlur(140))
    im = ImageChops.add(im, glow)

    # 网格：40px 一格
    d = ImageDraw.Draw(im)
    step = 40
    for x in range(0, w, step):
        d.line([(x, 0), (x, h)], fill=GRID)
    for y in range(0, h, step):
        d.line([(0, y), (w, y)], fill=GRID)

    return im


# ---------------------------------------------------------------- 手机截图
def rounded(im, radius):
    mask = Image.new("L", im.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, im.size[0] - 1, im.size[1] - 1],
                                           radius=radius, fill=255)
    out = im.convert("RGBA")
    out.putalpha(mask)
    return out


def phone(shot_path, width, radius=26, border=8):
    """把截图套成手机样式：深色边框 + 圆角 + 外部阴影。"""
    shot = Image.open(shot_path).convert("RGB")
    sw, sh = shot.size
    body_h = int(sh * width / sw)
    body = shot.resize((width, body_h), Image.LANCZOS)

    inner = rounded(body, radius - border // 2)

    # 外框
    frame = Image.new("RGBA", (width + border * 2, body_h + border * 2), (0, 0, 0, 0))
    fd = ImageDraw.Draw(frame)
    fd.rounded_rectangle([0, 0, frame.size[0] - 1, frame.size[1] - 1],
                         radius=radius, fill=(28, 32, 40, 255))
    frame.paste(inner, (border, border), inner)
    return frame


def paste_with_shadow(canvas, obj, xy, blur=34, spread=0, alpha=170):
    """带柔和阴影贴图。"""
    x, y = xy
    sh = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(sh)
    d.rounded_rectangle([x + spread - 6, y + spread,
                         x + obj.size[0] + 6, y + obj.size[1] + spread + 8],
                        radius=40, fill=(0, 0, 0, alpha))
    sh = sh.filter(ImageFilter.GaussianBlur(blur))
    canvas.alpha_composite(sh)
    canvas.alpha_composite(obj, (x, y))


# ---------------------------------------------------------------- 文字
def text(d, xy, s, f, fill, anchor="la", spacing=0):
    if spacing:
        x, y = xy
        for ch in s:
            d.text((x, y), ch, font=f, fill=fill, anchor=anchor)
            x += d.textlength(ch, font=f) + spacing
        return
    d.text(xy, s, font=f, fill=fill, anchor=anchor)


def wrap(d, s, f, max_w):
    """按宽度折行（中文逐字，英文按空格）。"""
    lines, cur = [], ""
    for ch in s:
        if ch == "\n":
            lines.append(cur)
            cur = ""
            continue
        trial = cur + ch
        if d.textlength(trial, font=f) > max_w and cur:
            lines.append(cur)
            cur = ch
        else:
            cur = trial
    if cur:
        lines.append(cur)
    return lines


# ---------------------------------------------------------------- 横版模板
def render_page(name, num, title, subtitle, bullets, shot, out_path,
                W=1300, H=820, phone_w=340, shot_h_override=None):
    """横版详情页：左截图 / 右文案。"""
    im = make_bg(W, H).convert("RGBA")
    d = ImageDraw.Draw(im)

    # 手机
    ph = phone(shot, phone_w)
    px, py = 60, int((H - ph.size[1]) / 2) - 10
    if py < 40:
        py = 40
    paste_with_shadow(im, ph, (px, py))
    d = ImageDraw.Draw(im)

    # 右侧文案区
    tx = px + ph.size[0] + 82
    tw = W - tx - 70

    # 编号
    text(d, (tx, py + 48), num, font(20, True), ACCENT)

    # 大标题
    f_title = font(62, True)
    d.text((tx, py + 78), title, font=f_title, fill=WHITE)

    # 青色下划线（在标题基线下方留出空隙）
    ty = py + 78 + 86
    d.rounded_rectangle([tx, ty, tx + 56, ty + 4], radius=2, fill=ACCENT)

    # 副标题：另起一行，不再和下划线挤在同一水平线
    d.text((tx, ty + 22), subtitle, font=font(20), fill=ACCENT)

    # 正文
    by = ty + 72
    f_body = font(16)
    for line in wrap(d, bullets["lead"], f_body, tw):
        d.text((tx, by), line, font=f_body, fill=TEXT)
        by += 30

    by += 22
    f_pt = font(16)
    for b in bullets["items"]:
        # 圆点
        d.ellipse([tx, by + 8, tx + 5, by + 13], fill=ACCENT)
        lines = wrap(d, b, f_pt, tw - 26)
        for i, ln in enumerate(lines):
            d.text((tx + 24, by), ln, font=f_pt, fill=TEXT)
            by += 28
        by += 12

    # 页脚
    fy = H - 42
    d.line([(60, fy - 14), (W - 60, fy - 14)], fill=(32, 38, 48))
    d.text((60, fy), "LUT 搜索器", font=font(14), fill=FOOT)
    d.text((148, fy), "·", font=font(14), fill=FOOT)
    d.text((172, fy), "非官方开源工具", font=font(14), fill=FOOT)
    d.text((W - 60, fy), "github.com/MangDao/LumixLutSearch",
           font=font(14), fill=ACCENT, anchor="ra")

    im.convert("RGB").save(out_path, "PNG", optimize=True)
    print("  ✓", os.path.basename(out_path))


def render_cover(out_path, W=1280, H=640):
    """封面：左侧文案 + 右侧三台手机叠放。"""
    im = make_bg(W, H).convert("RGBA")
    d = ImageDraw.Draw(im)

    lx = 66
    # 徽章
    bw = d.textlength("非官方开源工具", font=font(15))
    d.rounded_rectangle([lx, 62, lx + bw + 34, 100], radius=19, fill=(20, 62, 66))
    d.text((lx + 17, 73), "非官方开源工具", font=font(15), fill=(120, 232, 232))

    # 主标题
    f = font(74, True)
    d.text((lx, 124), "LUT", font=f, fill=WHITE)
    d.text((lx + 158, 124), "搜索器", font=f, fill=WHITE)

    # 青色横条
    d.rounded_rectangle([lx, 216, lx + 62, 221], radius=3, fill=ACCENT)

    # 副标题两行
    d.text((lx, 246), "浏览 · 筛选 · 下载", font=font(27), fill=TEXT)
    d.text((lx, 288), "LUMIX Lab 社区 LUT", font=font(27), fill=TEXT)

    # 说明
    d.text((lx, 350), "官方 App 没有全文检索、不能多维筛选、看不到榜单。",
           font=font(16), fill=TEXT_DIM)
    d.text((lx, 378), "这个工具补上这些。", font=font(16), fill=TEXT_DIM)

    # 三个数字
    stats = [("210", "枚 LUT"), ("13", "种格调"), ("0", "第三方依赖")]
    sx = lx
    for num, label in stats:
        d.text((sx, 434), num, font=font(40, True), fill=ACCENT)
        nw = d.textlength(num, font=font(40, True))
        d.text((sx + nw + 8, 452), label, font=font(15), fill=TEXT)
        sx += nw + 8 + d.textlength(label, font=font(15)) + 42

    # 底部小字
    d.text((lx, H - 44), "Android 8.0+   ·   数据来自公开接口   ·   MIT License",
           font=font(14), fill=FOOT)

    # 右侧三台手机：中间最大且在最前，两侧略微下沉、缩小
    # 尺寸和坐标都按 1280x640 反推，保证不超出画布也不互相遮挡太多
    # 扇形排布：左 ／ 中（前、稍高）／ 右，三台各露出约 60% 宽度
    base_x = W - 545
    layout = [
        # (文件, 宽度, x 偏移, y 偏移, 层级)
        ("c_rank.png", 180, 0, 40, 0),
        ("c_discover.png", 214, 132, -18, 2),
        ("c_filter.png", 180, 286, 40, 1),
    ]
    # 先画两侧（层级 0/2 里靠左的先画），再画中间
    order = [0, 2, 1]   # 左、右先画，中间最后盖上去
    for idx in order:
        name, pw, dx, dy, z = layout[idx]
        p = phone(os.path.join(SHOTS, name), pw)
        x = base_x + dx
        y = int((H - p.size[1]) / 2) + dy
        paste_with_shadow(im, p, (x, y), blur=26, alpha=140)
        d = ImageDraw.Draw(im)

    im.convert("RGB").save(out_path, "PNG", optimize=True)
    print("  ✓", os.path.basename(out_path))


def render_overview(out_path, W=1400, H=980):
    """功能总览：六宫格。"""
    im = make_bg(W, H).convert("RGBA")
    d = ImageDraw.Draw(im)

    d.text((70, 66), "六个核心功能", font=font(46, True), fill=WHITE)
    d.rounded_rectangle([70, 132, 128, 137], radius=3, fill=ACCENT)
    d.text((70, 158), "官方 App 缺的那些，这里都有", font=font(19), fill=TEXT)

    items = [
        ("发现", "格调分类直达 · 热门推荐 · 创作者榜", "c_discover.png"),
        ("排行", "真实下载量自排 · 全榜无官方榜单", "c_rank.png"),
        ("筛选", "分面计数 · 13 种格调 × 国家 × 题材", "c_filter2.png"),
        ("搜索", "实时建议 · 结果分组 · 简介全文命中", "c_search.png"),
        ("对比", "官方样张滑动对比 · 可换自己的照片", "c_detail.png"),
        ("下载", "直连官方接口取 33-grid .cube", "c_fav.png"),
    ]
    cols = 3
    cw, ch = 390, 312
    gx, gy = 40, 34
    x0 = (W - (cw * cols + gx * (cols - 1))) // 2
    y0 = 232
    for i, (title, desc, shot) in enumerate(items):
        r, c = divmod(i, cols)
        x = x0 + c * (cw + gx)
        y = y0 + r * (ch + gy)

        card = Image.new("RGBA", (cw, ch), (0, 0, 0, 0))
        cd = ImageDraw.Draw(card)
        cd.rounded_rectangle([0, 0, cw - 1, ch - 1], radius=16,
                             fill=(22, 27, 35), outline=(36, 43, 55), width=1)
        im.alpha_composite(card, (x, y))
        d = ImageDraw.Draw(im)

        # 左侧文字
        d.text((x + 24, y + 24), f"{i + 1:02d}", font=font(14, True), fill=ACCENT)
        d.text((x + 24, y + 50), title, font=font(28, True), fill=WHITE)
        yy = y + 100
        for ln in wrap(d, desc, font(15), cw - 172):
            d.text((x + 24, yy), ln, font=font(15), fill=TEXT)
            yy += 25

        # 右侧手机缩略图（下半部分裁切，只露顶部）
        thumb = phone(os.path.join(SHOTS, shot), 132, radius=15, border=6)
        tw, th = thumb.size
        tx2 = x + cw - tw - 18
        ty2 = y + ch - int(th * 0.42)
        # 用卡片做遮罩，避免溢出圆角
        mask = Image.new("L", im.size, 0)
        ImageDraw.Draw(mask).rounded_rectangle([x, y, x + cw - 1, y + ch - 1],
                                               radius=16, fill=255)
        layer = Image.new("RGBA", im.size, (0, 0, 0, 0))
        layer.alpha_composite(thumb, (tx2, ty2))
        layer.putalpha(Image.composite(layer.getchannel("A"),
                                       Image.new("L", im.size, 0), mask))
        im.alpha_composite(layer)
        d = ImageDraw.Draw(im)

    d.text((70, H - 44), "github.com/MangDao/LumixLutSearch",
           font=font(15), fill=ACCENT)
    im.convert("RGB").save(out_path, "PNG", optimize=True)
    print("  ✓", os.path.basename(out_path))


# ================================================================ 内容定义
PAGES = [
    dict(num="01", title="发现", shot="c_discover.png",
         sub="分类入口 · 热门推荐 · 创作者榜",
         lead="打开就是能用的首页 —— 不用先想搜什么。",
         items=[
             "格调宫格带真实条数，点一下直接进筛选",
             "标题右侧「收起」可折叠，展开只影响这一块，不会跳回页顶",
             "热门推荐两列竖排，缩略图按样张原始 3:2 比例，不横滑",
             "创作者榜按总下载量排序，界面里标注了这是派生数据",
         ]),
    dict(num="02", title="排行", shot="c_rank.png",
         sub="下载榜 · 题材切换",
         lead="官方不给榜单，这里用真实下载量自己排。",
         items=[
             "全部 / 视频 / 照片三个口径随时切换",
             "前三名橙色高亮，其余灰色",
             "每行带官方缩略图、创作者、格调、国家、下载量",
             "数据全部来自接口的 download_number 字段，无推算",
         ]),
    dict(num="03", title="筛选", shot="c_filter2.png",
         sub="分面计数 · 多选组合",
         lead="13 种格调与题材完全互斥，所以计数必须实时算。",
         items=[
             "选中「视频」后，其余格调当场变 0 并置灰点不动",
             "国家计数同步收窄：JA 55→31、CH 49→20、UK 37→25",
             "不这么算的话，选完照片再点还写着 95 的 VLOG，必得空结果",
             "题材 · 格调 · 国家 · 排序，四组条件可任意组合",
         ]),
    dict(num="04", title="搜索", shot="c_search.png",
         sub="实时建议 · 结果分组",
         lead="服务端没有全文检索，全靠本地 SQL 一条查询。",
         items=[
             "边打边出建议，回车直达结果",
             "结果分成「标题 / 创作者命中」和「简介中出现」两组",
             "搜 port 时：标题命中 1 条，简介命中 15 条",
             "搜索历史可长按删除，热门词按真实下载量取前 12",
         ]),
    dict(num="05", title="对比", shot="c_detail.png",
         sub="官方样张 · 滑动对比",
         lead="原图与套用效果左右分屏，拖动中间的把手看差别。",
         items=[
             "每个 LUT 有官方提供的原图 + 效果图两张样张",
             "可以点「+」换成自己的照片，直接试这条 LUT",
             "详情页底部收藏与下载等宽并排，视线落点一致",
             "下到的 .cube 是 33-grid，17-grid 会被 LUMIX Lab 拒绝",
         ]),
    dict(num="06", title="收藏", shot="c_fav.png",
         sub="愿望清单 · 与下载分离",
         lead="没下载过的也能先收藏，等要用再下。",
         items=[
             "收藏和下载彻底分开：favorites 与 downloads 两张表",
             "一个 LUT 可以只收藏不下载，也可以既收藏又下载",
             "橙星标一眼看出已收藏，点一下即取消",
             "每条下面两个按钮：去下载 / 查看详情，星标取消收藏",
         ]),
]


def render_all():
    os.makedirs(OUT_H, exist_ok=True)
    os.makedirs(OUT_V, exist_ok=True)

    print("横版：")
    render_cover(os.path.join(OUT_H, "01-封面.png"))
    render_overview(os.path.join(OUT_H, "02-功能总览.png"))
    names = ["03-发现.png", "04-排行.png", "05-筛选.png",
             "06-搜索.png", "07-对比.png", "08-收藏.png"]
    for pg, fn in zip(PAGES, names):
        render_page(pg["num"], pg["num"], pg["title"], pg["sub"],
                    {"lead": pg["lead"], "items": pg["items"]},
                    os.path.join(SHOTS, pg["shot"]),
                    os.path.join(OUT_H, fn))
    print("完成")


def render_all_v():
    os.makedirs(OUT_V, exist_ok=True)
    print("竖版：")
    render_cover_v(os.path.join(OUT_V, "竖版-01-封面.png"))
    render_overview_v(os.path.join(OUT_V, "竖版-02-功能总览.png"))
    vnames = ["竖版-03-发现.png", "竖版-04-排行.png", "竖版-05-筛选.png",
              "竖版-06-搜索.png", "竖版-08-对比.png", "竖版-09-收藏.png"]
    for pg, fn in zip(PAGES, vnames):
        render_page_v(pg["num"], pg["title"], pg["sub"], pg["lead"],
                      pg["items"], os.path.join(SHOTS, pg["shot"]),
                      os.path.join(OUT_V, fn))
    render_long_v(os.path.join(OUT_V, "竖版-07-长图.png"))
    print("完成")


# ================================================================ 竖版模板
def render_page_v(num, title, sub, lead, items, shot, out_path,
                  W=1080, H=1440, phone_w=430):
    """竖版详情：顶部文案 / 中间手机 / 右侧要点。"""
    im = make_bg(W, H).convert("RGBA")
    d = ImageDraw.Draw(im)

    lx = 66
    d.text((lx, 56), num, font=font(19, True), fill=ACCENT)
    d.text((lx, 86), title, font=font(62, True), fill=WHITE)
    d.rounded_rectangle([lx, 174, lx + 76, 179], radius=3, fill=ACCENT)
    d.text((lx, 200), sub, font=font(21), fill=ACCENT)
    d.text((lx, 242), lead, font=font(16), fill=TEXT)

    # 手机
    ph = phone(os.path.join(SHOTS, shot), phone_w)
    px = 62
    py = 300
    paste_with_shadow(im, ph, (px, py), blur=30, alpha=160)
    d = ImageDraw.Draw(im)

    # 右侧要点：从手机中部开始，逐条竖排
    tx = px + ph.size[0] + 40
    tw = W - tx - 50
    by = py + 96
    f_pt = font(16)
    for b in items:
        d.ellipse([tx, by + 8, tx + 5, by + 13], fill=ACCENT)
        for ln in wrap(d, b, f_pt, tw - 24):
            d.text((tx + 22, by), ln, font=f_pt, fill=TEXT)
            by += 27
        by += 22

    # 页脚
    fy = H - 42
    d.line([(66, fy - 16), (W - 66, fy - 16)], fill=(32, 38, 48))
    d.text((66, fy), "LUT 搜索器  ·  非官方开源工具", font=font(14), fill=FOOT)
    d.text((W - 66, fy), "github.com/MangDao/LumixLutSearch",
           font=font(14), fill=ACCENT, anchor="ra")

    im.convert("RGB").save(out_path, "PNG", optimize=True)
    print("  ✓", os.path.basename(out_path))


def render_cover_v(out_path, W=1080, H=1440):
    """竖版封面。"""
    im = make_bg(W, H).convert("RGBA")
    d = ImageDraw.Draw(im)

    # 徽章
    bw = d.textlength("非官方开源工具", font=font(17))
    d.rounded_rectangle([70, 66, 70 + bw + 38, 110], radius=22, fill=(20, 62, 66))
    d.text((70 + 19, 79), "非官方开源工具", font=font(17), fill=(120, 232, 232))

    d.text((70, 146), "LUT", font=font(100, True), fill=WHITE)
    d.text((70, 258), "搜索器", font=font(100, True), fill=WHITE)
    d.rounded_rectangle([70, 386, 150, 392], radius=3, fill=ACCENT)

    d.text((70, 424), "浏览 · 筛选 · 下载", font=font(32), fill=TEXT)
    d.text((70, 472), "LUMIX Lab 社区 LUT", font=font(32), fill=TEXT)

    d.text((70, 548), "官方 App 没有全文检索、不能多维筛选、", font=font(18), fill=TEXT_DIM)
    d.text((70, 580), "看不到榜单。这个工具补上这些。", font=font(18), fill=TEXT_DIM)

    stats = [("210", "枚 LUT"), ("13", "种格调"), ("0", "第三方依赖")]
    sy = 640
    sx = 70
    for i, (num, label) in enumerate(stats):
        d.text((sx, sy), num, font=font(46, True), fill=ACCENT)
        nw = d.textlength(num, font=font(46, True))
        d.text((sx + nw + 10, sy + 18), label, font=font(17), fill=TEXT)
        sx += nw + 10 + d.textlength(label, font=font(17)) + 48

    # 两台手机：左前右后，都在画布内（截图本身很高，只露上半部）
    p1 = phone(os.path.join(SHOTS, "c_discover.png"), 370)
    p2 = phone(os.path.join(SHOTS, "c_rank.png"), 310)
    p1x, p1y = 78, 726
    p2x, p2y = 412, 790
    paste_with_shadow(im, p2, (p2x, p2y), blur=26, alpha=150)
    paste_with_shadow(im, p1, (p1x, p1y), blur=32, alpha=170)

    im.convert("RGB").save(out_path, "PNG", optimize=True)
    print("  ✓", os.path.basename(out_path))


def render_overview_v(out_path, W=1080, H=1660):
    """竖版功能总览：2 列 3 行。"""
    im = make_bg(W, H).convert("RGBA")
    d = ImageDraw.Draw(im)

    d.text((66, 60), "六个核心功能", font=font(50, True), fill=WHITE)
    d.rounded_rectangle([66, 132, 144, 138], radius=3, fill=ACCENT)
    d.text((66, 162), "官方 App 缺的那些，这里都有", font=font(20), fill=TEXT)

    items = [
        ("发现", "格调分类直达 · 热门推荐 · 创作者榜"),
        ("排行", "真实下载量自排 · 全榜无官方榜单"),
        ("筛选", "分面计数 · 13 种格调 × 国家"),
        ("搜索", "实时建议 · 结果分组 · 简介命中"),
        ("对比", "官方样张滑动对比 · 可换自己照片"),
        ("收藏", "愿望清单 · 与下载彻底分离"),
    ]
    cols = 2
    cw, ch = 464, 210
    gx, gy = 32, 30
    x0 = (W - (cw * cols + gx)) // 2
    y0 = 240
    for i, (title, desc) in enumerate(items):
        r, c = divmod(i, cols)
        x = x0 + c * (cw + gx)
        y = y0 + r * (ch + gy)
        d.rounded_rectangle([x, y, x + cw, y + ch], radius=16,
                            fill=(22, 27, 35), outline=(36, 43, 55), width=1)
        d.text((x + 26, y + 26), f"{i + 1:02d}", font=font(15, True), fill=ACCENT)
        d.text((x + 26, y + 54), title, font=font(30, True), fill=WHITE)
        yy = y + 110
        for ln in wrap(d, desc, font(15), cw - 52):
            d.text((x + 26, yy), ln, font=font(15), fill=TEXT)
            yy += 26

    d.text((66, H - 46), "github.com/MangDao/LumixLutSearch",
           font=font(15), fill=ACCENT)
    im.convert("RGB").save(out_path, "PNG", optimize=True)
    print("  ✓", os.path.basename(out_path))


def render_long_v(out_path, W=1080):
    """竖版长图：封面 + 六个功能竖向堆叠，一张图讲完。"""
    SEG = 620          # 每个功能段高
    TOP = 620          # 封面段高
    BOT = 220          # 结尾段高
    H = TOP + SEG * len(PAGES) + BOT

    im = make_bg(W, H).convert("RGBA")
    d = ImageDraw.Draw(im)

    # ---- 顶部封面 ----
    bw = d.textlength("非官方开源工具", font=font(17))
    d.rounded_rectangle([66, 66, 66 + bw + 38, 110], radius=22, fill=(20, 62, 66))
    d.text((66 + 19, 79), "非官方开源工具", font=font(17), fill=(120, 232, 232))

    d.text((66, 148), "LUT", font=font(92, True), fill=WHITE)
    d.text((66, 252), "搜索器", font=font(92, True), fill=WHITE)
    d.rounded_rectangle([66, 372, 142, 378], radius=3, fill=ACCENT)
    d.text((66, 408), "浏览 · 筛选 · 下载 LUMIX Lab 社区 LUT",
           font=font(28), fill=TEXT)
    d.text((66, 462), "官方 App 没有全文检索、不能多维筛选、看不到榜单。",
           font=font(17), fill=TEXT_DIM)
    d.text((66, 492), "这个工具补上这些。", font=font(17), fill=TEXT_DIM)

    # 三个数字
    sx = 66
    for num, label in [("210", "枚 LUT"), ("13", "种格调"), ("0", "第三方依赖")]:
        d.text((sx, 540), num, font=font(40, True), fill=ACCENT)
        nw = d.textlength(num, font=font(40, True))
        d.text((sx + nw + 9, 556), label, font=font(16), fill=TEXT)
        sx += nw + 9 + d.textlength(label, font=font(16)) + 44

    # ---- 六个功能，交替左右 ----
    for i, pg in enumerate(PAGES):
        y = TOP + i * SEG
        # 分隔线
        d.line([(66, y), (W - 66, y)], fill=(32, 38, 48))

        ph = phone(os.path.join(SHOTS, pg["shot"]), 268)
        flip = (i % 2 == 1)       # 奇数段截图放右
        if flip:
            px = W - 66 - ph.size[0]
            tx = 66
        else:
            px = 66
            tx = px + ph.size[0] + 40
        py = y + 40
        paste_with_shadow(im, ph, (px, py), blur=24, alpha=140)
        d = ImageDraw.Draw(im)

        tw = (W - 66 - ph.size[0] - 40) - 66 + 20
        cy = py + 22
        d.text((tx, cy), pg["num"], font=font(15, True), fill=ACCENT)
        d.text((tx, cy + 24), pg["title"], font=font(40, True), fill=WHITE)
        d.rounded_rectangle([tx, cy + 82, tx + 48, cy + 86], radius=2, fill=ACCENT)
        d.text((tx, cy + 100), pg["sub"], font=font(16), fill=ACCENT)

        by = cy + 140
        f_pt = font(14)
        for b in pg["items"]:
            d.ellipse([tx, by + 7, tx + 4, by + 11], fill=ACCENT)
            for ln in wrap(d, b, f_pt, tw - 20):
                d.text((tx + 18, by), ln, font=f_pt, fill=TEXT)
                by += 24
            by += 10

    # ---- 结尾 ----
    fy = H - BOT + 60
    d.line([(66, fy - 26), (W - 66, fy - 26)], fill=(32, 38, 48))
    d.text((66, fy), "LUT 搜索器  ·  非官方开源工具  ·  MIT License",
           font=font(16), fill=FOOT)
    d.text((66, fy + 34), "github.com/MangDao/LumixLutSearch",
           font=font(16), fill=ACCENT)
    d.text((66, fy + 70), "数据来自 LUMIX Lab 公开接口 · 本工具不打包、不分发任何 LUT 文件",
           font=font(14), fill=TEXT_DIM)

    im.convert("RGB").save(out_path, "PNG", optimize=True)
    print("  ✓", os.path.basename(out_path), f"{W}x{H}")


if __name__ == "__main__":
    arg = sys.argv[1] if len(sys.argv) > 1 else "all"
    if arg in ("all", "h"):
        render_all()
    if arg in ("all", "v"):
        render_all_v()
