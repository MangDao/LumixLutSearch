package io.github.lumixlut.search;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.TextView;

/**
 * 会打断的底部提示条 —— 替掉系统 {@code Toast}。
 *
 * 【为什么要自己做一个】
 * 系统的 `Toast.show()` 是**排队**的：连续调三次，用户得等前面两条播放完才看到第三条。
 * 收藏/取消收藏是连点操作，点两下要等两三秒才看到第二次反馈，体验很差。
 *
 * 【打断行为】
 * 新消息到来时，旧条**立即**开始淡出（120ms），不等它自然结束；新条同时滑入。
 * 两条在空间上叠在同一位置，视觉上是「替换」而不是「排队」。
 *
 * 【为什么用 Handler 而不是 View.postDelayed】
 * **这一条是踩过坑的**：第一版用 `tv.postDelayed(hide, stay)`，结果提示条
 * 永远不消失（2026-12-07 实机发现，那条「Vintage Blues 已下载」挂在屏幕上不走）。
 * 原因是 `View.postDelayed` 依赖 View 的 attach 状态和它自己的消息队列，
 * 在 Activity 正在重建、或 View 被移出父容器的时机调用，Runnable 会被丢进
 * 一个「等 attach 再跑」的队列——而那个 View 可能永远不会再 attach。
 *
 * 改用主线程 Handler 就干净了：定时任务和 View 生命周期解耦，
 * 到点一定执行，执行时再判断 View 还在不在（不在就直接返回）。
 */
public final class Toast2 {

    private static final long MIN_SHOW = 1600;
    private static final long MAX_SHOW = 4000;
    private static final long IN_MS = 180;
    private static final long OUT_MS = 120;

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    /** 当前这条（一个 App 同时只有一条在显示）。 */
    private static TextView current;
    /** 当前这条的隐藏任务，打断时要取消掉，否则旧任务会把新条误判成「该隐藏」。 */
    private static Runnable currentHide;

    private Toast2() { }

    public static void show(Activity host, String msg) {
        show(host, msg, null);
    }

    /**
     * 显示一条提示，指定挂在哪个容器里。
     *
     * **为什么需要指定容器**：详情页是个 {@code Dialog}，它有自己的 Window，
     * 层级比 Activity 高。往 Activity 的 `android.R.id.content` 里塞提示条，
     * 会被 Dialog 整个盖住——用户完全看不见（2026-12-07 实机发现）。
     * 这种情况要传 Dialog 自己的根容器。
     *
     * @param overlayHost 为 null 时退回 Activity 的 content
     */
    public static void show(Activity host, String msg, ViewGroup overlayHost) {
        if (host == null || msg == null || msg.isEmpty()) return;
        if (host.isFinishing() || host.isDestroyed()) return;

        ViewGroup root = (overlayHost != null) ? overlayHost : findOverlayHost(host);
        if (root == null) return;

        // ---- 打断上一条 ----
        // 先取消它的定时任务：否则它的 hide 到点后会看到 current 已经不是自己，
        // 但那时代码路径上还会把 current 置空，把新条一起带走。
        cancelCurrent();

        // 旧条不立刻 removeView，而是原地淡出：立刻移除看起来像闪了一下就没了。
        // 留给它 120ms 自己走完再移除。
        if (current != null && current.getParent() != null) {
            final TextView dying = current;
            dying.animate().cancel();
            dying.animate().alpha(0f).translationY(dp(host, 10))
                    .setDuration(OUT_MS).start();
            MAIN.postDelayed(() -> removeFromParent(dying), OUT_MS + 20);
        }

        // ---- 新条 ----
        final TextView tv = build(host, msg);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        lp.bottomMargin = dp(host, 96);
        lp.leftMargin = dp(host, 24);
        lp.rightMargin = dp(host, 24);
        root.addView(tv, lp);

        current = tv;
        tv.setAlpha(0f);
        tv.setTranslationY(dp(host, 16));
        tv.animate().alpha(1f).translationY(0f)
                .setDuration(IN_MS).setInterpolator(new DecelerateInterpolator()).start();

        long stay = Math.min(MAX_SHOW, MIN_SHOW + msg.length() * 45L);
        Runnable hide = () -> {
            // 已经不是当前条就不管（被新条顶替了）
            if (current != tv) return;
            current = null;
            currentHide = null;
            tv.animate().alpha(0f).translationY(dp(host, 10))
                    .setDuration(OUT_MS).start();
            MAIN.postDelayed(() -> removeFromParent(tv), OUT_MS + 20);
        };
        currentHide = hide;
        MAIN.postDelayed(hide, stay);
    }

