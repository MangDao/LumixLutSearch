package io.github.lumixlut.search;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 检查更新 —— 面向从 GitHub 下载 APK 的用户。
 *
 * 【为什么需要】
 * 这个 App 没有应用商店渠道，用户是从 Releases 页面手动下 APK 装的。
 * 装完之后如果没有主动去 GitHub 看，就永远不知道自己用的是旧版
 * （实测 v2.5.1 还有 224 次下载，那些人可能都停在旧版）。
 *
 * 【设计取舍】
 * - **启动时静默查**，一天最多一次：不打扰、不耗流量、不卡启动
 * - 发现新版**不弹窗**，只在「关于」旁边放个红点：用户自己决定看不看
 * - 用户点进去才弹卡片，看得到版本号和更新说明，再决定下不下
 * - 下载走 App 内：直接拉 APK 到 cache 目录，然后拉起系统安装器
 *
 * 【为什么不用 GitHub 的 /releases/latest】
 * 那个接口返回的是「最新的非 prerelease 非 draft」，语义正好。
 * 但它是**未鉴权请求，每小时 60 次/IP** —— 对单个 App 实例来说
 * 一天一次绰绰有余，不会触发限流。
 *
 * 【版本比较】
 * 比的是 versionName 里数字的部分（"3.1.2" → [3,1,2]），逐段比大小。
 * 不用 versionCode 是因为 Release 的 tag 里只有 versionName，
 * 而对不上 versionCode 的话就得额外维护一张映射表，不值当。
 */
public final class Updater {

    /** Releases 最新版接口。 */
    private static final String API_LATEST =
            "https://api.github.com/repos/MangDao/LumixLutSearch/releases/latest";

    /** 手动下载页（API 失败时兜底，以及「在浏览器打开」用）。 */
    public static final String RELEASES_PAGE =
            "https://github.com/MangDao/LumixLutSearch/releases/latest";

    /** 一天最多查一次。 */
    private static final long CHECK_INTERVAL_MS = 24L * 60 * 60 * 1000;

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final ExecutorService POOL = Executors.newSingleThreadExecutor();

    private Updater() { }

    /** 检查结果。 */
    public static final class Info {
        public String tag = "";          // v3.2
        public String name = "";         // 可读标题
        public String notes = "";        // Release 正文（markdown，这里按纯文本显示）
        public String apkUrl = "";       // APK 直链，可能为空
        public String apkName = "";
        public long apkBytes = 0;
        public String pageUrl = RELEASES_PAGE;
    }

    public interface Callback {
        /** 有新版时回调；没有新版或出错时传 null（静默）。 */
        void onResult(Info newer);
    }

    /**
     * 启动时调用：静默检查，有新版才回调。
     *
     * @param force true = 用户手动点的「检查更新」，忽略 24 小时节流
     */
    public static void check(final Activity host, final boolean force, final Callback cb) {
        if (!force && System.currentTimeMillis() - Prefs.updaterLastCheck(host) < CHECK_INTERVAL_MS) {
            // 节流窗口内：不查网络，但把上次存的结果还给调用方
            // （这样「红点」在重启后仍然在，不用等下一次真查）
            Info cached = Prefs.updaterCached(host);
            cb.onResult(cached);
            return;
        }

        POOL.execute(() -> {
            Info info = null;
            try {
                info = fetch();
            } catch (Throwable ignored) {
                // 网络失败一律静默：查更新失败不该打扰用户
            }
            final Info result = info;
            MAIN.post(() -> {
                if (host.isFinishing() || host.isDestroyed()) return;
                Prefs.setUpdaterLastCheck(host, System.currentTimeMillis());
                if (result == null) {
                    // 出错：不清掉旧结果，避免红点意外消失
                    cb.onResult(null);
                    return;
                }
                boolean newer = isNewer(host, result.tag);
                Info toShow = newer ? result : null;
                Prefs.setUpdaterCached(host, toShow);
                cb.onResult(toShow);
            });
        });
    }

