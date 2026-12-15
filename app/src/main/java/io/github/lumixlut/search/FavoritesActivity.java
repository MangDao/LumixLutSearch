package io.github.lumixlut.search;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * 「我的收藏」—— 愿望清单。
 *
 * 和「我的下载」的区别：
 *   下载 = 我真的把 .cube 存到手机上了
 *   收藏 = 我觉得这条不错，先记下来（可能还没下载）
 *
 * 所以两者是独立的两张表（dl / fav），一个 LUT 可以只收藏不下载，
 * 也可以既收藏又下载 —— 后者在卡片上会多一个「✓ 已下载」标记。
 *
 * 布局刻意做成和「我的下载」一致（缩略图 + 三行 + 操作按钮），
 * 用户从下载列表切过来不会觉得是两个 App。
 */
public class FavoritesActivity extends Activity {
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
    private final List<Store.Fav> items = new ArrayList<>();
    private BaseAdapter adapter;
    private TextView header;

    private int THUMB;

    private static final int ID_LINE3 = 0x0F000001;
    private static final int ID_ACT = 0x0F000002;
    private static final int ID_DETAIL = 0x0F000003;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.init(this);
        store = new Store(this);
        THUMB = dp(64);
        setContentView(buildUi());
        reload();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        Toast2.detach(this);
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private View buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(0, dp(8), 0, 0);

        header = new TextView(this);
        header.setTextSize(12f);
        header.setPadding(dp(18), 0, dp(18), dp(10));
        root.addView(header);

        LinearLayout bar = Ui.row(this);
        bar.setPadding(dp(16), 0, dp(16), dp(12));

        TextView bRefresh = Ui.ghostBtn(this, getString(R.string.fav_refresh));
        TextView bClear = Ui.ghostBtn(this, getString(R.string.fav_clear));
        bClear.setTextColor(getColor(R.color.danger));

        TextView[] btns = {bRefresh, bClear};
        for (int i = 0; i < btns.length; i++) {
            final TextView b = btns[i];
            b.setBackground(Ui.rippleCard(this, Ui.R_BTN, Ui.LINE));
            LinearLayout.LayoutParams p = Ui.lpWeight(1f);
            if (i > 0) p.leftMargin = dp(8);
            bar.addView(b, p);
        }
        bRefresh.setOnClickListener(v -> reload());
        bClear.setOnClickListener(v -> confirmClear());
        root.addView(bar);

        ListView list = new ListView(this);
        list.setDivider(null);
        list.setDividerHeight(0);
        list.setPadding(dp(12), 0, dp(12), 0);
        list.setClipToPadding(false);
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
        root.addView(list, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        TextView foot = new TextView(this);
        foot.setTextSize(10f);
        foot.setPadding(dp(18), dp(6), dp(18), dp(12));
        foot.setText(getString(R.string.fav_foot));
        root.addView(foot);

        return root;
    }

    private void reload() {
        items.clear();
        items.addAll(store.listFavs());
        adapter.notifyDataSetChanged();

        int downloaded = 0;
        for (Store.Fav f : items) if (f.downloaded) downloaded++;
        StringBuilder sb = new StringBuilder(getString(R.string.fav_count_fmt, items.size()));
        if (downloaded > 0) sb.append(getString(R.string.fav_count_dl_fmt, downloaded));
        header.setText(sb.toString());
    }

    /** 一行收藏：缩略图 + 三行文字 + 星标 + 操作。结构照抄「我的下载」。 */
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

        // ---- 左：缩略图（圆角靠外层 FrameLayout 裁切）----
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
        t2.setTextColor(Ui.ACCENT);
        t2.setMaxLines(1);
        t2.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams t2p = Ui.lpMatch();
        t2p.topMargin = dp(2);
        mid.addView(t2, t2p);

        TextView t3 = new TextView(this);
        t3.setId(ID_LINE3);
        t3.setTextSize(10.5f);
        t3.setTextColor(Ui.TEXT_WEAK);
        t3.setMaxLines(1);
        t3.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams t3p = Ui.lpMatch();
        t3p.topMargin = dp(3);
        mid.addView(t3, t3p);

