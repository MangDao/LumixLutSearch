package io.github.lumixlut.search;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * 「我的下载」—— 本工具下载过的 .cube 一览。
 *
 * 数据来源是本地 dl 表（不是扫 MediaStore）。原因：
 *   1. 能顺带记住它对应哪枚 LUT（标题/创作者都能显示）
 *   2. 不受各版本 MediaStore 行为差异影响
 *   3. 用户手动删了文件也能识别出来（列表里标注「文件已不在」）
 *
 * 注意：文件本身在公共 Download/LUMIX_LUT/，任何文件管理器都能看到。
 * 这个页面是「集中查看 + 单条操作」，不是唯一出口。
 *
 * ===== v2.6：纯文字列表 → 带缩略图卡片 + 收藏 =====
 *
 * 用户原话：「lumix lab 的下载列表是文字的，都想不起来是什么风格。
 * 有图的列表可以快速找到对应的风格。」
 *
 * 改动：
 *   1. 每行左侧加 64dp 缩略图（取 lut.thumb_after，即套用后的官方样张）
 *   2. 标题改用 LUT 名称（原来用文件名 lut_0060.cube，完全看不出是什么）
 *   3. 副标题补「题材 · 格调」，这两个维度最能区分风格
 *   4. 右侧星标，点了置顶；收藏的永远排在最前
 *   5. 清空时保留收藏项
 *
 * 缩略图来源是 LEFT JOIN lut，不占 dl 表空间；lut 表里没有的条目
 * 用一个按格调着色的占位块顶上，不会出现空白洞。
 */
public class DownloadsActivity extends Activity {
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


    private Store store;
    private final List<Store.Dl> items = new ArrayList<>();
    private BaseAdapter adapter;
    private TextView header;

    /** 缩略图边长。64dp 在 3x 屏是 192px，跟样张比例接近，不会糊。 */
    private int THUMB;

