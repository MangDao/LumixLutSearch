package io.github.lumixlut.search;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;

/**
 * 松下 25 周年专属 LUT（松影俱乐部专题，`list.aspx?lcid=113`）。
 *
 * ## 为什么是硬编码的静态数据
 *
 * 这套 LUT **不在 LUMIX Lab 官方目录里**（服务端 199 条与本地库逐条对齐，`LeBox / 千禧回声 / Y2K`
 * 零命中）。它是松下中国俱乐部单独发的专题：页面只有「标题 + 作者 + 中文描述 + OSS 直链」，
 * 没有 code、没有官方样张、没有格调/国家/下载量字段。
 *
 * 所以这里不假装它是目录条目：4 个页面条目里有 2 条是德松同一个包（warm / cold 两版预览），
 * 合并成 **3 张卡**；每条只保存页面上的真实信息。
 *
 * ## 素材
 *
 * 页面上的预览图是「上下对比图」（上=原图、中=横幅、下=LUT 效果），我们离线处理过：
 * 裁掉左上角「基于 STD」角标和中间横幅，拆成 before / after，另存 1:1 卡片图。
 * 金标由 {@link Anniv25Ui#badge} 现画（不冒用官方徽章）。
 */
public final class Anniv25 {

    public static final class Item {
        /** 资源前缀，同时用作下载记录的 code。 */
        public final String key;
        public final String title;
        public final String creator;
        /** 原图角标上的基线（「基于 STD」→ STD）；页面没写就空。 */
        public final String baseStyle;
        /**
         * 中文简介（松影俱乐部原文）。
         *
         * 【为什么这三条简介要手写三语，而不是像普通 LUT 那样走接口】
         * 普通 LUT 的 overview 由 LUMIX Lab 接口按 `language` 参数返回，
         * 切换语言后重拉一遍即可。但这三条的文案是硬编码在这里的 ——
         * 它们是 25 周年专题页的原文，接口里根本没有对应条目。
         * 所以只能自己翻译，见 {@link #desc(Context)}。
         */
        public final String desc;
        /** 英文简介。 */
        public final String descEn;
        /** 日文简介。 */
        public final String descJa;
        /** 繁体简介（台灣用語）。 */
        public final String descTw;
        /** 标题的英/日/繁体写法；专有名词（AgfaPhoto LeBox、Y2K）留空表示不翻译。 */
        public final String titleEn;
        public final String titleJa;
        public final String titleTw;
        /**
         * 页面里这条目的预览图文件名 —— **用来在运行时定位当前有效的下载直链**。
         *
         * 为什么不存 zip 直链：OSS 路径里的 `202610180252` 是**时间窗签名**，
         * 旧的（11 分钟前那次页面加载生成的）实测直接 403。所以每次下载都重新抓页面解析。
         */
        public final String previewName;
        /** 包里应该有几个 .cube（德松那包是 warm/cold 两版）。 */
        public final int cubeCount;

        Item(String key, String title, String creator, String baseStyle,
             String desc, String descEn, String descJa, String descTw,
             String titleEn, String titleJa, String titleTw,
             String previewName, int cubeCount) {
            this.key = key;
            this.title = title;
            this.creator = creator;
            this.baseStyle = baseStyle;
            this.desc = desc;
            this.descEn = descEn;
            this.descJa = descJa;
            this.descTw = descTw;
            this.titleEn = titleEn;
            this.titleJa = titleJa;
            this.titleTw = titleTw;
            this.previewName = previewName;
            this.cubeCount = cubeCount;
        }

        /** 按当前界面语言取简介；没翻的语种回落到中文原文。 */
        public String desc(Context c) {
            return pick(c, desc, descEn, descJa, descTw);
        }

        /**
         * 按当前界面语言取标题。
         *
         * AgfaPhoto LeBox 和 Y2K 是产品名/专名，各语言写法相同，
         * 所以它们的 titleEn / titleJa 留空，这里回落到原文。
         * 只有「千禧回声」需要翻译。
         */
        public String title(Context c) {
            return pick(c, title, titleEn, titleJa, titleTw);
        }

        private static String pick(Context c, String zh, String en, String ja, String tw) {
            int lv = Prefs.language(c);
            String v;
            if (lv == Prefs.LANG_EN) v = en;
            else if (lv == Prefs.LANG_JA) v = ja;
            else if (lv == Prefs.LANG_ZH_TW) v = tw;
            else v = zh;
            // 繁体没翻时回落到简体原文，而不是英文 —— 字形不同但能读
            return (v == null || v.isEmpty()) ? zh : v;
        }

        public String cardAsset()   { return "anniv25/" + key + "_card.jpg"; }
        public String beforeAsset() { return "anniv25/" + key + "_before.jpg"; }
        public String afterAsset()  { return "anniv25/" + key + "_after.jpg"; }