        // 第四行：操作
        LinearLayout acts = Ui.row(this);
        LinearLayout.LayoutParams ap = Ui.lpMatch();
        ap.topMargin = dp(8);
        acts.setGravity(Gravity.CENTER_VERTICAL);
        TextView aMain = actionBtn("");
        aMain.setId(ID_ACT);
        TextView aDetail = actionBtn(getString(R.string.fav_action_detail));
        aDetail.setId(ID_DETAIL);
        acts.addView(aMain, actLp(0));
        acts.addView(aDetail, actLp(1));
        mid.addView(acts, ap);

        row.addView(mid, Ui.lpWeight(1f));

        // ---- 右：星标（实心，点了取消收藏）----
        TextView star = new TextView(this);
        star.setId(android.R.id.button2);
        star.setTextSize(18f);
        star.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        star.setPadding(dp(10), dp(8), dp(10), dp(10));
        row.addView(star, Ui.lpWrap());

        row.setOnClickListener(v -> {
            Object t = v.getTag();
            if (t instanceof Store.Fav) openDetail(((Store.Fav) t).lut);
        });
        row.setClickable(true);

        return row;
    }

    private void bindRow(final View row, final Store.Fav f) {
        row.setTag(f);
        final Lut l = f.lut;

        TextView t1 = row.findViewById(android.R.id.text1);
        TextView t2 = row.findViewById(android.R.id.text2);
        TextView t3 = row.findViewById(ID_LINE3);
        TextView star = row.findViewById(android.R.id.button2);
        ImageView thumb = row.findViewById(android.R.id.icon);

        if (t1 != null) t1.setText(l.line1());

        if (t2 != null) {
            StringBuilder meta = new StringBuilder();
            if (!l.creatorName.isEmpty()) meta.append(l.creatorName);
            // genreLabel() 在空值时返回 "—"，那是给「有题材但显示不出来」兜底的，
            // 专题条目本来就没有题材，显示一个破折号反而是噪音。
            // 这里按空值处理：有就显示，没有就跳过（2026-12-07 实机发现）。
            String genre = l.genreCode.isEmpty() ? "" : l.genreLabel(this);
            if (!genre.isEmpty() && !"—".equals(genre)) {
                if (meta.length() > 0) meta.append("  ·  ");
                meta.append(genre);
            }
            if (!l.photoStyle.isEmpty()) {
                if (meta.length() > 0) meta.append("  ·  ");
                meta.append(l.photoStyle);
            }
            if (meta.length() == 0) {
                t2.setText(getString(R.string.dlpage_no_style));
                t2.setTextColor(Ui.TEXT_WEAK);
            } else {
                t2.setText(meta);
                t2.setTextColor(Ui.ACCENT);
            }
        }

        if (t3 != null) {
            StringBuilder sb = new StringBuilder();
            if (l.downloads > 0) {
                sb.append(getString(R.string.fav_downloads_fmt, Ui.compact(this, l.downloads)));
            }
            SimpleDateFormat df = new SimpleDateFormat("MM-dd", Locale.getDefault());
            if (sb.length() > 0) sb.append("  ·  ");
            sb.append(getString(R.string.fav_saved_fmt, df.format(new Date(f.savedAt))));
            if (f.downloaded) sb.append(getString(R.string.fav_badge_downloaded));
            t3.setText(sb);
        }

        if (star != null) {
            star.setText("★");
            star.setTextColor(Ui.RANK_TOP);
            star.setClickable(true);
            star.setFocusable(false);
            star.setOnClickListener(v -> {
                store.removeFav(l.code);
                toast(getString(R.string.fav_removed_fmt, l.line1()));
                reload();
            });
        }

        // 主操作：已下载 → 导入 LUMIX Lab；没下载 → 去下载
        TextView aMain = row.findViewById(ID_ACT);
        if (aMain != null) {
            aMain.setClickable(true);
            aMain.setFocusable(false);
            if (f.downloaded) {
                aMain.setText(getString(R.string.dlpage_import_lumix));
                aMain.setOnClickListener(v -> doImportLumix());
            } else {
                aMain.setText(getString(R.string.fav_action_goto_download));
                aMain.setOnClickListener(v -> openDetail(l));
            }
        }

        TextView aDetail = row.findViewById(ID_DETAIL);
        if (aDetail != null) {
            aDetail.setClickable(true);
            aDetail.setFocusable(false);
            aDetail.setOnClickListener(v -> openDetail(l));
        }

        // 缩略图
        if (thumb == null) return;
        thumb.setImageDrawable(null);
        if (thumb.getParent() instanceof View) {
            ((View) thumb.getParent()).setBackground(
                    Ui.round(placeholderColor(l), 10f, this, null));
        }

        final String path = l.thumbAfter.isEmpty() ? l.thumbPath : l.thumbAfter;
        if (path.isEmpty()) {
            thumb.setTag(null);
            return;
        }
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

    private int placeholderColor(Lut l) {
        String s = (l.photoStyle == null) ? "" : l.photoStyle.toUpperCase(Locale.ROOT).trim();
        if (s.startsWith("CINELIKE") || s.startsWith("CINE")) return 0x1A00838F;
        switch (s) {
            case "VLOG":            return 0x1A7C4DFF;
            case "LAND":            return 0x1A2E7D32;
            case "PORT":
            case "PORTRAIT":        return 0x1AD81B60;
            case "MONO":
            case "L.MONOCHROME":
            case "L.MONO":
            case "MONOCHROME":      return 0x1A111111;
            case "FLAT":            return 0x1A6D4C41;
            case "NATURAL":         return 0x1A558B2F;
            case "SCENERY":         return 0x1A0277BD;
            default:                return 0x1A00A6A6;
        }
    }

    /**
     * 详情：把 code 回传给 MainActivity 打开发现页那个详情弹层。
     *
     * 这里**可以**用回传 + finish()，和下载列表不同 ——
     * 收藏页是从「我的」进来的二级页，用户看完详情返回「我的」是合理预期；
     * 而下载列表用户往往要连着看好几条，弹回「我的」会很难受（所以那边用本页面板）。
     */
    private void openDetail(Lut l) {
        if (l == null || l.code == null || l.code.isEmpty()) return;
        Intent r = new Intent();
        r.putExtra(SearchActivity.EXTRA_CODE, l.code);
        setResult(RESULT_OK, r);
        finish();
    }

    private void doImportLumix() {
        if (Downloader.launchLumix(this)) {
            toast(getString(R.string.dlpage_import_hint_fmt, Downloader.OUT_DIR));
        } else {
            toast(getString(R.string.dlpage_import_no_lumix_fmt, Downloader.OUT_DIR));
        }
    }

    private void confirmClear() {
        if (items.isEmpty()) { toast(getString(R.string.fav_already_empty)); return; }
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.fav_clear_title))
                .setMessage(getString(R.string.fav_clear_message_fmt, items.size()))
                .setPositiveButton(getString(R.string.fav_clear_ok), (x, w) -> {
                    store.clearFavs();
                    reload();
                    toast(getString(R.string.fav_cleared));
                })
                .setNegativeButton(getString(R.string.common_cancel), null)
                .show();
    }

    private TextView actionBtn(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(12.5f);
        t.setTextColor(Ui.ACCENT);
        t.setTypeface(Ui.medium());
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setEllipsize(null);
        t.setPadding(dp(8), dp(8), dp(8), dp(8));
        t.setBackground(Ui.rippleCard(this, Ui.R_BTN, Ui.LINE));
        return t;
    }

    private LinearLayout.LayoutParams actLp(int index) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        if (index > 0) p.leftMargin = dp(6);
        return p;
    }

    private void toast(String s) {
        Toast2.show(this, s);
    }
}