    /** 三行文字里第三行的自定义 id（避开 text1/text2 的系统 id）。 */
    private static final int ID_LINE3 = 0x0F000001;
    /** 文件大小单独一栏，防止被长文件名挤掉。 */
    private static final int ID_SIZE = 0x0F000002;
    /** 行内三个操作按钮。 */
    private static final int ID_OPEN = 0x0F000003;
    private static final int ID_SHARE = 0x0F000004;
    private static final int ID_DEL = 0x0F000005;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.init(this);
        store = new Store(this);
        THUMB = dp(64);
        setContentView(buildUi());
        reload();
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private View buildUi() {
        // 页名由 ActionBar 显示，这里不再重复画标题
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(0, dp(8), 0, 0);

        header = new TextView(this);
        header.setTextSize(12f);
        header.setPadding(dp(18), 0, dp(18), dp(10));
        root.addView(header);

        // 刷新 / 打开文件夹 / 清空：换成与主界面一致的按钮样式（原来是系统灰按钮，跟全局不搭）
        LinearLayout bar = Ui.row(this);
        bar.setPadding(dp(16), 0, dp(16), dp(12));

        TextView bRefresh = Ui.ghostBtn(this, getString(R.string.dlpage_refresh));
        TextView bOpenDir = Ui.ghostBtn(this, getString(R.string.dlpage_open_dir));
        TextView bClear = Ui.ghostBtn(this, getString(R.string.dlpage_clear));
        bClear.setTextColor(getColor(R.color.danger));

        TextView[] btns = {bRefresh, bOpenDir, bClear};
        for (int i = 0; i < btns.length; i++) {
            final TextView b = btns[i];
            b.setBackground(Ui.rippleCard(this, Ui.R_BTN, Ui.LINE));
            LinearLayout.LayoutParams p = Ui.lpWeight(1f);
            if (i > 0) p.leftMargin = dp(8);
            bar.addView(b, p);
        }
        bRefresh.setOnClickListener(v -> reload());
        bOpenDir.setOnClickListener(v -> openFolder());
        bClear.setOnClickListener(v -> confirmClear());
        root.addView(bar);

        ListView list = new ListView(this);
        list.setDivider(null);
        list.setDividerHeight(0);
        list.setPadding(dp(12), 0, dp(12), 0);
        list.setClipToPadding(false);
        // 卡片自带圆角和间距，关掉 ListView 默认按压背景，免得露出方角
        list.setSelector(android.R.color.transparent);
        adapter = new BaseAdapter() {
            @Override public int getCount() { return items.size(); }
            @Override public Object getItem(int i) { return items.get(i); }
            @Override public long getItemId(int i) { return i; }
            @Override public View getView(int pos, View cv, ViewGroup parent) {
                View row = (cv != null) ? cv : buildRow();
                bindRow(row, items.get(pos));
                return row;
            }
        };
        list.setAdapter(adapter);
        // 点击由行自己的 OnTouchListener 处理，**不用 setOnItemClickListener**。
        //
        // 为什么：ListView 的条目点击只判断 DOWN/UP 是否落在同一行，
        // 中间子 View 就算消费了事件也照旧触发 onItemClick —— 结果点星标
        // 会连带弹出详情（2026-12-07 实机连试两种拦截方式都拦不住）。
        // 让行自己处理点击、星标/删除返回 true 吃掉事件，才能真正互不干扰。
        root.addView(list, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        TextView foot = new TextView(this);
        foot.setTextSize(10f);
        foot.setPadding(dp(18), dp(6), dp(18), dp(12));
        foot.setText(getString(R.string.dlpage_foot_fmt, Downloader.OUT_DIR));
        root.addView(foot);

        return root;
    }

    private void reload() {
        items.clear();
        items.addAll(store.listDownloads());
        adapter.notifyDataSetChanged();

        int missing = 0;
        for (Store.Dl d : items) if (!fileExists(d)) missing++;
        int pinned = 0;
        for (Store.Dl d : items) if (d.pinned) pinned++;

        StringBuilder sb = new StringBuilder(getString(R.string.dlpage_count_fmt, items.size()));
        if (pinned > 0) sb.append(getString(R.string.dlpage_pinned_fmt, pinned));
        if (missing > 0) sb.append(getString(R.string.dlpage_missing_fmt, missing));
        header.setText(sb.toString());
    }

    /**
     * 记录里的文件还在不在。
     *
     * 优先按 URI 探（content:// 走 ContentResolver，file:// 直接看 File）；
     * 探不动（未知 scheme / 抛异常）返回 true —— 宁可少报警，不要把好的记录标成丢失。
     *
     * **URI 为空时必须退回看 display_path**。`recordDownload` 在 uri 拿不到时会存空串
     * （MediaStore 插入失败的机型就会出现），这种记录如果直接 return true，
     * 文件删掉后它永远显示正常、页头「其中 N 枚文件已不在」也会少报
     * —— 2026-10-18 用假记录验非空路径时发现的。
     */
    private boolean fileExists(Store.Dl d) {
        try {
            if (!d.uri.isEmpty()) {
                Uri u = Uri.parse(d.uri);
                if ("content".equals(u.getScheme())) {
                    try (android.database.Cursor c = getContentResolver()
                            .query(u, new String[]{"_id"}, null, null, null)) {
                        return c != null && c.moveToFirst();
                    }
                } else if ("file".equals(u.getScheme())) {
                    return new java.io.File(u.getPath()).exists();
                }
                return true;                       // 未知 scheme：判不了，按"在"处理
            }
        } catch (Exception e) {
            return true;
        }
        // uri 为空：退回看落盘路径；路径也没有就判不了，按"在"处理
        return d.displayPath.isEmpty() || new java.io.File(d.displayPath).exists();
    }

    /**
     * 点整行 → 就地弹一个详情面板；关掉之后仍然停在下载列表。
     *
     * **为什么不用「回传 code 给 MainActivity 开详情」**：那个方案我试过，
     * 必须 `finish()` 才能回传，结果用户看完详情按返回会被弹回「我的」页，
     * 想看第二条得重新进一次列表 —— 2026-12-07 实机验证时发现的。
     *
     * **为什么不照搬 MainActivity.showDetail**：它 190 行 + 12 个私有依赖
     * （doDownload / afterDownload / findDownload / applyPhotoForCompare …），
     * 搬一份就是两套实现，改一处漏一处。
     *
     * 折中做法：本页弹一个「够用」的面板 —— 大图滑动对比、创作者、格调标签、
     * 完整简介。缺的是「换个 LUT 下载」那套动作，但用户已经在下载列表里了，
     * 本来就不需要再下载一次。
     */
    private void openDetail(final Store.Dl d) {
        if (d.code == null || d.code.isEmpty()) {
            toast(getString(R.string.dlpage_detail_unavailable));
            return;
        }
        // lut 表里没这条（松影专题等）时 byCode 会返回 null，退化成只显示已有信息
        final Lut l = store.byCode(d.code);
        showDetailSheet(d, l);
    }

    /** 下载列表专用详情面板。 */
    private void showDetailSheet(final Store.Dl d, final Lut l) {
        final android.app.Dialog dlg = new android.app.Dialog(this);
        dlg.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);

        final android.widget.FrameLayout root = new android.widget.FrameLayout(this);

        final View scrim = new View(this);
        scrim.setBackgroundColor(getColor(R.color.scrim));
        scrim.setAlpha(0f);
        scrim.setOnClickListener(v -> dlg.dismiss());
        root.addView(scrim, new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        final LinearLayout sheet = Ui.col(this);
        sheet.setBackground(Ui.roundTop(Ui.CARD, 24f, this));

        View handle = new View(this);
        handle.setBackground(Ui.round(Ui.LINE, 2f, this, null));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(dp(36), dp(4));
        hlp.gravity = Gravity.CENTER_HORIZONTAL;
        hlp.topMargin = dp(10);
        hlp.bottomMargin = dp(4);
        sheet.addView(handle, hlp);

        android.widget.ScrollView sv = new android.widget.ScrollView(this);
        final LinearLayout col = Ui.col(this);
        col.setPadding(dp(20), 0, dp(20), dp(16));
        sv.addView(col);
        sheet.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // 面板挂到 root 底部 —— 漏掉这一步就只剩遮罩、面板根本不在树上（实机踩过）
        android.widget.FrameLayout.LayoutParams sheetLp =
                new android.widget.FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
        sheetLp.gravity = Gravity.BOTTOM;
        root.addView(sheet, sheetLp);

        // ---- 标题 + 关闭 ----
        LinearLayout head = Ui.row(this);
        TextView title = Ui.h1(this, d.line1());
        head.addView(title, Ui.lpWeight(1f));
        View close = Ui.iconButton(this, R.drawable.ic_close, 18f, Ui.TEXT_SUB,
                Ui.ICON_TOUCH, getString(R.string.cd_close), dlg::dismiss);
        head.addView(close, Ui.lpWrap());
        col.addView(head, Ui.lpMatch());

        // ---- 创作者 · 下载量 ----
        String who = (l != null && !l.creatorName.isEmpty()) ? l.creatorName
                : (d.creatorName.isEmpty() ? "—" : d.creatorName);
        LinearLayout by = Ui.row(this);
        by.addView(Ui.sub(this, who), Ui.lpWrap());
        if (l != null && l.downloads > 0) {
            by.addView(Ui.text(this, "　·　", 11.5f, Ui.TEXT_WEAK, false), Ui.lpWrap());
            by.addView(Ui.stat(this, R.drawable.ic_download,
                    Ui.compact(this, l.downloads), 11.5f, Ui.TEXT_SUB, false), Ui.lpWrap());
        }
        by.setPadding(0, dp(2), 0, dp(12));
        col.addView(by, Ui.lpMatch());

        // ---- 大图：滑动对比（有原图就对比，没有就只显示效果图）----
        final String afterPath = (l != null && !l.thumbAfter.isEmpty()) ? l.thumbAfter
                : (l != null ? l.thumbPath : d.thumbPath);
        final String beforePath = (l != null) ? l.thumbBefore : "";
        boolean hasAfter = afterPath != null && !afterPath.isEmpty();
        boolean hasPair = hasAfter && beforePath != null && !beforePath.isEmpty();

        if (hasAfter) {
            final CompareView cmp = new CompareView(this);
            Bitmap cached = ImageLoader.get().peek(afterPath);
            if (cached != null) cmp.setBitmaps(null, cached);
            if (!hasPair) cmp.setNoBefore(true);
            else cmp.setPendingBefore(true);

            // 高度按 3:2 估，和官方样张比例一致
            int w = getResources().getDisplayMetrics().widthPixels - dp(40);
            col.addView(cmp, new LinearLayout.LayoutParams(w, w * 2 / 3));

            final TextView hint = Ui.sub(this, hasPair
                    ? getString(R.string.dlpage_detail_hint_pair)
                    : getString(R.string.dlpage_detail_hint_after));
            hint.setPadding(0, dp(6), 0, dp(12));
            col.addView(hint, Ui.lpMatch());

            ImageLoader.get().loadDetail(afterPath, new ImageLoader.Callback() {
                @Override public void onLoaded(Bitmap b) {
                    if (b != null) cmp.setBitmaps(null, b);
                }
                @Override public void onFailed() { }
            });
            if (hasPair) {
                ImageLoader.get().loadDetail(beforePath, new ImageLoader.Callback() {
                    @Override public void onLoaded(Bitmap b) {
                        if (b != null) cmp.setBitmaps(b,
                                ImageLoader.get().peek(afterPath));
                    }
                    @Override public void onFailed() { }
                });
            }
        }

        // ---- 格调标签 ----
        LinearLayout chips = Ui.row(this);
        chips.setPadding(0, 0, 0, dp(12));
        String genre = (l != null) ? l.genreLabel(this) : d.genreLabel(this);
        if (!genre.isEmpty()) chips.addView(metaChip(genre), metaChipLp());
        String style = (l != null) ? l.photoStyle : d.photoStyle;
        if (style != null && !style.isEmpty()) chips.addView(metaChip(style), metaChipLp());
        if (chips.getChildCount() > 0) col.addView(chips, Ui.lpMatch());

        // ---- 简介 ----
        String overview = (l != null) ? l.overview : "";
        // 繁体档位：接口只给简体，显示前转一遍（见 ZhTw）
        if (Prefs.language(this) == Prefs.LANG_ZH_TW && !overview.isEmpty()) {
            overview = ZhTw.toTw(overview);
        }
        if (!overview.isEmpty()) {
            TextView ov = Ui.body(this, overview);
            ov.setLineSpacing(dp(4), 1f);
            ov.setTextColor(Ui.TEXT);
            col.addView(ov, Ui.lpMatch());
        }

        // ---- 文件信息 ----
        TextView fileInfo = Ui.sub(this, d.line3() + "　" + d.sizeText());
        fileInfo.setPadding(0, dp(14), 0, 0);
        col.addView(fileInfo, Ui.lpMatch());

        // ---- 底部操作：和列表行上那排一致，用户在详情里不用退出去再操作 ----
        LinearLayout acts = Ui.row(this);
        acts.setPadding(0, dp(14), 0, 0);
        TextView aImport = actionBtn(getString(R.string.dlpage_import_lumix));
        TextView aShare = actionBtn(getString(R.string.dlpage_share));
        TextView aDel = actionBtn(getString(R.string.common_delete));
        aDel.setTextColor(getColor(R.color.danger));
        aImport.setOnClickListener(v -> { dlg.dismiss(); doImportLumix(); });
        aShare.setOnClickListener(v -> { dlg.dismiss(); doShare(d); });
        aDel.setOnClickListener(v -> { dlg.dismiss(); confirmDelete(d); });

        // 收藏按钮排在最前，和详情页的位置一致（收藏在左、主操作在右）
        if (d.code != null && !d.code.isEmpty()) {
            final TextView aFav = actionBtn("");
            final boolean[] on = { store.isFav(d.code) };
            applyFavStyle(aFav, on[0]);
            aFav.setOnClickListener(v -> {
                boolean now = store.toggleFav(d.code);
                on[0] = now;
                applyFavStyle(aFav, now);
                // 提示条要挂进 Dialog 的 root，否则会被弹层盖住
                Toast2.show(this,
                        getString(now ? R.string.fav_added_toast : R.string.fav_removed_toast),
                        root);
            });
            acts.addView(aFav, actLp(0));
            acts.addView(aImport, actLp(1));
            acts.addView(aShare, actLp(2));
            acts.addView(aDel, actLp(3));
        } else {
            acts.addView(aImport, actLp(0));
            acts.addView(aShare, actLp(1));
            acts.addView(aDel, actLp(2));
        }
        col.addView(acts, Ui.lpMatch());

        dlg.setContentView(root);
        android.view.Window win = dlg.getWindow();
        if (win != null) {
            win.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(
                    android.graphics.Color.TRANSPARENT));
            win.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT);
            // 面板贴底：Dialog 默认居中，不设这个会飘在屏幕中间
            win.setGravity(Gravity.BOTTOM);
        }
        dlg.show();
        // 滑入动画 + 遮罩渐显。
        // 关键：用 ObjectAnimator 从 translationY 直接打到 0，靠 onLayout 后用实际高度
        // 起算；直接 post + getHeight() 时视图还没量完会拿到 0，动画等于没做
        // （2026-12-07 实机第一次就踩了，面板被遮罩盖住看不见）。
        scrim.setAlpha(0f);
        sheet.getViewTreeObserver().addOnPreDrawListener(
                new android.view.ViewTreeObserver.OnPreDrawListener() {
                    @Override public boolean onPreDraw() {
                        sheet.getViewTreeObserver().removeOnPreDrawListener(this);
                        if (sheet.getHeight() <= 0) return true;
                        sheet.setTranslationY(sheet.getHeight());
                        sheet.animate().translationY(0f).setDuration(220).start();
                        scrim.animate().alpha(1f).setDuration(220).start();
                        return true;
                    }
                });
    }

    private LinearLayout.LayoutParams metaChipLp() {
        LinearLayout.LayoutParams p = Ui.lpWrap();
        p.rightMargin = dp(6);
        return p;
    }

    /**
     * 行内操作按钮。
     *
     * **不能设 maxLines=1**：中文「用其他应用打开」七个字在 weight=1 等分下
     * 宽度不够会折成两行，三个按钮高度不齐、显得很乱（2026-12-07 实机看到）。
     * 现在改成按内容宽度（WRAP_CONTENT）+ 均匀 distribute，文字永远单行。
     */
    /** 收藏按钮的两种状态。用 ★/☆ 而不是文字，避免四个按钮在窄屏上换行。 */
    private void applyFavStyle(TextView b, boolean fav) {
        b.setText(fav ? "★" : "☆");
        b.setTextSize(15f);
        b.setTextColor(fav ? Ui.RANK_TOP : Ui.TEXT_SUB);
        if (fav) {
            b.setBackground(Ui.round(0x1FFFF3E0, Ui.R_BTN, this, null));
        } else {
            b.setBackground(Ui.rippleCard(this, Ui.R_BTN, Ui.LINE));
        }
    }

    private TextView actionBtn(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(12.5f);
        t.setTextColor(Ui.ACCENT);
        t.setTypeface(Ui.medium());
        t.setGravity(Gravity.CENTER);
        // setSingleLine() 内部同时设 maxLines=1 且水平滚动，中文按钮不会被压窄后折行
        t.setSingleLine(true);
        t.setEllipsize(null);
        t.setPadding(dp(8), dp(8), dp(8), dp(8));
        t.setBackground(Ui.rippleCard(this, Ui.R_BTN, Ui.LINE));
        return t;
    }

    /** 按钮按内容宽度排列，靠 rightMargin 拉开间距，不强行等分。 */
    private LinearLayout.LayoutParams actLp(int index) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        if (index > 0) p.leftMargin = dp(6);
        return p;
    }

    private TextView metaChip(String s) {
        TextView t = Ui.text(this, s, 11.5f, Ui.TEXT_SUB, false);
        t.setPadding(dp(10), dp(5), dp(10), dp(5));
        t.setBackground(Ui.round(Ui.CHIP_BG, Ui.R_CHIP, this, null));
        return t;
    }

    /**
     * 一行下载记录：白卡 + 缩略图 + 三行文字 + 星标 + 底部三个操作按钮。
     */
    private View buildRow() {
        LinearLayout row = Ui.row(this);
        row.setBackground(Ui.rippleCard(this, 14f, Ui.LINE));
        row.setElevation(dp(1f));
        row.setPadding(dp(12), dp(12), dp(8), dp(12));
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        row.setLayoutParams(lp);

        // ---- 左：缩略图 ----
        // 圆角靠「外层 FrameLayout 裁切」实现：给容器设 round 背景 + clipToOutline，
        // 图片本身铺满容器。Photoshop 式做法——只给 ImageView 设背景圆角是没用的，
        // setImageBitmap 的位图会盖住圆角变成方角（2026-12-07 实机发现）。
        android.widget.FrameLayout thumbBox = new android.widget.FrameLayout(this);
        thumbBox.setBackground(Ui.round(Ui.SKELETON, 10f, this, null));
        thumbBox.setClipToOutline(true);
        thumbBox.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override public void getOutline(View v, android.graphics.Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), THUMB * 0.156f);
            }
        });
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(THUMB, THUMB);
        tp.rightMargin = dp(12);

        ImageView thumb = new ImageView(this);
        thumb.setId(android.R.id.icon);
        thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
        thumbBox.addView(thumb, new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        row.addView(thumbBox, tp);

        // ---- 中：三行文字 ----
        LinearLayout mid = Ui.col(this);
        TextView t1 = new TextView(this);
        t1.setId(android.R.id.text1);
        t1.setTextSize(14f);
        t1.setTypeface(Ui.medium());
        t1.setTextColor(Ui.TEXT);
        t1.setMaxLines(1);
        t1.setEllipsize(android.text.TextUtils.TruncateAt.END);
        mid.addView(t1);

        TextView t2 = new TextView(this);
        t2.setId(android.R.id.text2);
        t2.setTextSize(11.5f);
        t2.setTextColor(Ui.ACCENT);           // 题材/格调用强调色，和文件名区分开
        t2.setMaxLines(1);
        t2.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams t2p = Ui.lpMatch();
        t2p.topMargin = dp(2);
        mid.addView(t2, t2p);

        // 第三行：文件名 + 大小装进同一个横向容器。
        // 文件名 weight=1 可收缩、END 截断；大小 weight=0 固定宽度不被挤掉。
        // 比拆成两个独立行更紧凑，也比塞进单个 TextView 更不容易互相打架。
        LinearLayout foot = Ui.row(this);
        LinearLayout.LayoutParams fp = Ui.lpMatch();
        fp.topMargin = dp(3);
        foot.setGravity(Gravity.CENTER_VERTICAL);

        TextView t3 = new TextView(this);
        t3.setId(ID_LINE3);
        t3.setTextSize(10.5f);
        t3.setTextColor(Ui.TEXT_WEAK);
        t3.setMaxLines(1);
        t3.setEllipsize(android.text.TextUtils.TruncateAt.END);
        foot.addView(t3, Ui.lpWeight(1f));

        TextView size = new TextView(this);
        size.setId(ID_SIZE);
        size.setTextSize(10.5f);
        size.setTextColor(Ui.TEXT_WEAK);
        size.setMaxLines(1);
        size.setPadding(dp(6), 0, 0, 0);
        foot.addView(size, Ui.lpWrap());
        mid.addView(foot, fp);

        // 第四行：三个操作按钮平铺。
        //
        // 为什么不放在标题右侧：1080 宽上「星标+删除」已经吃掉 240px，
        // 再加「用其他应用打开」和「分享」两个文字按钮，文字区会从 526px
        // 压到 100px 以内，标题和副标题全部截断。
        // 放第三行下面，文字区拿回完整宽度，行高只多约 30dp。
        LinearLayout acts = Ui.row(this);
        LinearLayout.LayoutParams ap = Ui.lpMatch();
        ap.topMargin = dp(8);
        acts.setGravity(Gravity.CENTER_VERTICAL);
        // 左边留出和文字对齐的位置，视觉上不贴缩略图
        TextView aImport = actionBtn(getString(R.string.dlpage_import_lumix));
        aImport.setId(ID_OPEN);
        TextView aShare = actionBtn(getString(R.string.dlpage_share));
        aShare.setId(ID_SHARE);
        TextView aDel = actionBtn(getString(R.string.common_delete));
        aDel.setId(ID_DEL);
        aDel.setTextColor(getColor(R.color.danger));
        acts.addView(aImport, actLp(0));
        acts.addView(aShare, actLp(1));
        acts.addView(aDel, actLp(2));
        mid.addView(acts, ap);

        row.addView(mid, Ui.lpWeight(1f));

        // ---- 右：星标（只有这一个，其余操作都在第四行）----
        TextView star = new TextView(this);
        star.setId(android.R.id.button2);
        star.setTextSize(18f);
        star.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        star.setPadding(dp(10), dp(8), dp(10), dp(10));   // ≥48dp 触控
        row.addView(star, Ui.lpWrap());

        // 整行用普通 OnClickListener，不用 OnTouchListener 抢事件。
        //
        // 试过三种写法，只有这个干净：
        //   ① ListView.setOnItemClickListener + 子 View 设 clickable —— 子 View 点击
        //      仍会连带触发 onItemClick（ListView 只看 DOWN/UP 落在哪一行）
        //   ② row.setOnTouchListener 返回 true —— 行容器抢在子 View 之前拿到事件，
        //      点星标照样开详情
        //   ③ row.setOnClickListener + 子 View 各自 setOnClickListener —— 子 View
        //      在 dispatchTouchEvent 阶段就被判定为可点击，事件不会上浮到行。✅
        //
        // 长按已取消：操作全部平铺到第四行，没必要再藏一层。
        row.setOnClickListener(v -> {
            Object t = v.getTag();
            if (t instanceof Store.Dl) openDetail((Store.Dl) t);
        });
        row.setClickable(true);

        return row;
    }

    private void bindRow(final View row, final Store.Dl d) {
        // 行的触摸监听要拿到「这一行是哪条记录」，直接挂在这里最可靠
        // （ListView 复用视图，按位置反查很容易错位）
        row.setTag(d);

        TextView t1 = row.findViewById(android.R.id.text1);
        TextView t2 = row.findViewById(android.R.id.text2);
        TextView t3 = row.findViewById(ID_LINE3);
        TextView star = row.findViewById(android.R.id.button2);
        ImageView thumb = row.findViewById(android.R.id.icon);

        if (t1 != null) t1.setText(d.line1());

        // ---- 文字 ----
        if (t2 != null) {
            // 副标题只放「创作者 · 题材 · 格调」——信息密度最高、最需要一眼看清。
            // 时间不放这里：中文格调名一长（如 L.MONOCHROME）就会被截成 "12-0…"，
            // 反而破坏可读性；挪到第三行跟在大小后面，那里放不下也无所谓。
            String meta = d.line2();
            if (meta.isEmpty()) meta = getString(R.string.dlpage_no_style);
            t2.setText(meta);
            t2.setTextColor(d.line2().isEmpty() ? Ui.TEXT_WEAK : Ui.ACCENT);
        }

        if (t3 != null) {
            StringBuilder fn = new StringBuilder(d.line3());
            SimpleDateFormat f = new SimpleDateFormat("MM-dd", Locale.getDefault());
            fn.append("  ").append(f.format(new Date(d.savedAt)));
            if (!fileExists(d)) fn.append(getString(R.string.dlpage_row_missing));
            t3.setText(fn);
        }

        TextView size = row.findViewById(ID_SIZE);
        if (size != null) {
            String st = d.sizeText();
            size.setText(st);
            size.setVisibility(st.isEmpty() ? View.GONE : View.VISIBLE);
        }

        // ---- 星标 ----
        if (star != null) {
            star.setText(d.pinned ? "★" : "☆");
            star.setTextColor(d.pinned ? Ui.RANK_TOP : Ui.TEXT_WEAK);
            star.setClickable(true);
            star.setFocusable(false);
            star.setOnClickListener(v -> {
                boolean now = store.togglePin(d.code);
                toast(getString(now ? R.string.dlpage_pinned_on : R.string.dlpage_pinned_off));
                reload();
            });
        }

        // ---- 行内三个操作按钮 ----
        TextView aImport = row.findViewById(ID_OPEN);
        if (aImport != null) {
            aImport.setClickable(true);
            aImport.setFocusable(false);
            aImport.setOnClickListener(v -> doImportLumix());
        }
        TextView aShare = row.findViewById(ID_SHARE);
        if (aShare != null) {
            aShare.setClickable(true);
            aShare.setFocusable(false);
            aShare.setOnClickListener(v -> doShare(d));
        }
        TextView aDel = row.findViewById(ID_DEL);
        if (aDel != null) {
            aDel.setClickable(true);
            aDel.setFocusable(false);
            aDel.setOnClickListener(v -> confirmDelete(d));
        }

        // ---- 缩略图 ----
        if (thumb == null) return;
        thumb.setImageDrawable(null);
        // 圆角与底色在外层 FrameLayout 上，图片本身不再设背景
        if (thumb.getParent() instanceof View) {
            View box = (View) thumb.getParent();
            box.setBackground(Ui.round(placeholderColor(d), 10f, this, null));
        }

        final String path = d.thumbPath;
        if (path == null || path.isEmpty()) {
            // lut 表里没这条（松影专题、或详情还没抓）—— 留色块占位，不空着
            thumb.setTag(null);
            return;
        }

        // tag 存当前路径：回调回来时校验这张 view 是否还在显示同一张图
        thumb.setTag(path);
        Bitmap hit = ImageLoader.get().peek(path);
        if (hit != null) { thumb.setImageBitmap(hit); return; }

        ImageLoader.get().load(path, new ImageLoader.Callback() {
            @Override public void onLoaded(Bitmap b) {
                if (b != null && path.equals(thumb.getTag())) thumb.setImageBitmap(b);
            }
            @Override public void onFailed() { }
        });
    }

    /**
     * 没有缩略图时的占位色。
     *
     * 按格调给一个固定淡色，让列表「扫一眼能分出类别」而不是一排灰块。
     * 都取 10% 透明度的低饱和底，压在图框里不抢文字。
     */
    private int placeholderColor(Store.Dl d) {
        String s = (d.photoStyle == null) ? "" : d.photoStyle.toUpperCase(Locale.ROOT).trim();
        if (s.startsWith("CINELIKE") || s.startsWith("CINE")) return 0x1A00838F;
        switch (s) {
            case "VLOG":            return 0x1A7C4DFF;
            case "LAND":            return 0x1A2E7D32;
            case "PORT":
            case "PORTRAIT":        return 0x1AD81B60;
            case "MONO":
            case "L.MONOCHROME":
            case "L.MONO":
            case "MONOCHROME":
            case "LEICA MONOCHROME":return 0x1A111111;
            case "FLAT":            return 0x1A6D4C41;
            case "NATURAL":         return 0x1A558B2F;
            case "SCENERY":         return 0x1A0277BD;
            default:                return 0x1A00A6A6;   // 与 ACCENT 同色系的淡底
        }
    }

    /**
     * 删掉记录对应的 .cube 文件。
     *
     * 顺序：先按 MediaStore/content URI 删（我们自己是 owner，通常能删掉）；
     * 失败再按 display_path 直接 File.delete()（≤28 有权限，29+ 可能被 scoped storage 拒绝）。
     * 返回是否真的删掉了文件；删不掉不影响删记录。
     */
    private boolean deleteFile(Store.Dl d) {
        boolean ok = false;
        if (!d.uri.isEmpty()) {
            Uri u = Uri.parse(d.uri);
            try {
                if ("content".equals(u.getScheme())) {
                    ok = getContentResolver().delete(u, null, null) > 0;
                }
            } catch (SecurityException ignored) {
                // 不是本应用创建的文件，系统会要求额外的用户确认；这里退回按路径删
            } catch (Exception ignored) { }
            if (!ok && "file".equals(u.getScheme()) && u.getPath() != null) {
                ok = new java.io.File(u.getPath()).delete();
            }
        }
        if (!ok && !d.displayPath.isEmpty()) {
            try { ok = new java.io.File(d.displayPath).delete(); } catch (Exception ignored) { }
        }
        return ok;
    }

    /**
     * 「导入 LUMIX Lab」——拉起 LUMIX Lab，剩下的导入动作由用户在里面完成。
     *
     * **为什么不做「用其他应用打开」**：`.cube` 是纯文本，`ACTION_VIEW` 会匹配到
     * 浏览器 / 文本编辑器，打开是一堆 `LUT_3D_SIZE 33` 加数字，用户看不懂。
     * 更关键的是 LUMIX Lab **没注册任何文件类型**（只有 LAUNCHER、USB 插拔、
     * 蓝牙状态三条 intent-filter），系统选择器里根本不会出现它
     * —— 2026-12-07 在真机上实测确认。
     *
     * 所以能做的只有一件事：把用户送到 LUMIX Lab，告诉他接下来点哪里。
     */
    private void doImportLumix() {
        if (Downloader.launchLumix(this)) {
            toast(getString(R.string.dlpage_import_hint_fmt, Downloader.OUT_DIR));
        } else {
            toast(getString(R.string.dlpage_import_no_lumix_fmt, Downloader.OUT_DIR));
        }
    }

    private void doShare(Store.Dl d) {
        if (d.uri.isEmpty()) { toast(getString(R.string.dlpage_no_path)); return; }
        try {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("application/octet-stream");
            i.putExtra(Intent.EXTRA_STREAM, Uri.parse(d.uri));
            i.putExtra(Intent.EXTRA_SUBJECT, d.cubeName);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(i,
                    getString(R.string.dlpage_share_chooser_fmt, d.cubeName)));
        } catch (Exception e) {
            toast(getString(R.string.dlpage_share_failed_fmt, String.valueOf(e.getMessage())));
        }
    }

    private void confirmDelete(final Store.Dl d) {
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.dlpage_delete_title))
                .setMessage(getString(R.string.dlpage_delete_message_fmt, d.cubeName))
                .setPositiveButton(getString(R.string.dlpage_delete_both), (x, w) -> {
                    boolean ok = deleteFile(d);
                    store.removeDownload(d.code);
                    reload();
                    toast(getString(ok
                            ? R.string.dlpage_deleted_both
                            : R.string.dlpage_delete_file_failed));
                })
                .setNeutralButton(getString(R.string.dlpage_delete_record_only), (x, w) -> {
                    store.removeDownload(d.code);
                    reload();
                    toast(getString(R.string.dlpage_deleted_record_only));
                })
                .setNegativeButton(getString(R.string.common_cancel), null)
                .show();
    }

    /**
     * 清空。
     *
     * v2.6 起：有收藏时优先给「保留收藏、清其余」，因为收藏是用户主动
     * 标记要留的东西，一键清空时绕过它更符合预期。
     */
    private void confirmClear() {
        if (items.isEmpty()) { toast(getString(R.string.dlpage_already_empty)); return; }
        int pinned = 0;
        for (Store.Dl d : items) if (d.pinned) pinned++;
        final int unpinned = items.size() - pinned;

        AlertDialog.Builder b = new AlertDialog.Builder(this)
                .setTitle(getString(R.string.dlpage_clear_title));

        if (pinned > 0) {
            b.setMessage(getString(R.string.dlpage_clear_message_pinned_fmt,
                    items.size(), pinned, unpinned));
            b.setPositiveButton(getString(R.string.dlpage_clear_keep_pinned), (x, w) -> {
                int n = 0;
                for (Store.Dl d : items) if (!d.pinned && deleteFile(d)) n++;
                store.clearUnpinned();
                reload();
                toast(getString(R.string.dlpage_cleared_with_files_fmt, n));
            });
            b.setNeutralButton(getString(R.string.dlpage_clear_all_records), (x, w) -> {
                store.clearDownloads();
                reload();
                toast(getString(R.string.dlpage_cleared_keep_files));
            });
            b.setNegativeButton(getString(R.string.common_cancel), null);
            b.show();
            return;
        }

        b.setMessage(getString(R.string.dlpage_clear_message_fmt, items.size()))
                .setPositiveButton(getString(R.string.dlpage_clear_both), (x, w) -> {
                    int n = 0;
                    for (Store.Dl d : items) if (deleteFile(d)) n++;
                    store.clearDownloads();
                    reload();
                    toast(getString(R.string.dlpage_cleared_with_files_fmt, n));
                })
                .setNeutralButton(getString(R.string.dlpage_clear_records), (x, w) -> {
                    store.clearDownloads();
                    reload();
                    toast(getString(R.string.dlpage_cleared_keep_files));
                })
                .setNegativeButton(getString(R.string.common_cancel), null)
                .show();
    }

    /** 尽力打开系统文件管理器里的公共下载目录。 */
    private void openFolder() {
        String path = "file:///sdcard/Download/" + Downloader.OUT_DIR + "/";
        Intent[] tries = new Intent[]{
                new Intent(Intent.ACTION_VIEW).setDataAndType(
                        Uri.parse(path), "resource/folder"),
                new Intent(Intent.ACTION_VIEW).setData(Uri.parse(path)),
                new Intent("android.intent.action.VIEW_DOWNLOADS"),
        };
        for (Intent i : tries) {
            if (i.resolveActivity(getPackageManager()) != null) {
                try { startActivity(i); return; } catch (Exception ignored) { }
            }
        }
        toast(getString(R.string.dlpage_no_file_manager_fmt, Downloader.OUT_DIR));
    }

    private void toast(String s) {
        // 走 Toast2：连续收藏/取消收藏时新提示能打断旧提示，不排队
        Toast2.show(this, s);
    }
}