    /** 拉 GitHub Releases 最新版。 */
    private static Info fetch() throws Exception {
        // 先走 API：能拿到更新说明和 APK 直链，信息最全
        String json = null;
        try {
            json = Downloader.httpGet(API_LATEST, null);
        } catch (Throwable ignored) {
            // 网络异常：往下走 HTML 兜底
        }

        if (json == null || json.isEmpty() || json.contains("\"message\"")) {
            // API 失败（最常见是限流 403）—— 退回读 HTML。
            // HTML 里能抓到 tag，但拿不到更新说明和附件直链。
            // 对用户来说「有没有新版」是核心，其他都能点进页面看，所以值得降级。
            return fetchFromHtml();
        }

        JSONObject o = new JSONObject(json);
        Info info = new Info();
        info.tag = o.optString("tag_name", "");
        info.name = o.optString("name", info.tag);
        info.notes = o.optString("body", "");
        info.pageUrl = o.optString("html_url", RELEASES_PAGE);

        // 优先挑 .apk 附件；没有就退回 Release 页面让用户自己找
        JSONArray assets = o.optJSONArray("assets");
        if (assets != null) {
            for (int i = 0; i < assets.length(); i++) {
                JSONObject a = assets.getJSONObject(i);
                String n = a.optString("name", "");
                if (n.toLowerCase().endsWith(".apk")) {
                    info.apkUrl = a.optString("browser_download_url", "");
                    info.apkName = n;
                    info.apkBytes = a.optLong("size", 0);
                    break;
                }
            }
        }
        if (info.tag.isEmpty()) return fetchFromHtml();
        return info;
    }

