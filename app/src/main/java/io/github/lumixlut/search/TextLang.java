package io.github.lumixlut.search;

/**
 * 判断一段简介属于哪种语言。
 *
 * 【为什么需要这个】
 * LUT 的简介来自官方接口，接口按 `language` 参数返回对应语言，但**存在本地库里之后就固定了**。
 * 用户在 App 内切了语言，库里的旧简介还是上一次拉的语言 —— 详情页会显示成日语或英语。
 *
 * 彻底的做法是切语言时全量重拉（213 条，约 3 分钟），代价太大且要用户等。
 * 所以这里做「按条判断」：打开详情时检查这篇简介是不是当前语言，
 * 不是就单条补拉一次（一次请求，几百毫秒）。
 *
 * 【判断依据】
 * - 日语：同时出现平假名（\u3040-\u309F）或片假名（\u30A0-\u30FF）
 * - 中文：有汉字但没有假名
 * - 英文：几乎不含 CJK 字符
 *
 * 这套规则对松下这批文案足够准 —— 它们都是正常书面语，
 * 不存在中英混杂或大量专名的情况。判断错了最坏结果也只是多拉一次，不会显示错内容。
 */
public final class TextLang {

    private TextLang() { }

    /** 日文假名（平假名 + 片假名）。 */
    private static boolean hasKana(String s) {
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if ((ch >= '\u3040' && ch <= '\u309F') || (ch >= '\u30A0' && ch <= '\u30FF')) {
                return true;
            }
        }
        return false;
    }

    /** 中日韩统一表意文字。 */
    private static boolean hasHan(String s) {
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch >= '\u4E00' && ch <= '\u9FFF') return true;
        }
        return false;
    }

    /** 猜这段文字是 zh / ja / en 中的哪一种；空串或认不出时返回 ""。 */
    public static String detect(String s) {
        if (s == null || s.trim().isEmpty()) return "";
        if (hasKana(s)) return "ja";
        if (hasHan(s)) return "zh";
        return "en";
    }

    /**
     * 这段简介是否符合目标语言。
     *
     * @param want 接口语言码：zh-CN / ja / en（见 {@link Api#lang()}）
     */
    public static boolean matches(String text, String want) {
        String got = detect(text);
        if (got.isEmpty()) return true;          // 空简介不判错，交给上层兜底
        if (want == null) return true;
        if (want.startsWith("zh")) return "zh".equals(got);
        if ("ja".equals(want)) return "ja".equals(got);
        if ("en".equals(want)) return "en".equals(got);
        return true;
    }
}
