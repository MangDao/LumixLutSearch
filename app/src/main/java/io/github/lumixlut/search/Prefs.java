package io.github.lumixlut.search;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.List;

/**
 * 用户设置。
 *
 * 目前两项：
 *   autoUpdate   自动更新频率（见 FREQ_*）
 *   cacheSamples 是否把官方样张缓存到本地（换离线也能做滑动对比，代价约 50 MB）
 */
public final class Prefs {

    private static final String FILE = "settings";

    // ---- 自动更新频率 ----
    public static final String FREQ_OPEN = "open";     // 每次打开
    public static final String FREQ_1D = "1d";
    public static final String FREQ_3D = "3d";
    public static final String FREQ_5D = "5d";
    public static final String FREQ_1W = "1w";
    public static final String FREQ_MANUAL = "manual"; // 手动

    /**
     * 界面上按这个顺序显示（文案在 `R.array.settings_freq_labels`）。
     *
     * 键留在代码里、文案进资源：键是逻辑（swhichAutoSync 要按它判断间隔），
     * 文案是会改的东西，两者混在一张表里最容易改错行。
     */
    public static final String[] FREQ_KEYS = {
            FREQ_OPEN, FREQ_1D, FREQ_3D, FREQ_5D, FREQ_1W, FREQ_MANUAL
    };

    private static final String K_FREQ = "auto_update";
    private static final String K_LAST = "last_sync_ms";
    private static final String K_CACHE = "cache_samples";
    private static final String K_CACHE_AT = "cache_at_ms";

    private static final long DAY = 24L * 60 * 60 * 1000;

    private Prefs() {}

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    // ---------------------------------------------------------- 自动更新

    /**
     * 上次抓详情用的接口语言。语言一变（比如系统语言从英文切成中文），
     * 已缓存的简介还是旧语言的，必须整体重抓 —— 见 MainActivity 的 doPreload。
     */
    public static String detailLang(Context c) {
        return sp(c).getString("detail_lang", "");
    }

    /**
     * 是否已经成功拉过一次官方目录。
     *
     * 用来判断「是不是第一次用」—— 不能看本地库条数，因为库里恒有 3 条
     * 25 周年专题（Db.onCreate 的 seedAnniv 先写入），条数永远不为 0。
     */
    public static boolean hasCatalog(Context c) {
        return sp(c).getLong(K_LAST, 0L) > 0;
    }

    public static void setDetailLang(Context c, String lang) {
        sp(c).edit().putString("detail_lang", lang).apply();
    }

    public static String freq(Context c) {
        return sp(c).getString(K_FREQ, FREQ_1D);
    }

    public static void setFreq(Context c, String key) {
        sp(c).edit().putString(K_FREQ, key).apply();
    }

    public static long lastSync(Context c) {
        return sp(c).getLong(K_LAST, 0L);
    }

    public static void markSynced(Context c) {
        sp(c).edit().putLong(K_LAST, System.currentTimeMillis()).apply();
    }

    /**
     * 现在该不该自动同步。
     *
     * 返回 false 的情形：
     *   · 设为「手动」
     *   · 间隔还没到
     *   · 本次启动已经同步过（sessionSynced，避免同一会话里反复拉）
     */
    public static boolean shouldAutoSync(Context c, boolean sessionSynced) {
        String f = freq(c);
        if (FREQ_MANUAL.equals(f)) return false;
        if (sessionSynced) return false;
        long last = lastSync(c);
        if (last == 0L) return true;                 // 从没同步过
        if (FREQ_OPEN.equals(f)) return true;        // 每次打开
        long gap = System.currentTimeMillis() - last;
        return gap >= intervalMs(f);
    }

    /** 距离下次自动同步还有多久；已到期或手动返回 0。 */
    public static long intervalMs(String key) {
        if (FREQ_1D.equals(key)) return DAY;
        if (FREQ_3D.equals(key)) return 3 * DAY;
        if (FREQ_5D.equals(key)) return 5 * DAY;
        if (FREQ_1W.equals(key)) return 7 * DAY;
        return 0L;                                   // open / manual
    }