    /**
     * API 不可用时的兜底：从 Releases 页面的 HTML 里抠版本号。
     *
     * 【为什么不用 API 配额】
     * 未鉴权的 GitHub API 是 **每小时 60 次 / IP**。在家用宽带下这够，
     * 但同一个出口 IP 后面可能挂着一堆人（校园网、公司、运营商 NAT），
     * 实测就被刷到 403 了。HTML 页面没有这个限制，代价是只能拿到 tag。
     *
     * 【抓什么】
     * `/releases/latest` 会 302 到 `/releases/tag/vX.Y`，
     * 页面里到处是 `releases/tag/vX.Y` 这个字符串，取第一个就是最新版。
     */
    private static Info fetchFromHtml() {
        try {
            String html = Downloader.httpGet(RELEASES_PAGE, null);
            if (html == null || html.isEmpty()) return null;
            java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile("releases/tag/([vV]?[0-9]+(?:\\.[0-9]+)+)")
                    .matcher(html);
            if (!m.find()) return null;
            Info info = new Info();
            info.tag = m.group(1);
            // 没有附件直链 → 走「前往下载页」，用户自己在页面里点
            info.name = info.tag;
            info.pageUrl = RELEASES_PAGE;
            return info;
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * 版本号比较：把 "v3.1.2" 这类字符串里的数字段逐个比。
     *
     * 不用 versionCode：Release tag 里只有 versionName，没有 versionCode，
     * 硬要比就得维护一张 tag→code 的映射表，改一次忘一次。
     */
    static boolean isNewer(android.content.Context c, String remoteTag) {
        if (remoteTag == null || remoteTag.isEmpty()) return false;
        return compare(split(remoteTag), split(appVersion(c))) > 0;
    }

    private static int[] split(String v) {
        // 去掉 v / V 前缀，只留数字和点
        String s = v.trim().replaceAll("^[vV]", "");
        // 只取第一段连续的数字和点（防止 tag 里有 "-rc1" 之类）
        int end = 0;
        while (end < s.length() && (Character.isDigit(s.charAt(end)) || s.charAt(end) == '.')) end++;
        s = s.substring(0, end);
        if (s.isEmpty()) return new int[]{0};
        String[] parts = s.split("\\.");
        int[] out = new int[parts.length];
        for (int i = 0; i < parts.length; i++) {
            try { out[i] = Integer.parseInt(parts[i]); } catch (Exception e) { out[i] = 0; }
        }
        return out;
    }

    private static int compare(int[] a, int[] b) {
        int n = Math.max(a.length, b.length);
        for (int i = 0; i < n; i++) {
            int x = i < a.length ? a[i] : 0;
            int y = i < b.length ? b[i] : 0;
            if (x != y) return x > y ? 1 : -1;
        }
        return 0;
    }

    static String appVersion(android.content.Context c) {
        try {
            return c.getPackageManager()
                    .getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "0";
        }
    }

    // ============================================================ 展示

    /**
     * 弹「发现新版本」卡片。
     *
     * 不做成阻塞式对话框：用户可以点外面关掉，不下载也没关系。
     */
    public static void showDialog(final Activity host, final Info info) {
        LinearLayout col = Ui.col(host);
        col.setPadding(dp(host, 22), dp(host, 20), dp(host, 22), dp(host, 8));

        col.addView(Ui.h1(host, host.getString(R.string.update_title)));

        TextView ver = Ui.sub(host, host.getString(R.string.update_ver_fmt,
                info.tag, appVersion(host)));
        ver.setPadding(0, dp(host, 6), 0, 0);
        col.addView(ver);

        // 更新说明：只取前面一段，太长的话下面放「查看完整说明」
        String notes = cleanNotes(info.notes);
        if (!notes.isEmpty()) {
            TextView body = Ui.text(host, notes, 12.5f, Ui.TEXT_SUB, false);
            body.setLineSpacing(dp(host, 3), 1f);
            body.setPadding(0, dp(host, 12), 0, 0);
            body.setMaxLines(12);
            body.setEllipsize(android.text.TextUtils.TruncateAt.END);
            col.addView(body);
        }

        if (info.apkBytes > 0) {
            TextView size = Ui.sub(host, host.getString(R.string.update_size_fmt,
                    String.format(java.util.Locale.US, "%.1f",
                            info.apkBytes / 1048576.0)));
            size.setPadding(0, dp(host, 8), 0, 0);
            col.addView(size);
        }

        final android.app.Dialog dlg = new android.app.Dialog(host);
        dlg.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);

        LinearLayout sheet = Ui.col(host);
        sheet.setBackground(Ui.roundTop(Ui.CARD, 20f, host));
        sheet.addView(col);

        // 按钮区
        LinearLayout bar = Ui.row(host);
        bar.setPadding(dp(host, 22), dp(host, 10), dp(host, 22), dp(host, 18));

        TextView later = Ui.ghostBtn(host, host.getString(R.string.update_later));
        later.setBackground(Ui.rippleCard(host, Ui.R_BTN, Ui.LINE));
        later.setOnClickListener(v -> dlg.dismiss());
        bar.addView(later, Ui.lpWeight(1f));

        TextView go = new TextView(host);
        go.setText(info.apkUrl.isEmpty()
                ? host.getString(R.string.update_open_page)
                : host.getString(R.string.update_download_now));
        go.setTextSize(14f);
        go.setTextColor(Ui.ON_ACCENT);
        go.setTypeface(Ui.medium());
        go.setGravity(Gravity.CENTER);
        go.setPadding(dp(host, 16), dp(host, 11), dp(host, 16), dp(host, 11));
        go.setBackground(Ui.ripple(Ui.ACCENT, 0x33FFFFFF, Ui.R_BTN, host, null));
        LinearLayout.LayoutParams gp = Ui.lpWeight(1f);
        gp.leftMargin = dp(host, 10);
        go.setOnClickListener(v -> {
            dlg.dismiss();
            if (info.apkUrl.isEmpty()) {
                openInBrowser(host, info.pageUrl);
            } else {
                downloadAndInstall(host, info);
            }
        });
        bar.addView(go, gp);
        sheet.addView(bar);

        android.widget.FrameLayout root = new android.widget.FrameLayout(host);
        View scrim = new View(host);
        scrim.setBackgroundColor(host.getColor(R.color.scrim));
        scrim.setOnClickListener(v -> dlg.dismiss());
        root.addView(scrim, new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        android.widget.FrameLayout.LayoutParams slp = new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.gravity = Gravity.BOTTOM;
        root.addView(sheet, slp);
        dlg.setContentView(root);

        android.view.Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        }
        dlg.show();
    }

    /** Release 正文里有 markdown 标记，这里粗粗清一下，纯文本显示。 */
    private static String cleanNotes(String md) {
        if (md == null) return "";
        String s = md;
        // GitHub 的 Release 正文里会混进 HTML 实体（最常见是 &#8203; 零宽空格，
        // 从编辑器粘贴时带进来的）。不处理的话界面上会直接显示成 "&#8203;" 字样
        // —— 实机截图确认过（2026-12-07 v3.0.0 的说明第一行）。
        s = s.replace("&#8203;", "").replace("&nbsp;", " ")
                .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
                .replace("&quot;", "\"").replace("&#39;", "'");
        // 剩下的数字实体（&#xxx;）统一清掉：这些通常是看不见的格式字符，
        // 强行解码反而可能渲染成方块，不如直接删。
        s = s.replaceAll("&#\\d+;", "");
        s = s.replaceAll("&[a-zA-Z]+;", "");            // 剩下的命名实体也删掉
        s = s.replaceAll("(?m)^#{1,6}\\s*", "");       // 标题
        s = s.replaceAll("\\*\\*(.+?)\\*\\*", "$1");   // 粗体
        s = s.replaceAll("`(.+?)`", "$1");             // 行内代码
        s = s.replaceAll("\\[(.+?)\\]\\((.+?)\\)", "$1"); // 链接
        s = s.replaceAll("(?m)^[-*]\\s+", "· ");        // 列表
        s = s.replaceAll("\\n{3,}", "\n\n");           // 多余空行
        return s.trim();
    }

    private static void openInBrowser(Activity host, String url) {
        try {
            host.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            Toast2.show(host, host.getString(R.string.update_no_browser));
        }
    }

    /**
     * 下载 APK 并拉起系统安装器。
     *
     * 【下载到哪】
     * `getExternalCacheDir()/update/`。放 cache 目录不需要任何存储权限，
     * 系统清理时自动回收，也不污染「下载」文件夹。
     *
     * 【安装】
     * Android 8+ 必须用 FileProvider 给安装器授权，不能直接传 file:// URI
     * （会抛 FileUriExposedException）。FileProvider 的声明在 manifest 里。
     *
     * 第一次安装会弹「允许安装未知应用」，这是系统行为，无法绕过。
     */
    public static void downloadAndInstall(final Activity host, final Info info) {
        final Toast2.Progress bar = Toast2.showProgress(host,
                host.getString(R.string.update_downloading));

        POOL.execute(() -> {
            File dir = new File(host.getExternalCacheDir(), "update");
            if (!dir.exists() && !dir.mkdirs()) {
                MAIN.post(() -> {
                    bar.finish(host.getString(R.string.update_dl_failed));
                    openInBrowser(host, info.pageUrl);
                });
                return;
            }
            // 文件名用 tag 命名，避免不同版本互相覆盖
            File out = new File(dir, "LUT-Search-" + info.tag + ".apk");
            boolean ok = false;
            try {
                ok = download(info.apkUrl, out, pct -> MAIN.post(() -> bar.set(pct)));
            } catch (Throwable ignored) {
            }

            final boolean success = ok;
            MAIN.post(() -> {
                if (host.isFinishing() || host.isDestroyed()) return;
                bar.finish(success
                        ? host.getString(R.string.update_dl_done)
                        : host.getString(R.string.update_dl_failed));
                if (success) {
                    install(host, out);
                } else {
                    // 下载失败就退回浏览器，至少用户还能手动下
                    openInBrowser(host, info.pageUrl);
                }
            });
        });
    }

    private interface Progress { void on(int pct); }

    private static boolean download(String url, File out, Progress cb) throws Exception {
        HttpURLConnection c = null;
        InputStream in = null;
        FileOutputStream fo = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            // GitHub 的 assets 会 302 到 objects.githubusercontent.com，必须跟随
            c.setInstanceFollowRedirects(true);
            c.setConnectTimeout(20000);
            c.setReadTimeout(30000);
            c.setRequestProperty("User-Agent", "LumixLutSearch-Updater");
            c.setRequestProperty("Accept", "application/octet-stream");
            c.connect();

            int code = c.getResponseCode();
            if (code != 200) return false;

            long total = c.getContentLengthLong();
            in = c.getInputStream();
            fo = new FileOutputStream(out);
            byte[] buf = new byte[16384];
            long done = 0;
            int n;
            int lastPct = -1;
            while ((n = in.read(buf)) > 0) {
                fo.write(buf, 0, n);
                done += n;
                if (total > 0) {
                    int pct = (int) (done * 100 / total);
                    if (pct != lastPct) {
                        lastPct = pct;
                        cb.on(pct);
                    }
                }
            }
            fo.flush();
            return out.length() > 0;
        } finally {
            if (fo != null) try { fo.close(); } catch (Exception ignored) { }
            if (in != null) try { in.close(); } catch (Exception ignored) { }
            if (c != null) c.disconnect();
        }
    }

    /** 拉起系统安装器。 */
    static void install(Activity host, File apk) {
        try {
            // 用自己写的 UpdateFileProvider，不引 androidx（见它的类注释）
            Uri uri = UpdateFileProvider.uriFor(host, apk);
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(uri, "application/vnd.android.package-archive");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            host.startActivity(i);
        } catch (Throwable t) {
            Toast2.show(host, host.getString(R.string.update_install_failed,
                    String.valueOf(t.getMessage())));
            openInBrowser(host, RELEASES_PAGE);
        }
    }

    private static int dp(Activity host, float v) {
        return Math.round(v * host.getResources().getDisplayMetrics().density);
    }
}