        /**
         * 写进 `lut` 表时用的 code。
         *
         * **必须带前缀**：`lut` 表里官方条目的 code 全是 `lut_XXXX`，
         * 直接用 `a1` 这种短 key 万一哪天官方也发一个 `a1` 就撞了。
         * 加 `anniv_` 前缀一眼能看出是专题，也不会撞。
         *
         * `Item.key` 仍保持 `a1` 不变 —— 它已经被下载记录用过，
         * 改了会让老记录的 code 对不上。
         */
        public String lutCode() { return "anniv_" + key; }

        /**
         * 转成 {@link Lut}，好让收藏表能统一按 code 关联。
         *
         * 缩略图必须带 **`assets/` 前缀**：这些图打包在 APK 里，没有网络地址。
         * {@link ImageLoader} 靠这个前缀分流（见它的 `enqueue`），
         * 不加前缀会被当成相对路径拼成 https://.../anniv25/a1_card.jpg 去请求，
         * 必然 404 —— 收藏页的缩略图就是一片空白（2026-12-07 实机发现）。
         */
        public Lut toLut(Context c) {
            Lut l = new Lut();
            l.code = lutCode();
            l.title = title(c);
            l.creatorName = creator;
            l.creatorCode = "";          // 专题页没有作者 code
            l.photoStyle = baseStyle;    // 「基于 STD」→ STD，可以复用格调筛选
            l.genreCode = "";            // 页面没写题材
            l.countryCode = "";
            l.downloads = 0;             // 专题页没有下载量字段
            // overview 写入当前语言的版本。切语言后会重写：
            // MainActivity 的 langChanged 分支会遍历 store.allCodes() 重新拉详情，
            // 专题条目也在其中（它们已作为普通条目写进 lut 表）。
            l.overview = desc(c);
            l.thumbPath = "assets/" + cardAsset();
            l.thumbBefore = "assets/" + beforeAsset();
            l.thumbAfter = "assets/" + afterAsset();
            l.enriched = true;           // 字段都是全的，不需要再补
            return l;
        }
    }

    private Anniv25() { }

    /** 下载时随包带的 Referer —— 松影 OSS 开了防盗链，不带就 403。 */
    public static final String REFERER = "https://www.panasonicshuma.cn/RealtimeLUTLibrary/list.aspx?lcid=113";

    /** 专题原页面（「更多」按钮跳这里）。 */
    public static final String SOURCE_URL = REFERER;

    public static final List<Item> ITEMS = new ArrayList<>();

    /**
     * 按 `lut` 表里的 code 反查专题条目。
     *
     * 专题条目已经由 {@link Db#seedAnniv} 写进 lut 表，code 形如 `anniv_a1`。
     * 收藏页/搜索页只回传一个 code，MainActivity 需要靠这个判断
     * 「该用专题自己的详情页，还是普通详情页」。
     *
     * @return 找不到（不是专题条目）返回 null
     */
    public static Item byLutCode(String code) {
        if (code == null || code.isEmpty()) return null;
        for (Item it : ITEMS) {
            if (it.lutCode().equals(code)) return it;
        }
        return null;
    }