    public static String lastSyncText(Context c) {
        long t = lastSync(c);
        if (t == 0L) return c.getString(R.string.common_never_synced);
        java.text.SimpleDateFormat f =
                new java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault());
        return f.format(new java.util.Date(t));
    }

    // ---------------------------------------------------------- 搜索历史

    private static final String K_HISTORY = "search_history";
    private static final int HISTORY_MAX = 12;
    /** 用换行分隔存一个字符串 —— 条目少，不值得为此再开一张表。 */
    private static final String SEP = "\n";

    public static List<String> history(Context c) {
        String s = sp(c).getString(K_HISTORY, "");
        List<String> out = new java.util.ArrayList<>();
        if (s == null || s.isEmpty()) return out;
        for (String p : s.split(SEP)) {
            if (!p.trim().isEmpty()) out.add(p);
        }
        return out;
    }

    /** 记一条搜索。重复的提到最前，超出上限丢最旧的。 */
    public static void pushHistory(Context c, String kw) {
        if (kw == null) return;
        String k = kw.trim();
        if (k.isEmpty()) return;
        List<String> h = history(c);
        h.remove(k);
        h.add(0, k);
        while (h.size() > HISTORY_MAX) h.remove(h.size() - 1);
        sp(c).edit().putString(K_HISTORY, String.join(SEP, h)).apply();
    }

    public static void removeHistory(Context c, String kw) {
        List<String> h = history(c);
        h.remove(kw);
        sp(c).edit().putString(K_HISTORY, String.join(SEP, h)).apply();
    }

    public static void clearHistory(Context c) {
        sp(c).edit().remove(K_HISTORY).apply();
    }

    // ---------------------------------------------------------- 离线样张

    public static boolean cacheSamples(Context c) {
        return sp(c).getBoolean(K_CACHE, true);   // 默认开：第二次打开详情直接走本地，不再等网络
    }

    public static void setCacheSamples(Context c, boolean on) {
        sp(c).edit().putBoolean(K_CACHE, on).apply();
    }

    public static void markCacheRun(Context c) {
        sp(c).edit().putLong(K_CACHE_AT, System.currentTimeMillis()).apply();
    }

    // ---------------------------------------------------------- 触感

    private static final String K_HAPTIC = "haptic_on";
    private static final String K_HAPTIC_LEVEL = "haptic_level";

    public static boolean hapticOn(Context c) {
        return sp(c).getBoolean(K_HAPTIC, true);   // 默认开：触感是这轮的主要体验点
    }

    public static void setHapticOn(Context c, boolean on) {
        sp(c).edit().putBoolean(K_HAPTIC, on).apply();
    }

    public static int hapticLevel(Context c) {
        int v = sp(c).getInt(K_HAPTIC_LEVEL, 1);
        return v < 0 ? 0 : (v > 2 ? 2 : v);
    }

    public static void setHapticLevel(Context c, int level) {
        int v = level < 0 ? 0 : (level > 2 ? 2 : level);
        sp(c).edit().putInt(K_HAPTIC_LEVEL, v).apply();
    }

    // ---------------------------------------------------------- 外观（深浅色）

    /** 外观档位。系统只在 Android 12+ 提供"只改本应用"的能力（见 applyAppearance）。 */
    public static final int LOOK_FOLLOW = 0;
    public static final int LOOK_LIGHT = 1;
    public static final int LOOK_DARK = 2;

    private static final String K_LOOK = "appearance";

    public static int appearance(Context c) {
        int v = sp(c).getInt(K_LOOK, LOOK_FOLLOW);
        return v < 0 ? LOOK_FOLLOW : (v > LOOK_DARK ? LOOK_DARK : v);
    }

    public static void setAppearance(Context c, int v) {
        int k = v < 0 ? LOOK_FOLLOW : (v > LOOK_DARK ? LOOK_DARK : v);
        sp(c).edit().putInt(K_LOOK, k).apply();
    }

    /** 本进程上一次真正下发过的档位；-1 = 还没下发过。 */
    private static int lookApplied = -1;

    // ---------------------------------------------------------- 语言

    /**
     * 语言档位。
     *
     * `LANG_FOLLOW` = 跟随系统。其余是强制指定。
     *
     * 【为什么不用 Android 13 的 per-app language】
     * `LocaleManager.setApplicationLocales()` 是 33+ 才有的 API，本应用 minSdk 26。
     * 用它就得写两套：33+ 走系统机制、26~32 自己包一层 Context。
     * 而且 AGP 还需要额外的 `generateLocaleConfig` 配置。
     *
     * 这里统一走**自己包 Context**（见 {@link Lang#wrap}）：
     * 26~34 行为一致，不依赖系统版本，也不用维护两套路径。
     * 代价：切换后要重建 Activity 才生效 —— 反正改语言的瞬间本来就要重建。
     */
    public static final int LANG_FOLLOW = 0;
    public static final int LANG_ZH = 1;      // 简体中文
    public static final int LANG_EN = 2;
    public static final int LANG_JA = 3;
    public static final int LANG_ZH_TW = 4;   // 繁體中文（台灣／香港／澳門）

    private static final String K_LANG = "app_language";

    public static int language(Context c) {
        int v = sp(c).getInt(K_LANG, LANG_FOLLOW);
        return (v < LANG_FOLLOW || v > LANG_ZH_TW) ? LANG_FOLLOW : v;
    }

    public static void setLanguage(Context c, int v) {
        int k = (v < LANG_FOLLOW || v > LANG_ZH_TW) ? LANG_FOLLOW : v;
        sp(c).edit().putInt(K_LANG, k).apply();
    }

    /**
     * 把外观偏好下发给系统（只在 Android 12+ 有效）。
     *
     * 为什么不用 `getApplicationNightMode()` 反查：那是 API 34 才有的方法，
     * 本项目 compileSdk 34 的 android.jar 里就没有（javap 验过），所以偏好由我们自己存，
     * 系统只负责"执行"。
     *
     * 每进程只下发一次（`lookApplied` 守卫）：`setApplicationNightMode` 会触发 Activity 重建，
     * 不守卫的话每次 init 都可能再触发一次。
     */
    public static void applyAppearance(Context c) {
        if (c == null || android.os.Build.VERSION.SDK_INT < 31) return;
        final int want = appearance(c);
        if (lookApplied == want) return;
        lookApplied = want;
        try {
            android.app.UiModeManager um =
                    (android.app.UiModeManager) c.getApplicationContext()
                            .getSystemService(Context.UI_MODE_SERVICE);
            if (um == null) return;
            um.setApplicationNightMode(want == LOOK_LIGHT
                    ? android.app.UiModeManager.MODE_NIGHT_NO
                    : (want == LOOK_DARK
                            ? android.app.UiModeManager.MODE_NIGHT_YES
                            : android.app.UiModeManager.MODE_NIGHT_AUTO));
        } catch (Throwable ignored) {
            // 个别 ROM 没实现：忽略，界面继续按系统走
        }
    }

    // ============================================================ 检查更新

    // 三个字段分别在不同线程读写（UI 判断红点、后台线程写结果），
    // 这里都用 apply() 异步落盘 —— 不需要 commit 的同步开销。
    // 缓存存的是 5 个字符串而不是序列化对象：SharedPreferences 本来就是干这个的，
    // 序列化反而多一层要维护的格式。

    public static long updaterLastCheck(Context c) {
        return sp(c).getLong("updater_last_check", 0L);
    }

    public static void setUpdaterLastCheck(Context c, long t) {
        sp(c).edit().putLong("updater_last_check", t).apply();
    }

    /** 上次检查发现的新版；没有新版时存的是空串。 */
    public static void setUpdaterCached(Context c, Updater.Info info) {
        android.content.SharedPreferences.Editor e = sp(c).edit();
        if (info == null) {
            e.putString("updater_tag", "").apply();
            return;
        }
        e.putString("updater_tag", info.tag)
                .putString("updater_name", info.name)
                .putString("updater_notes", info.notes)
                .putString("updater_apk_url", info.apkUrl)
                .putString("updater_apk_name", info.apkName)
                .putString("updater_page_url", info.pageUrl)
                .putLong("updater_apk_bytes", info.apkBytes)
                .apply();
    }

    /**
     * 读回上次缓存的新版信息。
     *
     * 没有缓存、或缓存的 tag 已经不比当前版本新（用户升级过了）时返回 null ——
     * 这一步很关键：用户装完新版再打开，红点必须自己消失。
     */
    public static Updater.Info updaterCached(Context c) {
        android.content.SharedPreferences p = sp(c);
        String tag = p.getString("updater_tag", "");
        if (tag.isEmpty()) return null;
        if (!Updater.isNewer(c, tag)) return null;

        Updater.Info info = new Updater.Info();
        info.tag = tag;
        info.name = p.getString("updater_name", tag);
        info.notes = p.getString("updater_notes", "");
        info.apkUrl = p.getString("updater_apk_url", "");
        info.apkName = p.getString("updater_apk_name", "");
        info.pageUrl = p.getString("updater_page_url", Updater.RELEASES_PAGE);
        info.apkBytes = p.getLong("updater_apk_bytes", 0L);
        return info;
    }

    /** 用户点过「稍后」的版本号，同一个版本不再主动弹。 */
    public static String updaterSkipTag(Context c) {
        return sp(c).getString("updater_skip_tag", "");
    }

    public static void setUpdaterSkipTag(Context c, String tag) {
        sp(c).edit().putString("updater_skip_tag", tag == null ? "" : tag).apply();
    }
}
