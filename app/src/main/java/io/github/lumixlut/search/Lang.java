package io.github.lumixlut.search;

import android.content.Context;
import android.content.res.Configuration;
import android.os.Build;
import android.os.LocaleList;

import java.util.Locale;

/**
 * 应用内语言切换（中文 / English / 日本語 / 跟随系统）。
 *
 * 【整体思路】
 * Activity 在 `attachBaseContext(base)` 里调 {@link #wrap}，把 Configuration 的
 * locale 换掉再 `super.attachBaseContext(包好的)`。之后这个 Activity 里
 * 所有 `getString()` 都按新语言解析，布局也从对应的 values-xx 取。
 *
 * 【为什么不用 Android 13 的 per-app language】
 * `LocaleManager.setApplicationLocales()` 是 API 33+。本应用 minSdk 26，
 * 用它就得写两套（33+ 走系统机制、26~32 自己包），还要配 `generateLocaleConfig`。
 * 自己包 Context 则 26~34 行为完全一致，维护面最小。
 *
 * 【副作用，得写清楚】
 * Toast 由系统进程渲染，用的**不是** Activity 的 Context，
 * 所以 Toast 里如果直接传字符串资源 id 会走系统语言。本项目的 Toast 都是
 * 先 `getString()` 再传进去的，不受影响。
 */
public final class Lang {

    /** 语言代码，和 res/values-xx 目录对应。 */
    private static final String[] TAGS = {"", "zh", "en", "ja", "zh-TW"};

    private Lang() { }

    /** 当前选中的语言；跟随系统时返回系统语言解析后的结果。 */
    public static Locale locale(Context c) {
        int k = Prefs.language(c);
        if (k <= Prefs.LANG_FOLLOW || k >= TAGS.length) {
            // 跟随系统：中文 → 中文，日文 → 日文，其余一律英文。
            //
            // 【为什么不直接返回 null 交给系统】
            // 系统遇到 values-en / values-ja 之外的 locale（法语、德语…）会回退到
            // 默认资源，也就是中文。外国用户第一次打开看到满屏中文，连切语言都找不到。
            // 英文是这类工具的事实通用语，比中文更适合做兜底。
            //
            // 注意：这里**只在系统语言不受支持时**才返回 en。
            // 如果系统就是中文或日文，仍返回 null 让系统自己处理 ——
            // 那样能正确命中 zh / zh-Hant / zh-Hans 等各种变体。
            String sys = sysLang(c);
            if ("zh".equals(sys)) {
                // 系统是中文：繁体地区（台灣／香港／澳門）走 zh-TW，
                // 其余交给系统自己处理（能命中 zh-Hans / zh-Hant 等变体）。
                // 判断要看脚本而不是只看国家码 —— zh-Hans 也可能出现在香港。
                if (isTraditionalRegion(c)) {
                    return Locale.forLanguageTag("zh-TW");
                }
                return null;
            }
            if ("ja".equals(sys)) return null;
            return Locale.ENGLISH;
        }
        String tag = TAGS[k];
        if (tag.isEmpty()) return null;
        Locale l = Locale.forLanguageTag(tag);
        return l.getLanguage().isEmpty() ? null : l;
    }

    /**
     * 系统是不是「中文 + 繁体地区」。
     *
     * 判据两条，任一命中即认为是繁体用户：
     * 1. 地区码是 TW / HK / MO
     * 2. 脚本码明确是 Hant（Android 7+ 的 zh-Hant-TW 之类）
     */
    private static boolean isTraditionalRegion(Context c) {
        Locale l = null;
        if (Build.VERSION.SDK_INT >= 24) {
            LocaleList ls = c.getResources().getConfiguration().getLocales();
            if (ls != null && ls.size() > 0) l = ls.get(0);
        }
        if (l == null) l = Locale.getDefault();

        String country = l.getCountry() == null ? "" : l.getCountry().toUpperCase(Locale.ROOT);
        if ("TW".equals(country) || "HK".equals(country) || "MO".equals(country)) return true;

        if (Build.VERSION.SDK_INT >= 21) {
            String script = l.getScript();
            if ("Hant".equalsIgnoreCase(script)) return true;
        }
        return false;
    }

    /** 系统首选语言的两个字母码（小写）。 */
    private static String sysLang(Context c) {
        if (Build.VERSION.SDK_INT >= 24) {
            LocaleList ls = c.getResources().getConfiguration().getLocales();
            if (ls != null && ls.size() > 0) {
                return ls.get(0).getLanguage().toLowerCase(Locale.ROOT);
            }
        }
        return Locale.getDefault().getLanguage().toLowerCase(Locale.ROOT);
    }

    /**
     * 把 Context 换成选定语言的。
     *
     * 「跟随系统」时原样返回 —— 不制造多余的 Configuration 副本，
     * 也不和系统自身的 locale 机制打架。
     */
    public static Context wrap(Context base) {
        Locale want = locale(base);
        if (want == null) return base;

        Configuration cfg = new Configuration(base.getResources().getConfiguration());
        if (Build.VERSION.SDK_INT >= 24) {
            cfg.setLocales(new LocaleList(want));
        } else {
            cfg.setLocale(want);
        }
        return base.createConfigurationContext(cfg);
    }

    /** 语言档位对应的显示名（用「母语」写，不翻译）。 */
    public static String displayName(Context c, int level) {
        switch (level) {
            case Prefs.LANG_ZH: return "简体中文";
            case Prefs.LANG_EN: return "English";
            case Prefs.LANG_JA: return "日本語";
            case Prefs.LANG_ZH_TW: return "繁體中文";
            default:            return c.getString(R.string.settings_lang_follow);
        }
    }
}