    static {
        ITEMS.add(new Item(
                "a1",
                "AgfaPhoto LeBox",
                "兔小呆",
                "STD",
                "爱克发一次性胶片模拟。整体色调偏冷，带轻微青蓝倾向，高光与阴影处尤其明显，"
                        + "画面干净冷静。蓝绿还原更突出，红橙相对柔和；自然光下肤色偏冷白，开闪光灯时略偏暖，"
                        + "带胶片特有的柔焦质感。对比度中等偏高，适合街头与城市题材，颗粒建议机内打开。",
                "An AgfaPhoto disposable-film emulation. The grade is cool overall with a slight "
                        + "cyan-blue cast, most visible in highlights and shadows, giving a clean, "
                        + "composed image. Blues and greens are pushed while reds and oranges stay soft; "
                        + "skin goes cool-white in daylight and warms up under flash, with the soft-focus "
                        + "texture typical of film. Medium-high contrast, well suited to street and city "
                        + "scenes — turn in-camera grain on.",
                "AgfaPhotoの使い捨てフィルムを再現。全体にクールな色調で、わずかにシアン・ブルーへ寄り、"
                        + "ハイライトとシャドウで特に目立ちます。画面はクリーンで落ち着いた印象。"
                        + "ブルーとグリーンはしっかり出し、レッドとオレンジは控えめ。自然光では肌がクールな"
                        + "白寄りになり、フラッシュ時はやや暖かく、フィルム特有のソフトフォーカス感が出ます。"
                        + "コントラストは中〜高め。ストリートや都市の題材に向き、粒子はカメラ内でオンにするのがおすすめ。",
                "愛克發一次性底片模擬。整體色調偏冷，帶輕微青藍傾向，高光與陰影處尤其明顯，"
                        + "畫面乾淨冷靜。藍綠還原更突出，紅橙相對柔和；自然光下膚色偏冷白，開閃光燈時略偏暖，"
                        + "帶底片特有的柔焦質感。對比度中等偏高，適合街頭與城市題材，顆粒建議機內開啟。",
                "", "", "",
                "微信图片_20260325164720.png",
                1));

        ITEMS.add(new Item(
                "a2",
                "千禧回声",
                "德松",
                "STD",
                "以 LUMIX CCD 相机的成像风格为灵感，提炼其色彩特征并赋予画面千禧年复古质感。"
                        + "压缩高光与阴影，对比度中等偏低，模拟早期数码的高光溢出感，光线充足时表现最好。"
                        + "官方包内含 warm / cold 两版，按喜好与场景选择（两个都会保存下来）。",
                "Inspired by the rendering of LUMIX CCD cameras, distilling their colour signature "
                        + "into a turn-of-the-millennium look. Highlights and shadows are compressed and "
                        + "contrast sits at medium-low, recreating the highlight bloom of early digital. "
                        + "At its best in generous light. The official package ships warm and cold "
                        + "versions — pick per scene or taste (both are saved).",
                "LUMIX CCDカメラの写りをヒントに、その色の特徴を抽出してミレニアム期のレトロな質感に仕上げました。"
                        + "ハイライトとシャドウを圧縮し、コントラストは中〜やや低め。初期デジタルの"
                        + "ハイライトの白飛び感を再現しており、光量が十分な場面で最も力を発揮します。"
                        + "公式パッケージにはwarm / coldの2バージョンが入っています（両方とも保存されます）。",
                "以 LUMIX CCD 相機的成像風格為靈感，提煉其色彩特徵並賦予畫面千禧年復古質感。"
                        + "壓縮高光與陰影，對比度中等偏低，模擬早期數位的高光溢出感，光線充足時表現最好。"
                        + "官方封裝內含 warm / cold 兩版，依喜好與場景選擇（兩個都會儲存下來）。",
                "Millennium Echo", "ミレニアム・エコー", "千禧迴聲",
                "微信图片_20260325164723.png",
                2));

        ITEMS.add(new Item(
                "a3",
                "Y2K",
                "plady",
                "STD",
                "参考早期 CCD 数码相机的成像风格，整体偏青，高光里加了一点暖色，"
                        + "清透又有阳光温度。高光略溢出、暗部适度压缩，典型 CCD 层次。"
                        + "适合阳光环境与黄昏人像，搭配机内彩色颗粒直出更佳。",
                "A take on early CCD digital rendering: cool-cyan overall, with a touch of warmth "
                        + "worked into the highlights for a clear, sunlit feel. Highlights bloom slightly "
                        + "and shadows are moderately compressed — the classic CCD tonal shape. Suits "
                        + "bright daylight and golden-hour portraits; even better straight out of camera "
                        + "with in-camera colour grain.",
                "初期のCCDデジタルカメラの写りを参考にしました。全体にシアン寄りで、ハイライトには"
                        + "わずかに暖色を加え、透明感と陽だまりの温度感を両立。ハイライトは軽く白飛びし、"
                        + "暗部はほどよく圧縮された、いかにもCCDらしい階調です。日差しの強い場面や"
                        + "夕暮れのポートレートに向き、カメラ内のカラー粒子と組み合わせた撮って出しが特におすすめ。",
                "參考早期 CCD 數位相機的成像風格，整體偏青，高光裡加了一點暖色，"
                        + "清透又有陽光溫度。高光略溢出、暗部適度壓縮，典型 CCD 層次。"
                        + "適合陽光環境與黃昏人像，搭配機內彩色顆粒直出更佳。",
                "", "", "",
                "组 1.png",
                1));
    }

    /**
     * 抓专题页，找出这个条目**当前**的 zip 直链。
     *
     * 页面结构（2026-10-18）：
     *   <li data-small="/uploadfiles/2026/03/<预览图>">
     *       <a href="https://oss.panasonicshuma.cn/<签名>/....zip"> ...
     *
     * 所以按预览图文件名定位那个 `<li>`，再从块里取第一个 zip 链接 —— 比按标题匹配稳
     * （标题里带 `by`、作者名，页面改文案就散）。
     *
     * @throws java.io.IOException 抓不到页面，或页面里找不到这条（结构变了）
     */
    public static String resolveZip(String previewName) throws java.io.IOException {
        String html = Downloader.httpGet(SOURCE_URL, null);
        int at = html.indexOf(previewName);
        if (at < 0) throw new java.io.IOException("专题页里没找到这条（页面可能改版了）");
        int start = html.lastIndexOf("<li", at);
        int end = html.indexOf("</li>", at);
        if (start < 0 || end < 0) throw new java.io.IOException("专题页结构变了（找不到条目块）");
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("href=\"(https://oss\\.panasonicshuma\\.cn/[^\"]+\\.zip)\"")
                .matcher(html.substring(start, end));
        if (!m.find()) throw new java.io.IOException("条目块里没有 zip 链接");
        return m.group(1);
    }

    public static Item byKey(String key) {
        for (Item it : ITEMS) if (it.key.equals(key)) return it;
        return null;
    }
}