    /** 取消当前条的定时任务并立刻移除它（Activity 销毁或强制清理时用）。 */
    private static void cancelCurrent() {
        if (currentHide != null) {
            MAIN.removeCallbacks(currentHide);
            currentHide = null;
        }
    }

    private static void removeFromParent(View v) {
        if (v.getParent() instanceof ViewGroup) {
            ((ViewGroup) v.getParent()).removeView(v);
        }
    }

    private static TextView build(Activity host, String msg) {
        TextView tv = new TextView(host);
        tv.setText(msg);
        tv.setTextSize(13.5f);
        tv.setTextColor(0xFFFFFFFF);
        tv.setTypeface(Ui.medium());
        tv.setPadding(dp(host, 18), dp(host, 11), dp(host, 18), dp(host, 11));
        tv.setMaxLines(3);
        tv.setGravity(Gravity.CENTER);
        tv.setBackground(Ui.round(0xE6323232, Ui.R_BTN, host, null));
        tv.setElevation(dp(host, 6));
        tv.setClickable(false);
        tv.setFocusable(false);
        return tv;
    }

    /**
     * 找一个能盖在内容之上的容器。
     *
     * `android.R.id.content` 是 Activity 内容区的 FrameLayout，铺满且在最上层；
     * 直接往 decorView 塞会被状态栏/导航栏的布局裁掉。
     */
    private static ViewGroup findOverlayHost(Activity host) {
        View content = host.findViewById(android.R.id.content);
        if (content instanceof ViewGroup) return (ViewGroup) content;
        View decor = host.getWindow().getDecorView();
        return (decor instanceof ViewGroup) ? (ViewGroup) decor : null;
    }

    private static int dp(Activity host, float v) {
        return Math.round(v * host.getResources().getDisplayMetrics().density);
    }

    /** Activity 销毁时清掉引用，避免持有已销毁的 Activity。 */
    public static void detach(Activity host) {
        cancelCurrent();
        current = null;
    }

    /**
     * 带进度百分比的提示条（下载 APK 用）。
     *
     * 和普通提示条的区别：
     *   - 不自动消失（时长由 `finish()` 决定）
     *   - 不走 120ms 打断逻辑：它自己就是「当前条」，反复 set 只更新文字
     *
     * 为什么不用系统进度条/对话框：下载 20MB 要几十秒，
     * 但用户不需要盯着——弹一个能边下边看的细条，比锁屏对话框友好。
     */
    public static Progress showProgress(Activity host, String label) {
        final Progress p = new Progress(host, label);
        p.start();
        return p;
    }

    /** 进度提示条句柄。 */
    public static final class Progress {
        private final Activity host;
        private final String label;
        private TextView tv;

        Progress(Activity host, String label) {
            this.host = host;
            this.label = label;
        }

        void start() {
            if (host.isFinishing() || host.isDestroyed()) return;
            ViewGroup root = findOverlayHost(host);
            if (root == null) return;

            cancelCurrent();
            if (current != null && current.getParent() != null) {
                removeFromParent(current);
            }

            tv = build(host, label + " 0%");
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
            lp.bottomMargin = dp(host, 96);
            lp.leftMargin = dp(host, 24);
            lp.rightMargin = dp(host, 24);
            root.addView(tv, lp);

            current = tv;
            tv.setAlpha(0f);
            tv.setTranslationY(dp(host, 16));
            tv.animate().alpha(1f).translationY(0f)
                    .setDuration(IN_MS).setInterpolator(new DecelerateInterpolator()).start();
        }

        /** 更新进度百分比。 */
        public void set(int pct) {
            if (tv == null) return;
            tv.setText(label + " " + Math.max(0, Math.min(100, pct)) + "%");
        }

        /** 收尾：换成一句结果，然后按普通提示条那样自动消失。 */
        public void finish(String result) {
            if (tv == null) return;
            final TextView t = tv;
            tv = null;
            // 交还给普通提示条逻辑：换文案 + 排一个定时隐藏
            show(host, result);
            removeFromParent(t);
        }
    }
}
