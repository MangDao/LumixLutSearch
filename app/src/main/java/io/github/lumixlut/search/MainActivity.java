package io.github.lumixlut.search;

import android.util.Log;
import android.util.TypedValue;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.app.ProgressDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * LUMIX Lab 社区 LUT 浏览器。
 *
 * 结构：
 *   底部 4 个 Tab —— 发现 / 排行 / 筛选 / 我的
 *   顶部搜索框 → SearchActivity（历史 / 热词 / 分组结果）
 *   详情弹窗带官方样张滑动对比
 *   下载走官方接口，落盘到公共「下载/LUMIX_LUT/」
 *
 * 筛选维度【全部是服务端真实字段】，无文本推断：
 *   题材 genre_code（movie/still）· 格调 photo_style · 国家 countries
 * 下载量是真实字段；创作者榜是由下载量求和得到的【派生】数据，界面里已标注。
 */
public class MainActivity extends Activity {
    /**
     * 应用内语言切换的入口。
     *
     * 必须在 super 之前把 base 包一层，`getString()` / 布局才会走选定语言。
     * 见 {@link Lang#wrap} 的注释（为什么不用 API 33 的 per-app locale）。
     */
    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(Lang.wrap(base));
    }



    private static final int TAB_DISCOVER = 0;
    private static final int TAB_RANK = 1;
    private static final int TAB_FILTER = 2;
    private static final int TAB_MINE = 3;

    /** 搜索页回传选中项的请求码。 */
    private static final int REQ_SEARCH = 1001;
    /** 详情页里「用自己的照片试这条 LUT」 */
    private static final int REQ_DETAIL_PHOTO = 1002;
    /** 「我的收藏」里点了某条 → 回传 code，在这里打开同款详情弹层。 */
    private static final int REQ_FAVORITES = 1004;

    /** 详情页加号点了之后，等着回填的对比控件和 LUT code */
    private CompareView pendingCompareView;
    private String pendingLutCode;

    private Store store;
    private final ExecutorService pool = Executors.newFixedThreadPool(3);
    private final Handler ui = new Handler(Looper.getMainLooper());

    private FrameLayout host;
    private LinearLayout tabBar;
    private final List<View> tabViews = new ArrayList<>();
    private final List<TextView> tabLabels = new ArrayList<>();
    /** 「我的」tab 上的更新红点（发现新版时显示）。 */
    private View updateDot;

    /**
     * 本页当前绑定的语言档位。
     *
     * 和 Prefs 里的实时值比对：不一致就说明用户在设置页改过语言，
     * onResume 里要 recreate()。放在字段里而不是每次读系统 locale，
     * 是因为「跟随系统」档位下系统 locale 可能和实际生效的不一致。
     */
    private int boundLang = Prefs.LANG_FOLLOW;

    /**
     * 本次重建是不是因为切换了语言。
     *
     * 静态字段 —— recreate() 会造一个新实例，只有 static 能跨实例传信息。
     * 用「标志位 + 用完即清」的模式：onCreate 里读一次就复位，
     * 这样切语言只影响紧随其后的那一次重建，不会漏到别的场景。
     */
    private static boolean rebuiltForLang = false;
    /** 每个 tab 的选中指示条（2dp 高），跟 tabLabels 一一对应。 */
    private final List<View> tabIndicators = new ArrayList<>();
    private int tab = TAB_DISCOVER;

    /** 发现页当前题材过滤："" = 全部，"movie" / "still"。就地切换，不再跳到「筛选」tab。 */
    private String discoverGenre = "";
    /** 发现页热门网格容器；切换题材时原地重绘这块，不动滚动位置。 */
    private LinearLayout hotGrid;
    private final List<TextView> segChips = new ArrayList<>();
    private final List<String> segGenres = new ArrayList<>();

    private ProgressBar bar;
    private TextView barText;

    /** 当前筛选条件（多选）。 */
    private final Store.Filter filter = new Store.Filter();
    private final List<Lut> shown = new ArrayList<>();

    /** 首页「按格调浏览」是否展开。收起时只显示前 6 个。 */
    private boolean stylesExpanded = true;
    /** 发现页重建计数：旧的一次性填充任务见到新 token 就放弃，避免往已废弃的视图里加东西。 */
    private int discoverToken;

    public MainActivity() {}

    // ============================================================ 生命周期

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.init(this);
        boundLang = Prefs.language(this);   // 记下本页绑定的语言，供 onResume 比对
        ImageLoader.get().warmUp();   // 提前把图片域名的 DNS/TLS 打通              // 配色来自 colors.xml，必须在建视图之前
        store = new Store(this);
        ImageLoader.init(this);
        setContentView(buildRoot());

        // Seeded anniversary entries exist before the first successful catalog sync.
        if (!Prefs.hasCatalog(this)) {
            showFirstRun();
        } else {
            // 不清空 rebuiltForLang —— buildDiscover 里还要用它决定分帧还是同步。
            // 改为在 showTab 之后清（见下方），保证整个首次建视图期间都读得到。
            boolean skip = rebuiltForLang;
            showTab(TAB_DISCOVER, skip);
            rebuiltForLang = false;
            maybeAutoSync();
        }

        // 静默查更新：一天最多一次，有新版本才在「我的」上挂红点，不弹窗。
        // 这个 App 没有应用商店渠道，用户不主动去 GitHub 看就永远不知道有新版。
        checkUpdateSilently();
    }

    /**
     * 启动时的静默检查。
     *
     * 三个刻意为之的取舍：
     *   1. **不弹窗** —— 用户刚打开 App 就想用，弹「发现新版本」很烦
     *   2. 只在「我的」tab 上放个小红点，想更新的人自己会去找
     *   3. 失败完全不提示 —— 查更新失败不影响用户当前要做的事
     *
     * `Updater.check` 内部有 24 小时节流，所以这里可以直接每次启动都调。
     */
    private void checkUpdateSilently() {
        Updater.check(this, false, info -> {
            if (isFinishing() || isDestroyed()) return;
            updateDot.setVisibility(info != null ? View.VISIBLE : View.GONE);
            if (info != null && tab == TAB_MINE) {
                // 正好在「我的」页：重建一次让副标题显示新版号
                dropTab(TAB_MINE);
                showTab(TAB_MINE);
            }
        });
    }

    /** 用浏览器打开外部链接（25 周年专题的「更多」/ 素材来源）。 */
    private void openUrl(String url) {
        try {
            startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,
                    android.net.Uri.parse(url)));
        } catch (Exception e) {
            toast(getString(R.string.anniv_dl_fail));
        }
    }

    private int dp(float v) { return Ui.dp(this, v); }

    private View buildRoot() {
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);

        host = new FrameLayout(this);
        root.addView(host, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // 进度条（预载/补齐时用）
        LinearLayout barBox = Ui.col(this);
        barBox.setPadding(dp(16), dp(2), dp(16), dp(2));
        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setVisibility(View.GONE);
        barBox.addView(bar, Ui.lpMatch());
        barText = Ui.sub(this, "");
        barText.setVisibility(View.GONE);
        barBox.addView(barText);
        root.addView(barBox);

        root.addView(buildTabBar());
        return root;
    }

    private View buildTabBar() {
        tabBar = Ui.row(this);
        tabBar.setBackgroundColor(Ui.CARD);
        tabBar.setPadding(0, dp(6), 0, dp(6));

        View top = Ui.divider(this);
        LinearLayout wrap = Ui.col(this);
        wrap.addView(top);
        wrap.addView(tabBar);

        String[] names = {
                getString(R.string.tab_discover), getString(R.string.tab_rank),
                getString(R.string.tab_filter), getString(R.string.tab_mine),
        };
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            // 编辑入口插在「我的」前面，让「我的」落在最右
            if (i == names.length - 1) {
                tabBar.addView(buildEditEntryCell(), Ui.lpWeight(1f));
            }
            LinearLayout cell = Ui.col(this);
            cell.setGravity(Gravity.CENTER);
            // 触控目标 ≥ 48dp；原来那排「●」圆点看着像未读标记，其实什么都不表示，已经去掉
            cell.setMinimumHeight(dp(52));
            cell.setPadding(0, dp(8), 0, dp(6));

            TextView lb = Ui.text(this, names[i], 12f, Ui.TEXT_SUB, false);
            lb.setGravity(Gravity.CENTER);

            if (i == TAB_MINE) {
                // 「我的」文字右上角挂一个红点：发现新版时显示，其余时候 GONE。
                // 用 FrameLayout 包一层而不是直接加在 cell 里 —— cell 是竖排的
                // （文字在上、指示条在下），直接加会变成第三行，把 tab 撑高。
                FrameLayout lbWrap = new FrameLayout(this);
                lbWrap.addView(lb, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
                updateDot = new View(this);
                updateDot.setBackground(Ui.round(Ui.RANK_TOP, 4f, this, null));
                FrameLayout.LayoutParams dp2 = new FrameLayout.LayoutParams(dp(7), dp(7));
                dp2.gravity = Gravity.TOP | Gravity.END;
                dp2.setMargins(0, dp(2), dp(-3), 0);
                updateDot.setLayoutParams(dp2);
                updateDot.setVisibility(View.GONE);
                lbWrap.addView(updateDot);
                cell.addView(lbWrap);
            } else {
                cell.addView(lb);
            }

            View ind = new View(this);
            ind.setBackgroundColor(Ui.ACCENT);
            LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(18), dp(2));
            ip.topMargin = dp(6);
            cell.addView(ind, ip);
            ind.setAlpha(0f);                       // 选中时才显形，替代原来的圆点
            tabIndicators.add(ind);

            tabLabels.add(lb);
            // 触感放在点击回调里：showTab 也被冷启动/同步完成调用，那些路径不该震
            cell.setOnClickListener(v -> { Ui.tick(v); showTab(idx); });
            tabBar.addView(cell, Ui.lpWeight(1f));
        }

        return wrap;
    }

    /**
     * 编辑器入口。不在上面那套 tab 索引里（showTab 只认 0..3），
     * 点一下直接开编辑器，用强调色和普通 tab 区分开。
     */
    private View buildEditEntryCell() {
        LinearLayout editCell = Ui.col(this);
        editCell.setGravity(Gravity.CENTER);
        editCell.setMinimumHeight(dp(52));
        editCell.setPadding(0, dp(8), 0, dp(6));
        TextView editLabel = Ui.text(this, getString(R.string.tab_edit), 12f, Ui.TEXT_SUB, false);
        editLabel.setGravity(Gravity.CENTER);
        editCell.addView(editLabel);
        View editInd = new View(this);
        editInd.setBackgroundColor(Ui.ACCENT);
        LinearLayout.LayoutParams eip = new LinearLayout.LayoutParams(dp(18), dp(2));
        eip.topMargin = dp(6);
        editCell.addView(editInd, eip);
        editInd.setAlpha(0f);
        editCell.setOnClickListener(v -> {
            Ui.tick(v);
            startActivity(new android.content.Intent(this,
                    io.github.lumixlut.edit.EditActivity.class));
        });
        return editCell;
    }

    /**
     * 让某个 Tab 缓存失效，下次切过去时重建。
     *
     * 【为什么不能直接 tabViews.set(idx, null)】
     * tabViews 是按需增长的：启动只建了「发现」，size 就是 1。
     * 这时 set(2, null) 直接抛 IndexOutOfBoundsException ——
     * 点首页的「视频 / 照片 / 全部」正好走到这条路径，必崩。
     * 先把列表补到够长，再置空。
     */
    // UI thread only. Delayed skeletons and results share the same request version.
    private long rankVersion, filterVersion;

    private void dropTab(int idx) {
        if (idx == TAB_RANK) rankVersion++;
        if (idx == TAB_FILTER) filterVersion++;
        while (tabViews.size() <= idx) tabViews.add(null);
        tabViews.set(idx, null);
    }

    /** 切 Tab。每个 Tab 的内容按需构建，切回来不重建（省得丢滚动位置）。 */
    private void showTab(int idx) {
        showTab(idx, false);
    }

    /**
     * @param skipAnim true = 不做淡入，直接显示。
     *                 语言切换重建时传 true —— 用户本来就在这页，
     *                 再淡入一次等于把「变了几个字」演成「页面重新加载」。
     */
    private void showTab(int idx, boolean skipAnim) {
        rankVersion++;
        filterVersion++;
        tab = idx;
        while (tabViews.size() <= idx) tabViews.add(null);

        if (tabViews.get(idx) == null) {
            View v;
            switch (idx) {
                case TAB_RANK: v = buildRank(); break;
                case TAB_FILTER: v = buildFilterTab(); break;
                case TAB_MINE: v = buildMine(); break;
                default: v = buildDiscover(); break;
            }
            tabViews.set(idx, v);
        }

        host.removeAllViews();
        host.addView(tabViews.get(idx), new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        // 切 Tab 不再硬切：内容淡入 + 8dp 上移
        if (skipAnim) Ui.showInstant(tabViews.get(idx));
        else Ui.fadeInUp(tabViews.get(idx), 0);

        for (int i = 0; i < tabLabels.size(); i++) {
            boolean on = (i == idx);
            tabLabels.get(i).setTextColor(on ? Ui.ACCENT : Ui.TEXT_SUB);
            tabLabels.get(i).setTypeface(on ? Ui.medium() : Typeface.create(Typeface.DEFAULT, Typeface.NORMAL));
            if (i < tabIndicators.size()) {
                View ind = tabIndicators.get(i);
                ind.animate().alpha(on ? 1f : 0f).setDuration(160).start();
            }
        }
        // 排行/筛选页需要现算数据
        if (idx == TAB_RANK) loadRank();
        if (idx == TAB_FILTER) runFilterQuery();
    }

    /** 切到指定 Tab 并带上筛选条件（首页点分类时用）。 */
    private void gotoFilterWith(Store.Filter f) {
        filter.keyword = f.keyword;
        filter.genres.clear();   filter.genres.addAll(f.genres);
        filter.styles.clear();   filter.styles.addAll(f.styles);
        filter.countries.clear();filter.countries.addAll(f.countries);
        filter.creator = f.creator;
        filter.sort = f.sort;
        dropTab(TAB_FILTER);   // 强制重建，让 chip 反映新条件
        showTab(TAB_FILTER);
    }

    // ============================================================ 发现

    private View buildDiscover() {
        ScrollView sv = new ScrollView(this);
        LinearLayout col = Ui.col(this);
        col.setPadding(dp(16), dp(12), dp(16), dp(24));
        sv.addView(col);

        // 搜索入口
        LinearLayout search = Ui.row(this);
        search.setBackground(Ui.round(Ui.CARD, 22f, this, Ui.LINE));
        // 上下的 15dp 让整行落到 48dp，正好是可点区域的下限（原来 11dp 只有 ~40dp）
        search.setPadding(dp(14), dp(15), dp(14), dp(15));
        search.addView(Ui.icon(this, R.drawable.ic_search, 16f, Ui.TEXT_SUB), Ui.lpWrap());
        TextView hint = Ui.text(this, getString(R.string.search_hint), 13.5f, Ui.TEXT_SUB, false);
        LinearLayout.LayoutParams hp = Ui.lpWeight(1f);
        hp.leftMargin = dp(9);
        search.addView(hint, hp);
        // 图标是纯装饰，无障碍文案挂到整行上，TalkBack 才不会把它念成一堆图形
        search.setContentDescription(getString(R.string.cd_search));
        search.setFocusable(true);
        search.setOnClickListener(v ->
                startActivityForResult(new Intent(this, SearchActivity.class), REQ_SEARCH));
        col.addView(search, Ui.lpMatch());

        // 题材分段控件：就地过滤下面的网格。
        // 原来这三个 chip 点了会跳到「筛选」tab（还带预设条件）——
        // 用户以为只是换个分类，结果被换了页面、丢了滚动位置，这是交互最别扭的一处。
        LinearLayout seg = Ui.segmentRail(this);
        LinearLayout.LayoutParams segLp = Ui.lpMatch();
        segLp.topMargin = dp(12);
        col.addView(seg, segLp);

        segChips.clear();
        segGenres.clear();
        addSeg(seg, "", getString(R.string.discover_seg_all_fmt, store.count()));
        addSeg(seg, "movie", getString(R.string.discover_seg_movie_fmt,
                store.countGenre("movie")));
        addSeg(seg, "still", getString(R.string.discover_seg_still_fmt,
                store.countGenre("still")));
        paintSeg();

        // 首屏只出上面这些 —— 搜索框和快捷 chips 已经能交互。
        // 下面这些内容（热门 8 张卡 + 13 个格调格 + 10 行创作者）放到第一帧之后再建：
        // 启动时少建 30 多个 View，白屏时间更短，数据一条不少。
        //
        // 【语言切换重建例外】直接同步建完。
        // 分帧的意义是"冷启动时让用户先看到能点的东西"；
        // 但切语言时用户就在这一页，分帧的结果是"内容先空一下再跳出来"，
        // 反而像卡了。实测重建总共只要 8ms，同步建完完全扛得住。
        if (rebuiltForLang) {
            fillDiscoverRest(col);
        } else {
            final int token = ++discoverToken;
            sv.post(() -> {
                if (token != discoverToken || isFinishing()) return;
                fillDiscoverRest(col);
            });
        }

        return sv;
    }

    /** 往分段控件里加一项。genre 为空串表示「全部」。 */
    private void addSeg(LinearLayout seg, final String genre, String label) {
        final TextView t = Ui.segmentItem(this, label, genre.equals(discoverGenre));
        t.setOnClickListener(v -> {
            Ui.tick(v);                                // 先给反馈：点已选中项也要有回应
            if (genre.equals(discoverGenre)) return;   // 已选中就不再重绘
            discoverGenre = genre;
            paintSeg();
            renderHot();                               // 原地换网格，不切 tab、不动滚动
        });
        segChips.add(t);
        segGenres.add(genre);
        seg.addView(t, Ui.lpWeight(1f));
    }

    /** 重画分段控件选中态（样式定义在 Ui.paintSegment，和排行页共用一份）。 */
    private void paintSeg() {
        for (int i = 0; i < segChips.size(); i++) {
            Ui.paintSegment(segChips.get(i), this, segGenres.get(i).equals(discoverGenre));
        }
    }

    /**
     * 重绘热门网格（按 discoverGenre 过滤）。
     *
     * 只清空 hotGrid 里的内容，不动外层 ScrollView —— 所以切换题材时滚动位置保持不变。
     * 「全部」显示下载量前 8；某一题材时放宽到 40，让用户真的能翻到东西。
     */
    private void renderHot() {
        if (hotGrid == null) return;
        hotGrid.removeAllViews();

        String g = discoverGenre.isEmpty() ? null : discoverGenre;
        List<Lut> hot = store.ranking(g == null ? 8 : 40, g);
        if (hot.isEmpty()) {
            TextView empty = Ui.sub(this, g == null
                    ? getString(R.string.discover_empty_lib)
                    : getString(R.string.discover_empty_genre));
            empty.setPadding(0, dp(8), 0, dp(8));
            hotGrid.addView(empty);
            return;
        }

        int screenW = getResources().getDisplayMetrics().widthPixels;
        int gap = dp(10);
        int cellW = (screenW - dp(32) - gap) / 2;
        int thumbH = cellW * 2 / 3;

        LinearLayout rowView = null;
        for (int i = 0; i < hot.size(); i++) {
            if (i % 2 == 0) {
                rowView = Ui.row(this);
                rowView.setGravity(Gravity.TOP);
                hotGrid.addView(rowView, Ui.lpMatch());
            }
            LinearLayout cell = hotCell(hot.get(i), cellW, thumbH);
            LinearLayout.LayoutParams cp = Ui.lpWeight(1f);
            cp.setMargins(i % 2 == 0 ? 0 : gap / 2, 0, i % 2 == 0 ? gap / 2 : 0, dp(10));
            rowView.addView(cell, cp);
        }
        if (hot.size() % 2 == 1 && rowView != null) {
            View pad = new View(this);
            LinearLayout.LayoutParams lp = Ui.lpWeight(1f);
            lp.leftMargin = gap / 2;
            rowView.addView(pad, lp);
        }
    }

    /** 发现页「首屏以下」的全部内容：热门推荐 / 格调 / 创作者 / 维护入口 / 页脚。 */
    private void fillDiscoverRest(LinearLayout col) {
        // ---- 松下 25 周年专题（松影俱乐部 lcid=113；不在 LUMIX Lab 目录里，见 Anniv25）----
        col.addView(Anniv25Ui.strip(this,
                () -> startActivity(new android.content.Intent(this, SongyingActivity.class))));

        // ---- 热门推荐：容器只建一次，切题材时只重绘里面这块 ----
        col.addView(Ui.sectionTitle(this, getString(R.string.discover_hot)));
        hotGrid = Ui.col(this);
        col.addView(hotGrid);
        renderHot();

        // ---- 格调分类宫格（可收起）----
        Map<String, int[]> styles = store.styleStats();
        final boolean hasStyles = !styles.isEmpty();

        LinearLayout styleHead = Ui.row(this);
        styleHead.addView(Ui.sectionTitle(this, getString(R.string.discover_styles)),
                Ui.lpWeight(1f));

        if (!hasStyles) {
            col.addView(styleHead);
            col.addView(Ui.sub(this, getString(R.string.discover_styles_empty)));
        } else {
            final int kCollapsedRows = 2;   // 收起时只留两行

            // 先建全部，收起/展开只切可见性 ——
            // 之前是重建整个 Tab，结果滚动位置被重置回顶部，
            // 用户点「收起」后反而看不到刚点的那个按钮了。
            final LinearLayout sgrid = Ui.col(this);
            final List<View> allRows = new ArrayList<>();
            final List<View> lastRowHolder = new ArrayList<>();
            LinearLayout cur = null;
            int n = 0;
            int total = 0;
            for (final Map.Entry<String, int[]> e : styles.entrySet()) {
                if ("?".equals(e.getKey())) continue;
                total++;
                if (n % 3 == 0) {
                    cur = Ui.row(this);
                    allRows.add(cur);
                    sgrid.addView(cur, Ui.lpMatch());
                }
                LinearLayout cell = Ui.col(this);
                cell.setGravity(Gravity.CENTER);
                cell.setBackground(Ui.round(Ui.CARD, Ui.R_CARD, this, Ui.LINE));
                cell.setPadding(dp(4), dp(12), dp(4), dp(12));

                TextView name = Ui.text(this, e.getKey(), 13.5f, Ui.TEXT, true);
                name.setGravity(Gravity.CENTER);
                name.setSingleLine(true);
                name.setEllipsize(TextUtils.TruncateAt.END);
                cell.addView(name, Ui.lpMatch());
                TextView cnt = Ui.text(this, getString(R.string.count_unit_fmt, String.valueOf(e.getValue()[0])), 11f, Ui.TEXT_SUB, false);
                cnt.setGravity(Gravity.CENTER);
                LinearLayout.LayoutParams cp = Ui.lpMatch();
                cp.topMargin = dp(3);
                cell.addView(cnt, cp);

                cell.setOnClickListener(v -> {
                    Store.Filter f = new Store.Filter();
                    f.styles.add(e.getKey());
                    gotoFilterWith(f);
                });

                LinearLayout.LayoutParams lp = Ui.lpWeight(1f);
                lp.setMargins(dp(3), dp(3), dp(3), dp(3));
                cur.addView(cell, lp);
                n++;
            }
            // 补齐最后一行（保持等宽）
            if (cur != null) {
                int rem = 3 - (n % 3);
                if (rem < 3) {
                    for (int i = 0; i < rem; i++) {
                        View pad = new View(this);
                        LinearLayout.LayoutParams lp = Ui.lpWeight(1f);
                        lp.setMargins(dp(3), dp(3), dp(3), dp(3));
                        cur.addView(pad, lp);
                    }
                }
            }

            final TextView styleHint = Ui.text(this,
                    getString(R.string.discover_styles_hint_fmt, total), 11f, Ui.TEXT_WEAK, false);
            styleHint.setGravity(Gravity.CENTER);
            styleHint.setPadding(0, dp(8), 0, 0);

            // 收起/展开：只换文字，箭头用一个矢量图标 setRotation(180) ——
            // 以前是「收起 ▲ / 展开 ▼」，▲▼ 是字符，换字体会大小不一。
            final TextView toggleLabel = Ui.text(this,
                    getString(stylesExpanded ? R.string.common_collapse : R.string.common_expand),
                    12.5f, Ui.ACCENT, true);
            final ImageView toggleChev = Ui.icon(this, R.drawable.ic_chevron_down, 13f, Ui.ACCENT);
            final LinearLayout toggle = Ui.row(this);
            toggle.setPadding(dp(8), dp(15), 0, dp(15));
            toggle.addView(toggleLabel, Ui.lpWrap());
            LinearLayout.LayoutParams chevLp = Ui.lpWrap();
            chevLp.leftMargin = dp(3);
            toggle.addView(toggleChev, chevLp);
            toggleChev.setRotation(stylesExpanded ? 180f : 0f);
            toggle.setContentDescription(getString(stylesExpanded
                    ? R.string.common_collapse : R.string.common_expand));
            styleHead.addView(toggle, Ui.lpWrap());
            col.addView(styleHead);
            col.addView(sgrid);
            col.addView(styleHint, Ui.lpMatch());

            // 初始与点击都用同一个函数，保证两边一致
            final Runnable apply = () -> {
                for (int i = 0; i < allRows.size(); i++) {
                    allRows.get(i).setVisibility(
                            stylesExpanded || i < kCollapsedRows ? View.VISIBLE : View.GONE);
                }
                styleHint.setVisibility(stylesExpanded ? View.GONE : View.VISIBLE);
                toggleLabel.setText(getString(stylesExpanded
                        ? R.string.common_collapse : R.string.common_expand));
                toggle.setContentDescription(getString(stylesExpanded
                        ? R.string.common_collapse : R.string.common_expand));
                toggleChev.animate().rotation(stylesExpanded ? 180f : 0f)
                        .setDuration(180).start();
            };
            apply.run();
            toggle.setOnClickListener(v -> {
                Ui.tick(v);
                stylesExpanded = !stylesExpanded;
                apply.run();      // 原地切换，不重建、不跳滚动位置
            });
        }

        // ---- 创作者榜已搬到「排行」页的「作者榜」----
        // 首页原来也放了一份（同一个 store.topCreators），但它被压在「按格调浏览」之后，
        // 又被一个 HAVING 类型 bug 打成空列表；搬过去之后还能就地按作者筛 LUT。

        // ---- 维护入口 ----
        col.addView(Ui.sectionTitle(this, getString(R.string.discover_lib_section)));
        LinearLayout ops = Ui.row(this);
        TextView bPre = Ui.ghostBtn(this, getString(R.string.discover_preload));
        bPre.setOnClickListener(v -> confirmPreload());
        TextView bEnr = Ui.ghostBtn(this, getString(R.string.discover_enrich));
        bEnr.setOnClickListener(v -> confirmEnrich());
        TextView bSty = Ui.ghostBtn(this, getString(R.string.discover_style_dist));
        bSty.setOnClickListener(v -> showStyles());
        ops.addView(bPre, Ui.lpWeight(1f));
        LinearLayout.LayoutParams o1 = Ui.lpWeight(1f); o1.leftMargin = dp(8);
        ops.addView(bEnr, o1);
        LinearLayout.LayoutParams o2 = Ui.lpWeight(1f); o2.leftMargin = dp(8);
        ops.addView(bSty, o2);
        col.addView(ops);

        TextView foot = Ui.text(this, "", 10f, Ui.TEXT_WEAK, false);
        foot.setText(getString(R.string.discover_foot_fmt, appVersion()));
        foot.setPadding(0, dp(16), 0, 0);
        col.addView(foot);
    }

    /**
     * 首页热门推荐的一格（两列竖排用）。
     *
     * 尺寸由调用方按屏幕宽算好传进来：宽度用 weight 自适应，
     * 高度按样张原始比例 3:2 由 cellW 推出，所以换屏也不会变形。
     */
    private LinearLayout hotCell(final Lut l, int cellW, int thumbH) {
        LinearLayout card = Ui.col(this);
        // 白卡 + 水波纹（原来卡片点下去毫无反馈，是廉价感的主要来源之一）
        card.setBackground(Ui.rippleCard(this, Ui.R_CARD, Ui.LINE));
        card.setElevation(dp(1.5f));
        card.setPadding(dp(8), dp(8), dp(8), dp(10));

        // 缩略图外面套一层：底下是骨架屏（灰块 + 扫光），图片到了再淡入盖上
        FrameLayout thumbBox = new FrameLayout(this);
        final Shimmer sk = new Shimmer(this).radius(10f);
        thumbBox.addView(sk, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        final ImageView iv = new ImageView(this);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        iv.setAlpha(0f);
        thumbBox.addView(iv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        card.addView(thumbBox, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, thumbH));

        final String path = l.thumbAfter.isEmpty() ? l.thumbPath : l.thumbAfter;
        if (!path.isEmpty()) {
            Bitmap hit = ImageLoader.get().peek(path);
            if (hit != null) {
                iv.setImageBitmap(hit);
                iv.setAlpha(1f);
                sk.setVisibility(View.GONE);
            } else {
                iv.setTag(path);
                ImageLoader.get().load(path, new ImageLoader.Callback() {
                    @Override public void onLoaded(Bitmap b) {
                        if (b != null && path.equals(iv.getTag())) {
                            iv.setImageBitmap(b);
                            iv.animate().alpha(1f).setDuration(220).start();
                            sk.animate().alpha(0f).setDuration(160)
                                    .withEndAction(() -> sk.setVisibility(View.GONE)).start();
                        }
                    }
                    @Override public void onFailed() {
                        // 图没了也别一直扫光，换成安静的空块
                        sk.animate().alpha(0f).setDuration(160)
                                .withEndAction(() -> sk.setVisibility(View.GONE)).start();
                    }
                });
            }
        } else {
            sk.setVisibility(View.GONE);
        }

        TextView t = Ui.h2(this, l.title.isEmpty() ? l.code : l.title);
        t.setTextSize(12.5f);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams tp = Ui.lpMatch();
        tp.topMargin = dp(7);
        card.addView(t, tp);

        String genreTxt = l.genreLabel(this);
        String meta = l.photoStyle.isEmpty() ? genreTxt
                : l.photoStyle + " · " + genreTxt;
        TextView m = Ui.text(this, meta, 10.5f, Ui.TEXT_SUB, false);
        m.setSingleLine(true);
        m.setEllipsize(TextUtils.TruncateAt.END);
        card.addView(m, Ui.lpMatch());

        LinearLayout d = Ui.stat(this, R.drawable.ic_download,
                Ui.compact(this, l.downloads), 10.5f, Ui.ACCENT, true);
        TextView dlText = Ui.statLabel(d);
        if (dlText != null) dlText.setTypeface(Ui.medium());
        card.addView(d, Ui.lpMatch());

        Ui.pressable(card, () -> showDetail(l));
        return card;
    }

    /** 格调总数（"?" 是没补齐的占位，不算）。 */
    private int countStyles(Map<String, int[]> m) {
        int n = 0;
        for (String k : m.keySet()) if (!"?".equals(k)) n++;
        return n;
    }

    // ============================================================ 排行（榜单）

    /** 榜单类型：LUT 榜 / 作者榜。两个榜共用一条分段控件切换。 */
    private static final int BOARD_LUT = 0;
    private static final int BOARD_CREATOR = 1;

    /** 骨架屏延迟：本地查询一般在 10ms 内，低于这个阈值不显示，免得闪一下。 */
    private static final long SKELETON_DELAY_MS = 120L;

    private ListView rankList;
    private LinearLayout rankSkeleton;
    private LinearLayout browseSkeleton;
    private LutCardAdapter rankAdapter;
    private CreatorAdapter creatorAdapter;
    private TextView rankEmpty;
    private final List<Lut> rankData = new ArrayList<>();
    private final List<Store.Creator> creatorData = new ArrayList<>();

    private int rankBoard = BOARD_LUT;
    private String rankGenre = "";
    /** 从作者榜点某位作者后，LUT 榜只看这个人；空串 = 不限。 */
    private static final int LUT_LIMIT = 200, CREATOR_LIMIT = 50;
    private String rankCreator = "";
    /** 作者胶囊上显示的名字（清除时一起清掉）。 */
    private String rankCreatorLabel = "";
    /** 排行页自己的筛选：只吃格调 / 国家（题材归分段控件，排序固定按下载量）。 */

    private LinearLayout rankGenreRail;
    private LinearLayout rankCondRow;
    private TextView rankSummary;
    private TextView rankBoardSegLut, rankBoardSegAuthor;
    private final List<TextView> rankGenreSegs = new ArrayList<>();
    private final List<String> rankGenreKeys = new ArrayList<>();

    private View buildRank() {
        LinearLayout col = Ui.col(this);
        col.setPadding(dp(16), dp(12), dp(16), 0);

        // 标题行：榜单 + 筛选入口（与「筛选」tab 的入口同款，48dp 触控）
        LinearLayout head = Ui.row(this);
        head.addView(Ui.h1(this, getString(R.string.rank_title)), Ui.lpWeight(1f));
        LinearLayout btnFilter = Ui.row(this);
        btnFilter.setPadding(dp(10), dp(15), 0, dp(15));
        btnFilter.addView(Ui.icon(this, R.drawable.ic_filter, 15f, Ui.ACCENT));
        TextView btnLabel = Ui.text(this, getString(R.string.filter_title), 13f, Ui.ACCENT, true);
        LinearLayout.LayoutParams blp = Ui.lpWrap();
        blp.leftMargin = dp(5);
        btnFilter.addView(btnLabel, blp);
        btnFilter.setContentDescription(getString(R.string.cd_filter));
        btnFilter.setOnClickListener(v -> openRankFilter());
        head.addView(btnFilter, Ui.lpWrap());
        col.addView(head);

        // 榜类型：LUT 榜 / 作者榜
        LinearLayout boardRail = Ui.segmentRail(this);
        rankBoardSegLut = Ui.segmentItem(this, getString(R.string.rank_board_lut),
                rankBoard == BOARD_LUT);
        rankBoardSegAuthor = Ui.segmentItem(this, getString(R.string.rank_board_creator),
                rankBoard == BOARD_CREATOR);
        rankBoardSegLut.setOnClickListener(v -> { Ui.tick(v); setRankBoard(BOARD_LUT); });
        rankBoardSegAuthor.setOnClickListener(v -> { Ui.tick(v); setRankBoard(BOARD_CREATOR); });
        boardRail.addView(rankBoardSegLut, Ui.lpWeight(1f));
        boardRail.addView(rankBoardSegAuthor, Ui.lpWeight(1f));
        LinearLayout.LayoutParams brl = Ui.lpMatch();
        brl.topMargin = dp(10);
        col.addView(boardRail, brl);

        // 题材分段：只有 LUT 榜用（作者榜是"人"的榜，按题材切会把榜首拆碎，所以隐藏）
        rankGenreRail = Ui.segmentRail(this);
        rankGenreSegs.clear();
        rankGenreKeys.clear();
        addRankGenre("", getString(R.string.common_all));
        addRankGenre("movie", getString(R.string.filter_genre_movie));
        addRankGenre("still", getString(R.string.filter_genre_still));
        paintRankGenres();
        LinearLayout.LayoutParams grl = Ui.lpMatch();
        grl.topMargin = dp(8);
        col.addView(rankGenreRail, grl);
        rankGenreRail.setVisibility(rankBoard == BOARD_LUT ? View.VISIBLE : View.GONE);

        // 生效中的条件：作者胶囊（可点掉）+ 一行摘要
        rankCondRow = Ui.row(this);
        rankCondRow.setPadding(0, dp(8), 0, 0);
        col.addView(rankCondRow, Ui.lpMatch());
        rankSummary = Ui.sub(this, "");
        rankSummary.setPadding(0, dp(6), 0, dp(8));
        col.addView(rankSummary, Ui.lpMatch());

        rankAdapter = new LutCardAdapter(this, rankData, true);
        creatorAdapter = new CreatorAdapter(this, creatorData);
        rankList = new ListView(this);
        rankList.setDivider(null);
        rankList.setAdapter(rankBoard == BOARD_LUT ? rankAdapter : creatorAdapter);
        rankList.setOnItemClickListener((p, v, pos, id) -> {
            if (rankBoard == BOARD_CREATOR) {
                if (pos < creatorData.size()) pickCreator(creatorData.get(pos));
            } else if (pos < rankData.size()) {
                showDetail(rankData.get(pos));
            }
        });
        col.addView(rankList, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        rankSkeleton = Ui.skeletonList(this, 7);
        col.addView(rankSkeleton, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // 空状态：一条都没有时给提示，而不是留一片空白
        rankEmpty = Ui.text(this, "", 13f, Ui.TEXT_SUB, false);
        rankEmpty.setGravity(Gravity.CENTER);
        rankEmpty.setPadding(0, dp(40), 0, 0);
        rankEmpty.setVisibility(View.GONE);
        col.addView(rankEmpty, Ui.lpMatch());

        // 先把条件行/摘要刷出来（不然要等 loadRank 回来才有字）
        refreshRankCondRow();
        rankSummary.setText(getString(rankBoard == BOARD_LUT
                ? R.string.rank_sort_lut : R.string.rank_sort_creator));
        return col;
    }

    /** 加一项题材。key 为空串表示「全部」。 */
    private void addRankGenre(final String key, String label) {
        final TextView t = Ui.segmentItem(this, label, key.equals(rankGenre));
        t.setOnClickListener(v -> {
            Ui.tick(v);
            if (key.equals(rankGenre)) return;   // 已选中不重查
            rankGenre = key;
            paintRankGenres();
            loadRank();
        });
        rankGenreSegs.add(t);
        rankGenreKeys.add(key);
        rankGenreRail.addView(t, Ui.lpWeight(1f));
    }

    private void paintRankGenres() {
        for (int i = 0; i < rankGenreSegs.size(); i++) {
            Ui.paintSegment(rankGenreSegs.get(i), this, rankGenreKeys.get(i).equals(rankGenre));
        }
    }

    /** 切榜类型：换适配器 + 显隐题材分段 + 重查。 */
    private void setRankBoard(int board) {
        if (rankBoard == board && rankList != null) return;
        rankBoard = board;
        Ui.paintSegment(rankBoardSegLut, this, board == BOARD_LUT);
        Ui.paintSegment(rankBoardSegAuthor, this, board == BOARD_CREATOR);
        if (rankGenreRail != null) {
            rankGenreRail.setVisibility(board == BOARD_LUT ? View.VISIBLE : View.GONE);
        }
        if (rankList != null) {
            rankList.setAdapter(board == BOARD_LUT ? rankAdapter : creatorAdapter);
        }
        loadRank();
    }

    /** 点作者：就地切到 LUT 榜，只看这个人（不跳走，排行页状态全留着）。 */
    private void pickCreator(Store.Creator k) {
        if (k == null || k.code.isEmpty()) return;
        rankCreator = k.code;
        rankCreatorLabel = k.name.isEmpty() ? k.code : k.name;
        setRankBoard(BOARD_LUT);
    }

    /** 重画"生效中的条件"那一行：作者胶囊可点掉。 */
    private void refreshRankCondRow() {
        if (rankCondRow == null) return;
        rankCondRow.removeAllViews();
        // 作者胶囊只描述「LUT 榜只看谁」；停在作者榜时它不生效，就别摆出来误导
        if (rankCreator.isEmpty() || rankBoard != BOARD_LUT) return;
        final TextView chip = Ui.text(this,
                getString(R.string.rank_only_fmt,
                        rankCreatorLabel.isEmpty() ? rankCreator : rankCreatorLabel),
                11.5f, Ui.ACCENT, true);
        chip.setPadding(dp(12), dp(7), dp(12), dp(7));
        chip.setBackground(Ui.round(Ui.ACCENT_SOFT, 16f, this, null));
        chip.setOnClickListener(v -> {
            rankCreator = "";
            rankCreatorLabel = "";
            refreshRankCondRow();
            loadRank();
        });
        rankCondRow.addView(chip, Ui.lpWrap());
    }

    /** 摘要：命中多少 + 当前筛选条件，让用户知道这是"筛过的榜"。 */
    private void refreshRankSummary(boolean empty) {
        if (rankSummary == null) return;
        StringBuilder sb = new StringBuilder();
        if (rankBoard == BOARD_LUT) {
            sb.append(empty ? getString(R.string.rank_hit_none)
                    : getString(R.string.rank_hit_fmt, rankData.size(), LUT_LIMIT))
                    .append(getString(R.string.rank_note_lut));
        } else {
            sb.append(empty ? getString(R.string.rank_hit_none)
                    : getString(R.string.rank_creators_fmt, creatorData.size(), CREATOR_LIMIT))
                    .append(getString(R.string.rank_note_creator));
        }
        if (!filter.styles.isEmpty()) {
            sb.append(getString(R.string.rank_style_fmt, join(filter.styles)));
        }
        if (!filter.countries.isEmpty()) {
            sb.append(getString(R.string.rank_country_fmt, join(filter.countries)));
        }
        rankSummary.setText(sb.toString());
    }

    private String join(List<String> xs) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < xs.size(); i++) {
            if (i > 0) sb.append("/");
            sb.append(xs.get(i));
        }
        return sb.toString();
    }

    /** 排行页的筛选入口：复用筛选弹层，但隐藏「排序」（榜固定按下载量）。 */
    private void openRankFilter() {
        Store.Filter cur = new Store.Filter();
        cur.styles.addAll(filter.styles);
        cur.countries.addAll(filter.countries);
        if (!rankGenre.isEmpty()) cur.genres.add(rankGenre);
        if (rankBoard == BOARD_LUT) cur.creator = rankCreator;
        FilterSheet.show(this, store, cur, false, false, f -> {
            filter.styles.clear();
            filter.styles.addAll(f.styles);
            filter.countries.clear();
            filter.countries.addAll(f.countries);
            loadRank();
        });
    }

    /**
     * 按当前状态查一次榜。
     *
     * 两个榜吃同一份筛选（题材 / 格调 / 国家）；作者榜按 creator_code 聚合，
     * 从作者榜点进某人时，LUT 榜再叠一个 creator 条件。
     */
    private void loadRank() {
        if (rankList == null) return;
        final int board = rankBoard;
        final Store.Filter f = new Store.Filter();
        if (!rankGenre.isEmpty()) f.genres.add(rankGenre);
        f.styles.addAll(filter.styles);
        f.countries.addAll(filter.countries);
        if (board == BOARD_LUT && !rankCreator.isEmpty()) f.creator = rankCreator;

        // 本地查询实测 9ms —— 直接显示骨架会闪一下，所以只在慢到值得等的时候才露出来
        final long version = ++rankVersion;
        final Runnable showSkeleton = () -> {
            if (activityClosed || version != rankVersion) return;
            if (rankSkeleton != null) {
                // 列表和骨架都吃 weight=1，不藏起来就各占一半（实测骨架被挤到下半屏）
                rankList.setVisibility(View.GONE);
                rankSkeleton.setVisibility(View.VISIBLE);
            }
        };
        ui.postDelayed(showSkeleton, SKELETON_DELAY_MS);
        pool.execute(() -> {
            if (board == BOARD_CREATOR) {
                final List<Store.Creator> r = store.topCreators(CREATOR_LIMIT, 1, f);
                postActive(() -> {
                    ui.removeCallbacks(showSkeleton);
                    if (activityClosed || version != rankVersion) return;
                    if (rankSkeleton != null) rankSkeleton.setVisibility(View.GONE);
                    creatorData.clear();
                    creatorData.addAll(r);
                    creatorAdapter.notifyDataSetChanged();
                    rankEmpty.setText(getString(R.string.rank_empty_creator));
                    applyRankState(r.isEmpty());
                });
            } else {
                final List<Lut> r = store.rankingBy(LUT_LIMIT, f);
                postActive(() -> {
                    ui.removeCallbacks(showSkeleton);
                    if (activityClosed || version != rankVersion) return;
                    if (rankSkeleton != null) rankSkeleton.setVisibility(View.GONE);
                    rankData.clear();
                    rankData.addAll(r);
                    rankAdapter.notifyDataSetChanged();
                    rankEmpty.setText(getString(rankCreator.isEmpty()
                            ? R.string.rank_empty_lut : R.string.rank_empty_lut_by_creator));
                    applyRankState(r.isEmpty());
                });
            }
        });
    }

    private void applyRankState(boolean empty) {
        if (rankEmpty != null) rankEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        if (rankList != null) rankList.setVisibility(empty ? View.GONE : View.VISIBLE);
        refreshRankCondRow();
        refreshRankSummary(empty);
    }

    // ============================================================ 筛选 Tab

    private TextView filterSummary;
    /** 摘要下面那行小字：条件与「排行」共用（只在真的有条件时显示）。 */
    private TextView filterSharedHint;
    private LinearLayout filterEmpty;
    private ListView browseList;
    private LutCardAdapter browseAdapter;

    private View buildFilterTab() {
        LinearLayout col = Ui.col(this);
        col.setPadding(dp(16), dp(12), dp(16), 0);

        LinearLayout head = Ui.row(this);
        TextView h = Ui.h1(this, getString(R.string.filter_title));
        head.addView(h, Ui.lpWeight(1f));
        // 「筛选条件 ▾」→ 漏斗图标 + 文字：漏斗比一个三角更能说明"点开是筛选面板"
        // 上下 15dp 是给触控留的（13sp 文字 + 30 = 48dp），视觉上看不出来
        LinearLayout btn = Ui.row(this);
        btn.setPadding(dp(10), dp(15), 0, dp(15));
        btn.addView(Ui.icon(this, R.drawable.ic_filter, 15f, Ui.ACCENT));
        TextView btnLabel = Ui.text(this, getString(R.string.filter_tab_cond), 13f, Ui.ACCENT, true);
        LinearLayout.LayoutParams blp = Ui.lpWrap();
        blp.leftMargin = dp(5);
        btn.addView(btnLabel, blp);
        btn.setContentDescription(getString(R.string.cd_filter));
        btn.setOnClickListener(v -> FilterSheet.show(this, store, filter, f -> {
            filter.keyword = f.keyword;
            filter.genres.clear();    filter.genres.addAll(f.genres);
            filter.styles.clear();    filter.styles.addAll(f.styles);
            filter.countries.clear(); filter.countries.addAll(f.countries);
            filter.sort = f.sort;
            runFilterQuery();
        }));
        head.addView(btn, Ui.lpWrap());
        col.addView(head);

        filterSummary = Ui.sub(this, "");
        filterSummary.setPadding(0, dp(8), 0, 4);
        col.addView(filterSummary);

        // 一句话说清"为什么这里已经有条件了"：它和「排行」页共用同一个 Filter
        filterSharedHint = Ui.text(this, getString(R.string.filter_sum_shared_hint),
                10f, Ui.TEXT_WEAK, false);
        filterSharedHint.setPadding(0, 0, 0, dp(8));
        filterSharedHint.setVisibility(View.GONE);
        col.addView(filterSharedHint);

        // 空状态：0 结果时必须给出明确提示，不能只是一片空白
        filterEmpty = Ui.col(this);
        filterEmpty.setVisibility(View.GONE);
        filterEmpty.setPadding(0, dp(30), 0, 0);
        TextView et = Ui.body(this, getString(R.string.rank_empty_lut));
        et.setGravity(Gravity.CENTER);
        filterEmpty.addView(et, Ui.lpMatch());
        TextView es = Ui.text(this, getString(R.string.filter_tab_empty_hint),
                11.5f, Ui.TEXT_SUB, false);
        es.setGravity(Gravity.CENTER);
        es.setPadding(0, dp(8), 0, dp(16));
        filterEmpty.addView(es, Ui.lpMatch());
        TextView er = Ui.ghostBtn(this, getString(R.string.filter_tab_clear));
        er.setOnClickListener(v -> {
            filter.genres.clear();
            filter.styles.clear();
            filter.countries.clear();
            filter.creator = "";
            runFilterQuery();
        });
        filterEmpty.addView(er, Ui.lpMatch());
        col.addView(filterEmpty);

        browseAdapter = new LutCardAdapter(this, shown, false);
        browseList = new ListView(this);
        browseList.setDivider(null);
        browseList.setAdapter(browseAdapter);
        browseList.setOnItemClickListener((p, v, pos, id) -> {
            if (pos < shown.size()) showDetail(shown.get(pos));
        });
        col.addView(browseList, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        browseSkeleton = Ui.skeletonList(this, 7);
        col.addView(browseSkeleton, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return col;
    }

    private void runFilterQuery() {
        if (browseAdapter == null) return;
        final Store.Filter f = filter.copy();
        final long version = ++filterVersion;
        final Runnable showSkeleton = () -> {
            if (activityClosed || version != filterVersion) return;
            if (browseSkeleton != null) {
                browseList.setVisibility(View.GONE);
                browseSkeleton.setVisibility(View.VISIBLE);
            }
        };
        ui.postDelayed(showSkeleton, SKELETON_DELAY_MS);
        pool.execute(() -> {
            final List<Lut> r = store.query(f);
            postActive(() -> {
                ui.removeCallbacks(showSkeleton);
                if (activityClosed || version != filterVersion) return;
                if (browseSkeleton != null) browseSkeleton.setVisibility(View.GONE);
                shown.clear();
                shown.addAll(r);
                browseAdapter.notifyDataSetChanged();

                boolean empty = r.isEmpty();
                if (filterEmpty != null) {
                    filterEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
                }
                if (browseList != null) {
                    browseList.setVisibility(empty ? View.GONE : View.VISIBLE);
                }

                StringBuilder sb = new StringBuilder(getString(R.string.filter_sum_hit_fmt, r.size()));
                List<String> parts = new ArrayList<>();
                if (!f.genres.isEmpty()) {
                    parts.add(getString(R.string.filter_sum_genre_fmt, f.genres.size()));
                }
                if (!f.styles.isEmpty()) {
                    parts.add(getString(R.string.filter_sum_style_fmt, f.styles.size()));
                }
                if (!f.countries.isEmpty()) {
                    parts.add(getString(R.string.filter_sum_country_fmt, f.countries.size()));
                }
                if (!f.creator.isEmpty()) parts.add(getString(R.string.filter_sum_creator));
                if (!parts.isEmpty()) {
                    sb.append(getString(R.string.filter_sum_parts_fmt, String.join(" · ", parts)));
                }
                if (!f.keyword.isEmpty()) {
                    sb.append(getString(R.string.filter_sum_keyword_fmt, f.keyword));
                }
                filterSummary.setText(sb.toString());
                if (filterSharedHint != null) {
                    filterSharedHint.setVisibility(f.activeCount() > 0
                            ? View.VISIBLE : View.GONE);
                }
            });
        });
    }

    // ============================================================ 我的

    private View buildMine() {
        ScrollView sv = new ScrollView(this);
        LinearLayout col = Ui.col(this);
        col.setPadding(dp(16), dp(12), dp(16), dp(24));
        sv.addView(col);

        col.addView(Ui.h1(this, getString(R.string.mine_title)));

        col.addView(Ui.sectionTitle(this, getString(R.string.mine_section_content)));
        LinearLayout box = Ui.card(this);
        box.setPadding(dp(14), 0, dp(14), 0);
        addRow(box, getString(R.string.mine_downloads),
                getString(R.string.mine_downloads_sub_fmt, store.dlCount()),
                v -> startActivity(new Intent(this, DownloadsActivity.class)));
        box.addView(Ui.divider(this));
        int favN = store.favCount();
        addRow(box, getString(R.string.mine_favs),
                favN > 0 ? getString(R.string.mine_favs_sub_fmt, favN)
                        : getString(R.string.mine_favs_sub_empty),
                v -> startActivityForResult(
                        new Intent(this, FavoritesActivity.class), REQ_FAVORITES));
        box.addView(Ui.divider(this));
        // 语言快捷入口：不用进设置页、不用滚到底。
        // 副标题直接显示当前语言，一眼能看到「现在是什么」，点一下弹选择。
        addRow(box, getString(R.string.settings_lang_section),
                Lang.displayName(this, Prefs.language(this)),
                v -> showLangPicker());

        box.addView(Ui.divider(this));
        addRow(box, getString(R.string.mine_settings),
                getString(R.string.mine_settings_sub),
                v -> startActivity(new Intent(this, SettingsActivity.class)));
        col.addView(box);

        col.addView(Ui.sectionTitle(this, getString(R.string.mine_lib_section)));
        LinearLayout box2 = Ui.card(this);
        box2.setPadding(dp(14), dp(14), dp(14), dp(14));
        box2.addView(Ui.body(this, getString(R.string.mine_lib_state_fmt,
                store.count(), store.enrichedCount())));
        TextView sync = Ui.sub(this, getString(R.string.mine_sync_fmt,
                Prefs.lastSyncText(this)));
        sync.setPadding(0, dp(4), 0, 0);
        box2.addView(sync);
        TextView now = Ui.ghostBtn(this, getString(R.string.settings_sync_now));
        now.setOnClickListener(v -> manualSync());
        LinearLayout.LayoutParams np = Ui.lpMatch();
        np.topMargin = dp(12);
        box2.addView(now, np);
        col.addView(box2);

        col.addView(Ui.sectionTitle(this, getString(R.string.mine_about)));
        LinearLayout box3 = Ui.card(this);
        box3.setPadding(dp(14), dp(14), dp(14), dp(14));
        box3.addView(Ui.body(this, getString(R.string.app_name) + " " + appVersion()));
        TextView ab = Ui.text(this, getString(R.string.mine_about_body),
                11.5f, Ui.TEXT_SUB, false);
        ab.setPadding(0, dp(8), 0, 0);
        ab.setLineSpacing(dp(2), 1f);
        box3.addView(ab);
        col.addView(box3);

        return sv;
    }

    private void addRow(LinearLayout parent, String title, String sub, View.OnClickListener click) {
        LinearLayout r = Ui.row(this);
        r.setPadding(0, dp(14), 0, dp(14));
        LinearLayout mid = Ui.col(this);
        mid.addView(Ui.text(this, title, 14f, Ui.TEXT, true));
        TextView s = Ui.sub(this, sub);
        s.setPadding(0, dp(3), 0, 0);
        mid.addView(s);
        r.addView(mid, Ui.lpWeight(1f));
        r.addView(Ui.icon(this, R.drawable.ic_chevron_right, 18f, Ui.TEXT_WEAK), Ui.lpWrap());
        r.setOnClickListener(click);
        parent.addView(r, Ui.lpMatch());
    }

    /**
     * 「我的」页的语言快捷选择。
     *
     * 复用底部弹层的样式（和设置页的语言区一致），但用对话框更轻：
     * 只是选一个值，不需要整页。选完 recreate() 让本页按新语言重建。
     */
    /**
     * 语言选择弹层。
     *
     * 【为什么不用 AlertDialog.setSingleChoiceItems】
     * 那是系统原生单选列表：灰底、Material 圆点、全大写按钮，
     * 跟本应用这种自绘的浅色卡片风格完全不搭（2026-12-08 反馈）。
     * 所以照详情弹层的做法自己搭：底部面板 + 圆角 + 每项一张小卡。
     *
     * 交互：点某项 → 立即生效并关闭。不做「确定 / 取消」两步，
     * 因为选语言的结果马上能看到，没有需要二次确认的代价。
     */
    private void showLangPicker() {
        final int[] levels = {Prefs.LANG_FOLLOW, Prefs.LANG_ZH, Prefs.LANG_ZH_TW,
                Prefs.LANG_EN, Prefs.LANG_JA};
        final int cur = Prefs.language(this);

        final Dialog dlg = new Dialog(this);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout sheet = Ui.col(this);
        sheet.setBackground(Ui.roundTop(Ui.CARD, 22f, this));
        sheet.setPadding(dp(18), dp(8), dp(18), dp(18));

        // 顶部小横条（跟详情弹层同一个视觉语言）
        View handle = new View(this);
        handle.setBackground(Ui.round(Ui.LINE, 2f, this, null));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(dp(36), dp(4));
        hlp.gravity = Gravity.CENTER_HORIZONTAL;
        hlp.topMargin = dp(8);
        sheet.addView(handle, hlp);

        TextView title = Ui.h2(this, getString(R.string.settings_lang_section));
        LinearLayout.LayoutParams tlp = Ui.lpMatch();
        tlp.topMargin = dp(14);
        sheet.addView(title, tlp);

        TextView hint = Ui.sub(this, getString(R.string.lang_pick_hint));
        hint.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams hlp2 = Ui.lpMatch();
        hlp2.topMargin = dp(6);
        sheet.addView(hint, hlp2);

        // ---- 选项：每项一张卡，左侧语言名，右侧选中勾 ----
        for (int i = 0; i < levels.length; i++) {
            final int level = levels[i];
            final boolean on = level == cur;

            LinearLayout row = Ui.row(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(dp(52));
            row.setPadding(dp(14), 0, dp(14), 0);
            row.setBackground(on
                    ? Ui.round(Ui.ACCENT_SOFT, 14f, this, null)
                    : Ui.rippleCard(this, 14, Ui.LINE));

            TextView name = Ui.text(this, Lang.displayName(this, level),
                    14f, on ? Ui.ACCENT : Ui.TEXT, on);
            row.addView(name, Ui.lpWeight(1f));

            // 当前项右侧打勾；未选中的位置留空（不加占位，避免行高不同）
            if (on) {
                TextView mark = Ui.text(this, "✓", 16f, Ui.ACCENT, true);
                row.addView(mark);
            }

            row.setOnClickListener(v -> {
                Ui.tick(v);
                dlg.dismiss();
                if (Prefs.language(this) == level) return;
                Prefs.setLanguage(this, level);
                rebuiltForLang = true;      // 让新实例知道：别播淡入
                recreate();
            });

            LinearLayout.LayoutParams rlp = Ui.lpMatch();
            rlp.topMargin = dp(7);
            sheet.addView(row, rlp);
        }

        dlg.setContentView(sheet);
        dlg.show();
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
            dlg.getWindow().setGravity(Gravity.BOTTOM);
            dlg.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }

    /**
     * 简介按当前界面语言显示。
     *
     * 官方接口只有 zh-CN / ja / en，所以繁體中文档位拿到的是简体原文，
     * 这里在显示层转一遍（见 ZhTw 的注释）。其他语言原样返回。
     */
    private String overviewFor(String raw) {
        if (raw == null || raw.isEmpty()) return raw;
        return Prefs.language(this) == Prefs.LANG_ZH_TW ? ZhTw.toTw(raw) : raw;
    }

    private LinearLayout.LayoutParams chipLp() {
        LinearLayout.LayoutParams p = Ui.lpWrap();
        p.rightMargin = dp(8);
        p.bottomMargin = dp(8);
        return p;
    }

    // ============================================================ 首次引导

    /**
     * 首次引导。
     *
     * 【为什么不用 AlertDialog】
     * 引导页顶部要放一排语言选择 —— 外国用户如果系统语言不是中文/日文，
     * 靠「跟随系统」会看到英文（见 Lang.locale 的兜底），但万一他要的是别的，
     * 得在第一屏就能改。系统 AlertDialog 塞不进自定义控件，所以自绘。
     *
     * 语言切换后直接 recreate()，引导页会重新弹出（因为 firstRun 标记还没写）。
     */
    private void showFirstRun() {
        final Dialog dlg = new Dialog(this);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout box = Ui.col(this);
        box.setBackground(Ui.round(Ui.CARD, 20, this, null));
        int pad = dp(20);
        box.setPadding(pad, dp(18), pad, dp(14));

        // ---- 顶部语言选择（紧凑横排，四个档位）----
        LinearLayout langRow = Ui.row(this);
        final int[] levels = {Prefs.LANG_FOLLOW, Prefs.LANG_ZH, Prefs.LANG_ZH_TW,
                Prefs.LANG_EN, Prefs.LANG_JA};
        final int cur = Prefs.language(this);
        for (int i = 0; i < levels.length; i++) {
            final int level = levels[i];
            TextView seg = Ui.segmentItem(this, Lang.displayName(this, level), level == cur);
            seg.setMinimumHeight(dp(34));
            seg.setTextSize(11f);
            seg.setOnClickListener(v -> {
                Ui.tick(v);
                if (Prefs.language(this) == level) return;
                Prefs.setLanguage(this, level);
                dlg.dismiss();
                recreate();     // 重建后 showFirstRun 会再弹一次
            });
            LinearLayout.LayoutParams lp = Ui.lpWeight(1f);
            if (i > 0) lp.leftMargin = dp(4);
            langRow.addView(seg, lp);
        }
        box.addView(langRow);

        View gap = new View(this);
        box.addView(gap, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(14)));

        // ---- 标题 ----
        TextView title = Ui.h2(this, getString(R.string.firstrun_title));
        box.addView(title);

        // ---- 正文（可滚动：小屏上这段挺长）----
        TextView msg = Ui.body(this, getString(R.string.firstrun_message));
        msg.setLineSpacing(dp(2), 1f);
        msg.setPadding(0, dp(10), 0, 0);
        ScrollView sc = new ScrollView(this);
        sc.addView(msg);
        LinearLayout.LayoutParams scLp = Ui.lpMatch();
        scLp.height = 0;
        scLp.weight = 1f;
        box.addView(sc, scLp);

        // ---- 两个按钮 ----
        LinearLayout btns = Ui.row(this);
        btns.setPadding(0, dp(12), 0, 0);

        TextView quick = Ui.ghostBtn(this, getString(R.string.firstrun_quick));
        quick.setOnClickListener(v -> {
            Ui.tick(v);
            dlg.dismiss();
            doPreload(false);
        });
        LinearLayout.LayoutParams qlp = Ui.lpWeight(1f);
        qlp.rightMargin = dp(8);
        btns.addView(quick, qlp);

        TextView full = Ui.primaryBtn(this, getString(R.string.firstrun_full));
        full.setOnClickListener(v -> {
            Ui.tick(v);
            dlg.dismiss();
            doPreload(true);
        });
        btns.addView(full, Ui.lpWeight(1f));

        box.addView(btns);

        dlg.setContentView(box);
        dlg.setCancelable(false);
        dlg.show();
        // setLayout 必须在 show() 之后才生效（Window 在 show 前还没真正挂上）
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
            dlg.getWindow().setLayout(dp(320), ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }

    // ============================================================ 同步 / 补齐

    private void maybeAutoSync() {
        if (!Prefs.shouldAutoSync(this, false)) return;
        pool.execute(() -> {
            try {
                Api.Progress p = (attempt, waitMs, cause) -> { };
                int n = Syncer.syncCatalog(store, p, null);
                Prefs.markSynced(this);
                postActive(() -> {
                    if (activityClosed) return;
                    if (n > 0) toast(getString(R.string.sync_auto_done_fmt, n));
                    // 首页显示的数字要跟着更新
                    dropTab(TAB_DISCOVER);
                    if (tab == TAB_DISCOVER) showTab(TAB_DISCOVER);
                });
            } catch (Exception ignored) {
                // 自动更新静默失败，不打断用户
            }
        });
    }

    private volatile boolean activityClosed;

    private void postActive(Runnable action) {
        if (activityClosed) return;
        ui.post(() -> {
            if (!activityClosed && !isFinishing() && !isDestroyed()) action.run();
        });
    }

    private volatile ProgressDialog syncDialog;
    private java.util.concurrent.Future<?> syncWork;

    private DetailBatch loadDetails(ProgressDialog pd, Api.Progress retry, String lang,
                                    List<String> codes, int label, boolean barVisible) {
        return DetailBatch.run(store, codes, lang, retry, () -> activityClosed || syncDialog != pd || Thread.currentThread().isInterrupted(),
                (index, total) ->
                postActive(() -> {
                    if (activityClosed || !pd.isShowing()) return;
                    pd.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(true);
                    pd.setMessage(getString(label, index + 1, total));
                    if (barVisible) setBar(index, total);
                }));
    }

    private String detailSummary(String message, DetailBatch result) {
        if (result.remaining == 0) return message;
        return message + "\n" + getString(R.string.details_pending_fmt, result.remaining);
    }

    private void manualSync() {
        final ProgressDialog pd = busy(getString(R.string.sync_catalog_busy),
                getString(R.string.sync_fetching));
        startSync(pd, () -> {
            try {
                Api.Progress p = mkProgress(pd);
                final int n = Syncer.syncCatalog(store, p, null);
                Prefs.markSynced(this);
                String lang = Api.lang();
                DetailBatch result = loadDetails(pd, p, lang, store.pendingDetails(lang, false),
                        R.string.preload_enrich_step_fmt, false);
                postActive(() -> {
                    if (syncDialog != pd || !pd.isShowing()) return;
                    pd.dismiss();
                    toast(detailSummary(getString(R.string.sync_done_fmt, n), result));
                    refreshCatalogTabs();
                });
            } catch (Exception e) {
                syncError(pd, e);
            }
        });
    }

    private void refreshCatalogTabs() {
        dropTab(TAB_DISCOVER);
        dropTab(TAB_RANK);
        dropTab(TAB_FILTER);
        dropTab(TAB_MINE);
        showTab(tab);
    }

    private void syncError(ProgressDialog pd, Exception e) {
        postActive(() -> {
            if (syncDialog != pd || !pd.isShowing()) return;
            pd.dismiss();
            hideBar();
            toast(getString(R.string.sync_failed_fmt, String.valueOf(e.getMessage())));
        });
    }

    private void confirmPreload() {
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.preload_title))
                .setMessage(getString(R.string.preload_message_fmt,
                        store.enrichedCount(), store.count()))
                .setPositiveButton(getString(R.string.preload_start), (d, w) -> doPreload(true))
                .setNegativeButton(getString(R.string.common_cancel), null)
                .show();
    }

    private void doPreload(final boolean full) {
        final ProgressDialog pd = busy(getString(full
                ? R.string.preload_running : R.string.sync_catalog_running),
                getString(R.string.busy_preparing));

        startSync(pd, () -> {
            try {
                Api.Progress p = mkProgress(pd);
                postActive(() -> pd.setMessage(getString(R.string.preload_fetch_catalog)));
                final int got = Syncer.syncCatalog(store, p, null);
                Prefs.markSynced(this);

                String lang = Api.lang();
                // Quick start is catalog-only, including on a clean install.
                DetailBatch result = full
                        ? loadDetails(pd, p, lang, store.pendingDetails(lang, true),
                                R.string.preload_enrich_step_fmt, true)
                        : new DetailBatch(0, 0);
                int count = store.count();
                postActive(() -> {
                    if (syncDialog != pd || !pd.isShowing()) return;
                    pd.dismiss();
                    hideBar();
                    refreshCatalogTabs();
                    new AlertDialog.Builder(this)
                            .setTitle(getString(R.string.done_title))
                            .setMessage(detailSummary(getString(R.string.done_message_fmt,
                                    got, result.saved, count), result))
                            .setPositiveButton(getString(R.string.common_ok), null).show();
                });
            } catch (Exception e) {
                postActive(() -> {
                    if (syncDialog != pd || !pd.isShowing()) return;
                    pd.dismiss();
                    hideBar();
                    new AlertDialog.Builder(this)
                            .setTitle(getString(R.string.error_title))
                            .setMessage(String.valueOf(e.getMessage()))
                            .setPositiveButton(getString(R.string.common_ok), null).show();
                });
            }
        });
    }

    private void confirmEnrich() {
        int pending = store.pendingEnrichCount();
        if (pending == 0) { toast(getString(R.string.enrich_all_done)); return; }
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.enrich_title))
                .setMessage(getString(R.string.enrich_message_fmt,
                        pending, pending * 8 / 10 / 60 + 1))
                .setPositiveButton(getString(R.string.enrich_first_60), (d, w) -> doEnrich(60))
                .setNeutralButton(getString(R.string.enrich_all),
                        (d, w) -> doEnrich(Integer.MAX_VALUE))
                .setNegativeButton(getString(R.string.common_cancel), null)
                .show();
    }

    private void doEnrich(int max) {
        final ProgressDialog pd = busy(getString(R.string.enrich_running),
                getString(R.string.busy_preparing));
        startSync(pd, () -> {
            try {
                String lang = Api.lang();
                DetailBatch result = loadDetails(pd, mkProgress(pd), lang, store.pendingEnrich(max),
                        R.string.enrich_step_fmt, true);
                postActive(() -> {
                    if (syncDialog != pd || !pd.isShowing()) return;
                    pd.dismiss();
                    hideBar();
                    toast(detailSummary(getString(R.string.enrich_done_fmt, result.saved), result));
                    refreshCatalogTabs();
                });
            } catch (Exception e) {
                syncError(pd, e);
            }
        });
    }

    private void showStyles() {
        Map<String, int[]> m = store.styleStats();
        if (m.isEmpty()) { toast(getString(R.string.styles_empty)); return; }
        StringBuilder sb = new StringBuilder();
        sb.append(getString(R.string.styles_dist_head_fmt, store.enrichedCount()));
        for (Map.Entry<String, int[]> e : m.entrySet()) {
            sb.append(String.format(getString(R.string.styles_dist_row_fmt),
                    e.getKey(), e.getValue()[0], Ui.num(e.getValue()[1])));
        }
        sb.append(getString(R.string.styles_dist_note));
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.styles_dist_title)).setMessage(sb.toString())
                .setPositiveButton(getString(R.string.common_ok), null).show();
    }

    // ============================================================ 详情 / 下载

    /**
     * 详情弹层。
     *
     * 形态：全屏透明 Dialog，两层 —— 自绘遮罩（点它关闭）/ 底部面板。
     *
     * 动效：遮罩 300ms 淡入，面板**同时**从屏幕下方滑入。对比图本身就是面板的一部分，
     * 所以"图片张开"和"面板滑入"天然是同一条曲线、同一个起点，不会再出现两段动画各走各的。
     * 面板滑上来时对比图先用卡片已经加载过的那张顶上（不再有空白等待），
     * 等官方原图就位后由 loadSamplePair 换成可拖动的左右对比。
     */
    /**
     * 详情页的收藏按钮：未收藏是空心星 + 「收藏」，已收藏是实心星 + 「已收藏」。
     *
     * 样式和左侧的下载按钮对齐（同样的内边距、14sp、圆角），但用描边而不是实色，
     * 让「下载」保持唯一的主行动。宽度由外层的 weight=1 决定，和下载按钮严格等分。
     *
     * @param overlay 提示条要挂进的容器 —— 详情是 Dialog，必须传它自己的 root，
     *                否则提示会被 Dialog 盖住（见 Toast2 的注释）
     */
    private TextView buildFavButton(final String code, final ViewGroup overlay) {
        final TextView b = new TextView(this);
        b.setTextSize(14f);
        b.setTypeface(Ui.medium());
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(10), dp(11), dp(10), dp(11));
        b.setSingleLine(true);
        b.setEllipsize(null);

        final boolean[] on = { store.isFav(code) };
        applyFavBtn(b, on[0]);

        b.setOnClickListener(v -> {
            boolean now = store.toggleFav(code);
            on[0] = now;
            applyFavBtn(b, now);
            Ui.tick(v);
            // Toast2 会打断上一条：连点收藏/取消时，用户总是看到最后一次的结果
            Toast2.show(this,
                    getString(now ? R.string.fav_added_toast : R.string.fav_removed_toast),
                    overlay);
        });
        return b;
    }

    private void applyFavBtn(TextView b, boolean fav) {
        b.setText(getString(fav
                ? R.string.fav_detail_toggle_on : R.string.fav_detail_toggle_off));
        if (fav) {
            // 已收藏：淡橙底 + 橙字，一眼能看出「已经收了」
            b.setTextColor(Ui.RANK_TOP);
            b.setBackground(Ui.round(0x1FFFF3E0, Ui.R_BTN, this, null));
        } else {
            b.setTextColor(Ui.TEXT);
            b.setBackground(Ui.rippleCard(this, Ui.R_BTN, Ui.LINE));
        }
    }

    private void showDetail(Lut l) {
        // 库里这篇简介是不是当前界面语言？不是就后台补拉一次。
        // 场景：用户切了界面语言，但库里的简介还是上次拉的那版（见 TextLang）。
        // 专题条目不走这里 —— 它们的文案手写在 Anniv25 里，另有路径。
        final boolean needLangRefetch =
                Anniv25.byLutCode(l.code) == null
                        && (l.overview.isEmpty() || !TextLang.matches(l.overview, Api.lang()));

        final Dialog dlg = new Dialog(this);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);

        final FrameLayout root = new FrameLayout(this);

        // 1) 自绘遮罩：比系统 dim 更可控（跟面板一起动）
        final View scrim = new View(this);
        scrim.setBackgroundColor(getColor(R.color.scrim));
        scrim.setAlpha(0f);
        scrim.setOnClickListener(v -> dlg.dismiss());
        root.addView(scrim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // 2) 底部面板：内容和图片都在里面，一起滑
        final LinearLayout sheet = Ui.col(this);
        sheet.setBackground(Ui.roundTop(Ui.CARD, 24f, this));

        View handle = new View(this);
        handle.setBackground(Ui.round(Ui.LINE, 2f, this, null));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(dp(36), dp(4));
        hlp.gravity = Gravity.CENTER_HORIZONTAL;
        hlp.topMargin = dp(10);
        hlp.bottomMargin = dp(4);
        sheet.addView(handle, hlp);

        ScrollView sv = new ScrollView(this);
        LinearLayout col = Ui.col(this);
        col.setPadding(dp(20), 0, dp(20), dp(8));
        sv.addView(col);
        final LinearLayout.LayoutParams svLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sheet.addView(sv, svLp);

        LinearLayout head = Ui.row(this);
        TextView title = Ui.h1(this, l.line1());
        head.addView(title, Ui.lpWeight(1f));
        // 关闭：图标 18dp，但触控区域 48dp；原来那个「✕」字符只有 ~30×24dp，拇指很难点中
        View close = Ui.iconButton(this, R.drawable.ic_close, 18f, Ui.TEXT_SUB,
                Ui.ICON_TOUCH, getString(R.string.cd_close), dlg::dismiss);
        head.addView(close, Ui.lpWrap());
        col.addView(head, Ui.lpMatch());

        String who = l.creatorName.isEmpty() ? l.creatorCode : l.creatorName;
        LinearLayout by = Ui.row(this);
        by.addView(Ui.sub(this, who), Ui.lpWrap());
        by.addView(Ui.text(this, "　·　", 11.5f, Ui.TEXT_WEAK, false), Ui.lpWrap());
        by.addView(Ui.stat(this, R.drawable.ic_download,
                Ui.compact(this, l.downloads), 11.5f, Ui.TEXT_SUB, false), Ui.lpWrap());
        by.setPadding(0, dp(2), 0, dp(12));
        col.addView(by, Ui.lpMatch());

        final TextView hint = Ui.sub(this, "");
        hint.setPadding(0, dp(6), 0, dp(12));
        boolean hasPair = !l.thumbBefore.isEmpty() && !l.thumbAfter.isEmpty();
        String afterPath = l.thumbAfter.isEmpty() ? l.thumbPath : l.thumbAfter;
        boolean hasAny = hasPair || !afterPath.isEmpty();

        if (hasAny) {
            final CompareView cmp = new CompareView(this);
            // 先用卡片已缓存的那张顶上 —— 面板滑上来时图就在，不是空白
            Bitmap cached = afterPath.isEmpty() ? null : ImageLoader.get().peek(afterPath);
            if (cached != null) cmp.setBitmaps(null, cached);
            // 把手跟着第一张图一起出现：原图在加载就画待命态，官方没有原图就收起
            if (l.thumbBefore.isEmpty()) cmp.setNoBefore(true);
            else cmp.setPendingBefore(true);

            // 对比图右下角挂一个半透明加号：点它换成自己的照片来试这条 LUT
            FrameLayout cmpBox = new FrameLayout(this);
            cmpBox.addView(cmp, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            TextView plus = new TextView(this);
            plus.setText("＋");
            plus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
            plus.setTextColor(0xE6FFFFFF);
            plus.setGravity(Gravity.CENTER);
            android.graphics.drawable.GradientDrawable plusBg =
                    new android.graphics.drawable.GradientDrawable();
            plusBg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            plusBg.setColor(0x80000000);
            plus.setBackground(plusBg);
            plus.setContentDescription("用自己的照片对比");
            plus.setOnClickListener(v -> pickPhotoForDetailCompare(cmp, l));
            FrameLayout.LayoutParams plusParams = new FrameLayout.LayoutParams(dp(44), dp(44));
            plusParams.gravity = Gravity.END | Gravity.BOTTOM;
            plusParams.setMargins(0, 0, dp(12), dp(12));
            cmpBox.addView(plus, plusParams);

            col.addView(cmpBox, Ui.lpMatch());
            col.addView(hint, Ui.lpMatch());
            if (hasPair) {
                loadSamplePair(cmp, hint, l);
            } else {
                if (cmp != null) cmp.setNoBefore(true);
                hint.setText(getString(R.string.detail_no_before_hint));
            }
        } else {
            hint.setText(l.enriched
                    ? getString(R.string.detail_no_sample)
                    : getString(R.string.detail_no_sample_hint));
            col.addView(hint, Ui.lpMatch());
        }

        // 标签行用 WrapLayout：放不下换行，而不是溢出到弹层外面被裁
        WrapLayout meta = new WrapLayout(this).gaps(8, 8, this);
        meta.setPadding(0, dp(4), 0, dp(4));
        // genreLabel() 空值返回 "—"，那是给「有题材但显示不出来」兜底的。
        // 专题条目本来就没有题材，画个 "—" 芯片是噪音，直接跳过。
        if (!l.genreCode.isEmpty()) meta.addView(metaChip(l.genreLabel(this)), metaChipLp());
        if (!l.photoStyle.isEmpty()) meta.addView(metaChip(l.photoStyle), metaChipLp());
        if (!l.countryCode.isEmpty()) meta.addView(metaChip(l.countryCode), metaChipLp());
        col.addView(meta);

        if (!l.overview.isEmpty() || needLangRefetch) {
            final TextView ov = Ui.body(this, overviewFor(l.overview));
            ov.setLineSpacing(dp(3), 1f);
            ov.setPadding(0, dp(8), 0, 0);
            col.addView(ov);

            // 库里这篇简介不是当前界面语言 → 后台补拉一次，回来替换文字。
            // 只拉这一条（一个请求），不做全量重拉：用户只是想看详情，
            // 没必要为了三条文字等三分钟（见 TextLang 的注释）。
            if (needLangRefetch) {
                final String lang = Api.lang();
                pool.execute(() -> {
                    try {
                        Lut fresh = Api.detail(l.code, lang, null);
                        if (fresh.overview.isEmpty() || activityClosed || !lang.equals(Api.lang())) return;
                        store.upsertDetail(fresh, lang);
                        postActive(() -> {
                            if (!activityClosed && dlg.isShowing() && lang.equals(Api.lang()))
                                ov.setText(overviewFor(fresh.overview));
                        });
                    } catch (Exception ignored) {
                        // 拉不到就维持原文，不弹错误 —— 用户只是想看图，
                        // 简介语言不对是次要问题，不该打断浏览。
                    }
                });
            }
        }

        // ---- 底部操作：收藏（左） + 下载（右），等宽并排 ----
        //
        // 收藏放左边而不是标题旁：用户看完图、读完简介，视线正好落到底部，
        // 「收藏」和「下载」是同一个决策点的两个选项，摆在一起才合理。
        LinearLayout actionBar = Ui.row(this);
        LinearLayout.LayoutParams abLp = Ui.lpMatch();
        abLp.setMargins(dp(20), dp(6), dp(20), dp(18));

        final TextView favBtn = buildFavButton(l.code, root);
        LinearLayout.LayoutParams fLp = Ui.lpWeight(1f);
        fLp.rightMargin = dp(10);
        actionBar.addView(favBtn, fLp);

        LinearLayout dl = Ui.primaryIconBtn(this, R.drawable.ic_download,
                getString(R.string.detail_download_btn));
        actionBar.addView(dl, Ui.lpWeight(1f));
        // 主按钮补上按压反馈（原来只有水波纹，没有缩放；和卡片的手感统一）
        Ui.pressable(dl, () -> { Ui.tap(dl); dlg.dismiss(); doDownload(l); });

        sheet.addView(actionBar, abLp);

        // 面板高度：短内容贴内容，超过屏高 86% 才钉上限并内部滚动
        final int screenW = getResources().getDisplayMetrics().widthPixels;
        final int screenH = getResources().getDisplayMetrics().heightPixels;
        final int maxH = (int) (screenH * 0.86);
        sheet.measure(View.MeasureSpec.makeMeasureSpec(screenW, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(maxH, View.MeasureSpec.AT_MOST));
        final int desired = sheet.getMeasuredHeight();
        final int sheetH;
        final int sheetLpHeight;
        if (desired >= maxH) {
            // 内容超了：ScrollView 收成 weight=1，底部按钮固定贴底
            svLp.height = 0;
            svLp.weight = 1f;
            // 【必须重测】第一轮量的时候 ScrollView 还是"按内容撑开"，底部按钮拿到的
            // 高度 spec 已经被挤成 AT_MOST(0)，量出来是压扁的；而 LinearLayout 只重测
            // 带 weight 的子节点，按钮不会自己回来。第二次按 EXACTLY(maxH) 量才对。
            sheet.measure(View.MeasureSpec.makeMeasureSpec(screenW, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(maxH, View.MeasureSpec.EXACTLY));
            sheetH = maxH;
            sheetLpHeight = maxH;
        } else {
            sheetH = desired;
            // 【高度用 WRAP，不钉死】内容在弹出后还会长：样张加载完提示行会从
            // "样张加载中… 0/2" 换成两句换行的说明，大字体下一换行就高出 50px。
            // 一旦把面板高度钉死，多出来的高度只能从最后一个子节点（底部按钮）身上扣，
            // 「下载 .cube」会被压成一条细线。交给 WRAP，面板自己向上长，按钮不受影响。
            sheetLpHeight = ViewGroup.LayoutParams.WRAP_CONTENT;
        }

        FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, sheetLpHeight);
        slp.gravity = Gravity.BOTTOM;
        root.addView(sheet, slp);

        // 起跑前先落到屏幕外，避免第一帧闪一下终态
        sheet.setTranslationY(sheetH);

        dlg.setContentView(root);
        dlg.setCanceledOnTouchOutside(false);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            WindowManager.LayoutParams wlp = w.getAttributes();
            wlp.gravity = Gravity.BOTTOM;
            w.setAttributes(wlp);
        }
        dlg.show();

        // 等第一帧真正布局完成后统一开跑：遮罩与面板同一时长、同一曲线
        root.getViewTreeObserver().addOnPreDrawListener(
                new android.view.ViewTreeObserver.OnPreDrawListener() {
                    @Override public boolean onPreDraw() {
                        android.view.ViewTreeObserver v = root.getViewTreeObserver();
                        if (v.isAlive()) v.removeOnPreDrawListener(this);
                        android.view.animation.Interpolator dec =
                                new android.view.animation.DecelerateInterpolator();
                        scrim.animate().alpha(1f).setDuration(300).setInterpolator(dec).start();
                        sheet.animate().translationY(0f).setDuration(300).setInterpolator(dec).start();
                        return true;
                    }
                });
    }
    /** 详情标签行的子项布局：间距由 WrapLayout 统一给，这里不加 margin。 */
    private ViewGroup.LayoutParams metaChipLp() {
        return new WrapLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    /** 详情里的小属性标签。 */
    private TextView metaChip(String s) {
        TextView t = Ui.chip(this, s, false);
        t.setTextSize(11.5f);
        return t;
    }

    private String detailText(Lut l) {
        StringBuilder m = new StringBuilder();
        m.append(getString(R.string.detail_label_creator)).append(l.creatorName).append("（").append(l.creatorCode).append("）\n");
        m.append(getString(R.string.detail_label_genre)).append(l.genreLabel(this)).append("（").append(l.genreCode).append("）\n");
        m.append(getString(R.string.detail_label_style))
                .append(l.photoStyle.isEmpty() ? getString(R.string.detail_style_missing) : l.photoStyle)
                .append("\n");
        m.append(getString(R.string.detail_label_country)).append(l.countryCode.isEmpty() ? "—" : l.countryCode).append("\n");
        m.append(getString(R.string.detail_label_downloads)).append(Ui.num(l.downloads)).append("\n");
        m.append("code：").append(l.code).append("\n");
        if (!l.overview.isEmpty()) {
            String ovText = overviewFor(l.overview);
            m.append(getString(R.string.detail_overview_prefix)).append(ovText.length() > 400
                    ? ovText.substring(0, 400) + "…" : ovText);
        }
        m.append(getString(R.string.detail_foot));
        return m.toString();
    }

    /**
     * 加载详情里的两张样张（原图 + 效果图）。
     *
     * 与以前三点不同：
     *  1. 走 ImageLoader.loadDetail —— 独立线程池，不排在网格几十张缩略图后面；
     *  2. 先到先显示：效果图先到就先画（把手一起出现），原图到了再补左半边；
     *  3. 失败可点重试，而不是只留一句"检查网络后重开此页"。
     */
    private void loadSamplePair(final CompareView cmp, final TextView hint, final Lut l) {
        hint.setClickable(false);
        hint.setOnClickListener(null);

        final Bitmap[] beforeB = new Bitmap[1];
        final Bitmap[] afterB = new Bitmap[1];
        final boolean[] beforeDone = new boolean[1];
        final boolean[] afterDone = new boolean[1];
        final boolean[] flushed = new boolean[1];

        Bitmap cb = ImageLoader.get().peek(l.thumbBefore);
        Bitmap ca = ImageLoader.get().peek(l.thumbAfter);
        if (cb != null) { beforeB[0] = cb; beforeDone[0] = true; }
        if (ca != null) { afterB[0] = ca; afterDone[0] = true; }
        if (ca != null) cmp.setBitmaps(cb, ca);   // 有就先画，别等

        hint.setText(getString(R.string.detail_samples_loading_fmt,
                (beforeDone[0] ? 1 : 0) + (afterDone[0] ? 1 : 0)));

        Runnable flush = new Runnable() {
            @Override public void run() {
                if (flushed[0]) return;

                // 先到先用：一张到位就先画一张，把手跟着出现，不让人干等
                if (beforeDone[0]) cmp.setPendingBefore(false);
                if (afterB[0] != null) cmp.setBitmaps(beforeB[0], afterB[0]);
                else if (beforeB[0] != null) cmp.setBitmaps(beforeB[0], null);

                if (!beforeDone[0] || !afterDone[0]) {
                    hint.setText(getString(R.string.detail_samples_loading_fmt,
                            (beforeDone[0] ? 1 : 0) + (afterDone[0] ? 1 : 0)));
                    return;
                }

                flushed[0] = true;
                if (beforeB[0] != null && afterB[0] != null) {
                    hint.setText(getString(R.string.detail_samples_ready));
                } else if (afterB[0] != null) {
                    hint.setText(getString(R.string.detail_samples_after_only));
                } else {
                    hint.setText(getString(R.string.detail_samples_failed));
                    hint.setTextColor(Ui.ACCENT);
                    hint.setClickable(true);
                    hint.setOnClickListener(v -> {
                        hint.setTextColor(Ui.TEXT_SUB);
                        loadSamplePair(cmp, hint, l);
                    });
                }
            }
        };

        ImageLoader.get().loadDetail(l.thumbBefore, new ImageLoader.Callback() {
            @Override public void onLoaded(Bitmap b) { beforeB[0] = b; beforeDone[0] = true; flush.run(); }
            @Override public void onFailed() { beforeDone[0] = true; flush.run(); }
        });
        ImageLoader.get().loadDetail(l.thumbAfter, new ImageLoader.Callback() {
            @Override public void onLoaded(Bitmap b) { afterB[0] = b; afterDone[0] = true; flush.run(); }
            @Override public void onFailed() { afterDone[0] = true; flush.run(); }
        });
    }

    /** 正在下载的条数（允许多条并行，进度条显示最近一条）。 */
    private int downloading = 0;
    /** 是否已经有下载占用了顶栏进度条——避免和后台同步的进度打架。 */
    private boolean dlBarOwned = false;

    /**
     * 下载一条 LUT 的 .cube。**不阻塞界面**。
     *
     * 【为什么不用 ProgressDialog】
     * 原来弹一个不可取消的对话框，整个界面被压住，用户只能干等——
     * 而一次下载要几秒到十几秒，这期间连换个 LUT 看看都做不到。
     *
     * 现在改成：
     *   1. 详情弹层立刻关掉（点下载 = 我要它了，不需要继续看）
     *   2. HTTP 在 pool 线程跑，顶栏出现细进度条
     *   3. 用户可以继续翻列表、看别的详情、收藏
     *   4. 下完只弹一条底部提示，不挡任何东西
     *
     * 多任务并行是安全的：`store.recordDownload` 走 SQLite 自己的串行队列，
     * 文件名里带 code，不会互相覆盖。
     */
    private void doDownload(final Lut l) {
        downloading++;
        showDlBar(0, l.line1());

        pool.execute(() -> {
            try {
                // 下载期间的重试等待也走顶栏，不再弹对话框
                Api.Progress p = (attempt, waitMs, cause) -> postActive(() ->
                        showDlBar(0, getString(R.string.dl_retry_fmt, l.line1(),
                                attempt, waitMs / 1000)));
                Downloader.Result r = Downloader.fetchAndSave(this, l.code, "grid33", p);
                store.recordDownload(l, r.cubeName, r.bytes,
                        r.uri == null ? "" : r.uri.toString(), r.displayPath);

                postActive(() -> {
                    downloading--;
                    if (downloading == 0) hideDlBar();
                    // 「我的下载」数字会变
                    dropTab(TAB_MINE);
                    // 只弹提示条；想导入的话去「我的下载」或详情页都有入口
                    toast(getString(R.string.dl_done_toast_fmt, l.line1()));
                });
            } catch (Exception e) {
                postActive(() -> {
                    downloading--;
                    if (downloading == 0) hideDlBar();
                    toast(getString(R.string.dl_failed_toast_fmt,
                            l.line1(), String.valueOf(e.getMessage())));
                });
            }
        });
    }

    /**
     * 顶栏进度条（下载用）。
     *
     * 和预载/补齐共用同一个 ProgressBar 控件，但用 {@code dlBarOwned} 标记
     * 「现在这条是下载在用」——否则后台同步正好也在跑时，会抢同一个控件，
     * 数字来回跳。
     */
    private void showDlBar(int done, String label) {
        if (bar == null) return;
        dlBarOwned = true;
        bar.setVisibility(View.VISIBLE);
        if (done <= 0) {
            // 下载没有字节级进度回调，用不确定模式（来回跑的那条）
            bar.setIndeterminate(true);
        } else {
            bar.setIndeterminate(false);
            bar.setMax(done);
            bar.setProgress(done);
        }
        barText.setVisibility(View.VISIBLE);
        barText.setText(label);
    }

    private void hideDlBar() {
        if (bar == null) return;
        dlBarOwned = false;
        bar.setIndeterminate(false);
        bar.setVisibility(View.GONE);
        barText.setVisibility(View.GONE);
    }

    // ============================================================ 小工具

    private ProgressDialog busy(String title, String msg) {
        ProgressDialog pd = new ProgressDialog(this);
        pd.setTitle(title);
        pd.setMessage(msg);
        pd.setCancelable(false);
        return pd;
    }

    private void startSync(ProgressDialog pd, Runnable work) {
        syncDialog = pd;
        pd.setButton(AlertDialog.BUTTON_NEGATIVE, getString(R.string.common_cancel),
                (dialog, which) -> {
                    if (syncDialog != pd) return;
                    syncDialog = null;
                    syncWork.cancel(true);
                    syncWork = null;
                    hideBar();
                    refreshCatalogTabs();
                });
        pd.setOnDismissListener(d -> {
            if (syncDialog == pd) {
                syncDialog = null;
                syncWork = null;
            }
        });
        pd.show();
        // The catalog is atomic. Enable cancellation once per-item detail work begins.
        pd.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(false);
        syncWork = pool.submit(work);
    }

    private Api.Progress mkProgress(final ProgressDialog pd) {
        return (attempt, waitMs, cause) -> postActive(() -> {
            if (syncDialog == pd && pd.isShowing())
                pd.setMessage(getString(R.string.sync_throttled_fmt, attempt, waitMs / 1000));
        });
    }

    private void setBar(int done, int total) {
        // 下载正在占用进度条时让给下载：预载/补齐是长时间任务，
        // 而下载是用户刚刚主动点出来的，优先给后者反馈更符合直觉
        if (dlBarOwned) return;
        bar.setVisibility(View.VISIBLE);
        bar.setMax(Math.max(1, total));
        bar.setProgress(done);
        barText.setVisibility(View.VISIBLE);
        barText.setText(getString(R.string.sync_progress_fmt, done, total));
    }

    private void hideBar() {
        if (dlBarOwned) return;
        bar.setVisibility(View.GONE);
        barText.setVisibility(View.GONE);
    }

    /**
     * 底部提示条。
     *
     * 走 {@link Toast2} 而不是系统 Toast：收藏是连点操作，系统 Toast 会排队，
     * 用户点两下要等两三秒才看到第二次反馈。见 Toast2 的注释。
     */
    private void toast(String s) {
        Toast2.show(this, s);
    }

    private String appVersion() {
        try {
            return "v" + getPackageManager()
                    .getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "v?";
        }
    }

    /**
     * 详情页加号：拿自己的照片试这条 LUT。
     *
     * 只有用户下载过这条 LUT 才有本地 cube 可用 —— 详情页大图是官方样张，
     * 拿不到 LUT 数据本身，所以没下载时直接说清楚，不要让用户选了图才发现不行。
     */
    private void pickPhotoForDetailCompare(CompareView target, Lut lut) {
        Store.Dl downloaded = findDownload(lut.code);
        if (downloaded == null) {
            toast("先下载这条 LUT，才能用自己的照片对比");
            return;
        }
        pendingCompareView = target;
        pendingLutCode = lut.code;
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        try {
            startActivityForResult(intent, REQ_DETAIL_PHOTO);
        } catch (Exception e) {
            toast("打不开系统选择器");
        }
    }

    private Store.Dl findDownload(String code) {
        Store s = null;
        try {
            s = new Store(this);
            java.util.List<Store.Dl> list = s.listDownloads();
            if (list == null) {
                return null;
            }
            for (Store.Dl d : list) {
                if (code.equals(d.code)) {
                    return d;
                }
            }
        } catch (Throwable t) {
            Log.w("MainActivity", "查下载记录失败：" + t.getMessage());
        } finally {
            if (s != null) {
                try {
                    s.close();
                } catch (Exception ignored) {
                }
            }
        }
        return null;
    }

    /** 后台把照片套上 LUT，回来塞进对比控件 */
    private void applyPhotoForCompare(android.net.Uri photoUri) {
        final CompareView target = pendingCompareView;
        final String code = pendingLutCode;
        if (target == null || code == null) {
            return;
        }
        toast("正在套用 LUT…");
        pool.execute(() -> {
            Bitmap before = null;
            Bitmap after = null;
            try {
                Store.Dl dl = findDownload(code);
                if (dl == null) {
                    postActive(() -> toast("找不到这条 LUT 的本地文件"));
                    return;
                }
                // 1) 读 cube
                io.github.lumixlut.edit.lut.LutData data;
                try (java.io.InputStream in = io.github.lumixlut.edit.SourceLoader
                        .open(this, resolveDlUri(dl))) {
                    if (in == null) {
                        postActive(() -> toast("LUT 文件打不开"));
                        return;
                    }
                    data = io.github.lumixlut.edit.lut.CubeParser.parse(in, dl.cubeName);
                }
                // 2) 读照片，缩到 1600 长边 —— 对比图不用原分辨率
                before = io.github.lumixlut.edit.SourceLoader.load(this, photoUri, 1600);
                if (before == null) {
                    postActive(() -> toast("照片读不出来"));
                    return;
                }
                after = io.github.lumixlut.edit.lut.CpuLut.apply(before, data, 1f);
                final Bitmap fBefore = before;
                final Bitmap fAfter = after;
                postActive(() -> {
                    target.setBitmaps(fBefore, fAfter);
                    target.setNoBefore(false);
                    target.setSplit(0.5f);
                    toast("拖动中间的把手对比效果");
                });
            } catch (Throwable t) {
                Log.w("MainActivity", "套用 LUT 失败", t);
                postActive(() -> toast("处理失败：" + t.getMessage()));
            }
        });
    }

    /** 下载记录里的 uri 可能是 content://，也可能只剩落盘路径 */
    private android.net.Uri resolveDlUri(Store.Dl d) {
        if (d.uri != null && !d.uri.isEmpty()) {
            try {
                android.net.Uri u = android.net.Uri.parse(d.uri);
                if (u.getScheme() != null) {
                    return u;
                }
            } catch (Exception ignored) {
            }
        }
        String path = d.displayPath;
        if (path == null || path.isEmpty()) {
            return null;
        }
        if (path.startsWith("/")) {
            return android.net.Uri.fromFile(new java.io.File(path));
        }
        java.io.File dir = new java.io.File(
                android.os.Environment.getExternalStoragePublicDirectory(
                        android.os.Environment.DIRECTORY_DOWNLOADS), "LUMIX_LUT");
        return android.net.Uri.fromFile(new java.io.File(dir, new java.io.File(path).getName()));
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_DETAIL_PHOTO && res == RESULT_OK && data != null
                && data.getData() != null) {
            applyPhotoForCompare(data.getData());
            return;
        }
        if ((req == REQ_SEARCH || req == REQ_FAVORITES) && res == RESULT_OK && data != null) {
            final String code = data.getStringExtra(SearchActivity.EXTRA_CODE);
            if (code == null || code.isEmpty()) return;

            // 专题条目要走它自己的详情页：那边有金标、「素材由松影俱乐部提供」
            // 这类专属文案，而且下载走的是 zip 包（一个包里可能有 warm/cold 两个 cube），
            // 跟普通 LUT 的单文件下载不是一回事。
            // 用标准详情页打开专题条目会丢掉这些差别（2026-12-07 实机发现）。
            final Anniv25.Item anniv = Anniv25.byLutCode(code);
            if (anniv != null) {
                Anniv25Ui.showDetail(this, anniv);
                return;
            }

            pool.execute(() -> {
                final Lut found = store.byCode(code);
                postActive(() -> {
                    if (found != null) showDetail(found);
                    else toast(getString(R.string.dl_not_in_lib));
                });
            });
        }
    }

    /**
     * 返回键：排行 / 筛选 / 我的 先回「发现」，再按一次才退出到桌面。
     *
     * 为什么不担心弹层：详情弹层和筛选弹层都是 Dialog，打开时返回键先被它们消费
     * （关弹层），根本走不到这里 —— 验收里有专门一条手工用例盯这个。
     *
     * 切回发现页**不重置**其它 Tab 的状态：`showTab` 复用缓存的 View，
     * 所以再点回排行，上次的筛选条件和滚动位置都还在。"返回"是回首页看看，
     * 不是"撤销我刚才做的事"。
     */
    @Override
    public void onBackPressed() {
        if (tab != TAB_DISCOVER) {
            showTab(TAB_DISCOVER);
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onResume() {
        super.onResume();

        // 从设置里切了语言 → 本页的 Context 还是旧语言，必须整体重建。
        // 只 dropTab 不够：Activity 自己的 getString() 绑在 attachBaseContext
        // 包出来的那份 Context 上，换语言只能重建。
        // （2026-12-08 实机发现：在设置里切到日文，返回后本页仍是中文）
        int curLang = Prefs.language(this);
        if (curLang != boundLang) {
            boundLang = curLang;
            rebuiltForLang = true;
            recreate();
            return;
        }

        // 从「我的下载」返回时数字可能变了
        if (tab == TAB_MINE && tabViews.get(TAB_MINE) != null) {
            dropTab(TAB_MINE);
            showTab(TAB_MINE);
        }
    }

    @Override
    protected void onDestroy() {
        activityClosed = true;
        ui.removeCallbacksAndMessages(null);
        // Let already accepted downloads finish writing their files and history.
        pool.shutdown();
        if (syncWork != null) syncWork.cancel(true);
        if (syncDialog != null) syncDialog.dismiss();
        super.onDestroy();
        // 提示条持有 Activity 引用，销毁时清掉
        Toast2.detach(this);
    }
}
