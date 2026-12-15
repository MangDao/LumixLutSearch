package io.github.lumixlut.search;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 本地目录库。
 *
 * 因为服务端【无全文检索】且【不支持排序】，检索与排序一律在本地做。
 * 库里的字段全部对应服务端真实响应字段，无推断列。
 */
public class Store extends Db {

    /**
     * 表结构与迁移都在 {@link Db}（父类）里。这里只放领域读写：
     * LUT 的查询/排行/分面统计，以及 dl 表的增删查。
     *
     * 为什么用「继承」而不是「持有 + 门面转发」：调用点（`MainActivity` 里 40 处
     * `store.ranking(...)` / `store.byCode(...)`）**一个都不用改**，diff 里全是搬移，
     * review 时只需要看 SQL 有没有搬家搬丢条件。
     */
    public Store(Context ctx) { super(ctx); }

    // ======================================================== LUT 读：转发给 LutSql
    // 本类只留"对外契约"（同名、同签名），SQL 全在 LutSql 里。

    public List<Lut> query(Filter f) { return LutSql.query(getReadableDatabase(), f); }

    public int countPrefix(String kw) {
        return LutSql.countPrefix(getReadableDatabase(), kw);
    }

    public List<Lut> suggest(String query, int limit) {
        return LutSql.suggest(getReadableDatabase(), query, limit);
    }

    public int count() { return LutSql.count(getReadableDatabase()); }

    public int enrichedCount() { return LutSql.enrichedCount(getReadableDatabase()); }

    public List<String> pendingDetails(String lang, boolean includeSamples) {
        return LutSql.pendingDetails(getReadableDatabase(), lang, includeSamples);
    }

    public List<String> pendingEnrich(int max) {
        return LutSql.pendingEnrich(getReadableDatabase(), max);
    }

    public int pendingEnrichCount() {
        return LutSql.pendingEnrichCount(getReadableDatabase());
    }

    public Map<String, int[]> styleStats() {
        return LutSql.styleStats(getReadableDatabase());
    }

    public List<String[]> countryCounts() {
        return LutSql.countryCounts(getReadableDatabase());
    }

    public List<Lut> ranking(int limit, String genre) {
        return LutSql.ranking(getReadableDatabase(), limit, genre);
    }

    public List<Lut> rankingBy(int limit, Filter f) {
        return LutSql.rankingBy(getReadableDatabase(), limit, f);
    }

    public Lut byCode(String code) { return LutSql.byCode(getReadableDatabase(), code); }

    public List<Creator> topCreators(int limit, int minCount, Filter f) {
        return LutSql.topCreators(getReadableDatabase(), limit, minCount, f);
    }

    public int countGenre(String genre) {
        return LutSql.countGenre(getReadableDatabase(), genre);
    }

    public Map<String, Integer> facetCounts(Filter f, String dim) {
        return LutSql.facetCounts(getReadableDatabase(), f, dim);
    }

    public Grouped searchGrouped(Filter f, int limitPerGroup) {
        return LutSql.searchGrouped(getReadableDatabase(), f, limitPerGroup);
    }

    /** 批量写入/更新列表数据。不会覆盖已有的 photo_style / overview。 */
    public void upsertList(List<Lut> list) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            for (Lut l : list) {
                // Compatible with SQLite before UPSERT. Both writes share the batch transaction.
                db.execSQL("INSERT OR IGNORE INTO lut(code) VALUES(?)", new Object[]{l.code});
                db.execSQL("UPDATE lut SET "
                                + "title=COALESCE(NULLIF(?,''),title,''),"
                                + "creator_code=COALESCE(NULLIF(?,''),creator_code,''),"
                                + "creator_name=COALESCE(NULLIF(?,''),creator_name,''),"
                                + "genre_code=COALESCE(NULLIF(?,''),genre_code),"
                                + "country_code=COALESCE(NULLIF(?,''),country_code),"
                                + "downloads=MAX(?,COALESCE(downloads,0)),"
                                + "thumb_path=COALESCE(NULLIF(?,''),thumb_path,''),"
                                + "thumb_before=COALESCE(NULLIF(?,''),thumb_before),"
                                + "thumb_after=COALESCE(NULLIF(?,''),thumb_after)"
                                + " WHERE code=?",
                        new Object[]{l.title, l.creatorCode, l.creatorName, l.genreCode,
                                l.countryCode, l.downloads, l.thumbPath, l.thumbBefore,
                                l.thumbAfter, l.code});
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    /** 写入详情（补齐格调与简介）。 */
    public boolean upsertDetail(Lut l, String lang) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put("photo_style", l.photoStyle);
        v.put("overview", l.overview);
        v.put("enriched", 1);
        v.put("detail_lang", lang);
        if (!l.title.isEmpty()) v.put("title", l.title);
        if (l.downloads > 0) v.put("downloads", l.downloads);
        // 详情接口是唯一会返回 path_original 的地方，所以这里必须写
        if (!l.thumbBefore.isEmpty()) v.put("thumb_before", l.thumbBefore);
        if (!l.thumbAfter.isEmpty()) v.put("thumb_after", l.thumbAfter);
        return db.update("lut", v, "code=?", new String[]{l.code}) == 1;
    }

    // ------------------------------------------------------------ 查询

    /** 排序方式。服务端不支持排序，一律本地做。 */
    public static final int SORT_DOWNLOADS = 0;   // 下载量降序
    public static final int SORT_TITLE = 1;       // 名称

    /**
     * 检索条件。
     *
     * 题材/格调/国家都是【多选】—— 同一维度内 OR，维度之间 AND。
     * 例：题材选(视频) + 格调选(LAND,PORT) → 视频 且 格调是 LAND 或 PORT。
     */
    public static class Filter {
        /**
         * 字符串字段一律默认空串，不是 null。
         *
         * 之前留成 null 导致过一次必崩：调用方按「有就 trim / isEmpty」写，
         * 一进页面就 NPE。空串让所有判空写法天然安全。
         */
        public String keyword = "";
        public final List<String> genres = new ArrayList<>();
        public final List<String> styles = new ArrayList<>();
        public final List<String> countries = new ArrayList<>();
        public String creator = "";
        public boolean enrichedOnly;
        public int sort = SORT_DOWNLOADS;
        public int limit = 500;

        /** Snapshot mutable selections on the UI thread before dispatching a query. */
        public Filter copy() {
            Filter out = new Filter();
            out.keyword = keyword == null ? "" : keyword;
            out.creator = creator == null ? "" : creator;
            out.genres.addAll(genres);
            out.styles.addAll(styles);
            out.countries.addAll(countries);
            out.enrichedOnly = enrichedOnly;
            out.sort = sort;
            out.limit = limit;
            return out;
        }

        public void reset(boolean showGenres, boolean showSort) {
            if (showGenres) {
                genres.clear();
                creator = "";
            }
            styles.clear();
            countries.clear();
            if (showSort) sort = SORT_DOWNLOADS;
        }

        public boolean isEmpty() {
            return genres.isEmpty() && styles.isEmpty() && countries.isEmpty()
                    && creator.isEmpty() && keyword.trim().isEmpty();
        }

        public int activeCount() {
            return genres.size() + styles.size() + countries.size();
        }
    }


    /** 库里是否已有可搜索的数据。 */
    public boolean hasData() { return count() > 0; }

    /** 是否已完成全量格调补齐。 */
    public boolean isFullyEnriched() {
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM lut WHERE enriched=0", null)) {
            return c.moveToFirst() && c.getInt(0) == 0 && count() > 0;
        }
    }

    // ============================================================ 首页 / 榜单

    /** 创作者榜一行：code / 名字 / 条数 / 总下载量。 */
    public static class Creator {
        public String code = "";
        public String name = "";
        public int count = 0;
        public int downloads = 0;
    }

    // ------------------------------------------------------------ 分面计数

    public static final String FACET_GENRE = "genre";
    public static final String FACET_STYLE = "style";
    public static final String FACET_COUNTRY = "country";

    /**
     * 分组搜索的结果。
     *
     * 分成两组而不是一组，是因为「标题命中」和「只在简介里出现」的
     * 相关性差很多 —— 混在一起会让真正想找的那条被淹没。
     */
    public static class Grouped {
        public final List<Lut> byName = new ArrayList<>();   // 标题/创作者/code 命中
        public final List<Lut> byDesc = new ArrayList<>();   // 仅简介命中
        public int total() { return byName.size() + byDesc.size(); }
    }

    // ============================================================ 下载记录

    /**
     * 本工具下载过的一枚 .cube。
     *
     * v2.6 新增四个字段（thumbPath / photoStyle / genreCode / pinned）：
     * 前三个是列表要显示「有图的卡片」而从 lut 表 JOIN 出来的，不是 dl 表自己的列；
     * pinned 才是 dl 表真实的新列（收藏）。
     */
    public static class Dl {
        public String code = "";
        public String cubeName = "";
        public int bytes = 0;
        public String uri = "";
        public String displayPath = "";
        public long savedAt = 0L;
        public String title = "";
        public String creatorName = "";

        // ---- 以下三个来自 LEFT JOIN lut，只用于显示，不写回 dl 表 ----
        /** 套用该 LUT 后的官方样张地址（为空表示 lut 表里没这条，或没抓到详情）。 */
        public String thumbPath = "";
        /** 格调，如 LAND / PORT / VLOG。 */
        public String photoStyle = "";
        /** 题材：movie / still。 */
        public String genreCode = "";

        /** 是否已收藏（dl.pinned）。 */
        public boolean pinned = false;

        /** 供列表显示的一行。 */
        public String line1() { return title.isEmpty()
                ? (cubeName.isEmpty() ? code : cubeName) : title; }

        /**
         * 副标题：创作者 · 题材 · 格调。
         *
         * 旧的 line2 用文件名打头，用户完全看不出风格；现在标题走 line1、
         * 这里补「题材/格调」两个最有辨识度的维度，缩略图再补一层视觉信息。
         */
        public String line2() {
            return line2(null);
        }

        public String line2(android.content.Context c) {
            StringBuilder sb = new StringBuilder();
            if (!creatorName.isEmpty()) sb.append(creatorName);
            String genre = c == null ? genreLabel() : genreLabel(c);
            if (!genre.isEmpty()) {
                if (sb.length() > 0) sb.append("  ·  ");
                sb.append(genre);
            }
            if (!photoStyle.isEmpty()) {
                if (sb.length() > 0) sb.append("  ·  ");
                sb.append(photoStyle);
            }
            return sb.toString();
        }

        /** movie → 视频，still → 照片。与 Lut.genreLabel 保持一致（无 Context 的兜底）。 */
        public String genreLabel() {
            if ("movie".equals(genreCode)) return "视频";
            if ("still".equals(genreCode)) return "照片";
            return "";
        }

        /** 带 Context 的版本，跟随界面语言。见 Lut.genreLabel(Context) 的注释。 */
        public String genreLabel(android.content.Context c) {
            if ("movie".equals(genreCode)) return c.getString(R.string.filter_genre_movie);
            if ("still".equals(genreCode)) return c.getString(R.string.filter_genre_still);
            return "";
        }

        /**
         * 第三行小字：文件名 + 大小。
         *
         * **不要把这两样合成一个字符串再交给单行 MIDDLE 截断** ——
         * 文件名一长（如 "Warming Light.cube"），中间的数字就会被吃掉，
         * 屏幕上只剩 "...0 B"，看起来像文件是 0 字节。2026-12-07 实机发现。
         *
         * 现在只返回文件名，大小由界面单独放一个权重小的 TextView 右对齐，
         * 两者互不挤占。
         */
        public String line3() {
            return cubeName.isEmpty() ? code : cubeName;
        }

        /** 文件大小，单独显示用。 */
        public String sizeText() {
            if (bytes <= 0) return "";
            if (bytes >= 1024 * 1024) {
                return String.format(Locale.US, "%.1f MB", bytes / 1048576.0);
            }
            if (bytes >= 1024) {
                return String.format(Locale.US, "%.0f KB", bytes / 1024.0);
            }
            return bytes + " B";
        }
    }

    // ======================================================== 下载表：转发给 DlSql

    /**
     * 记录一次下载（给不在目录里的条目用 —— 比如松影 25 周年那套，它没有 Lut 对象）。
     */
    public void recordDownload(String code, String title, String creatorName,
                               String cubeName, int bytes, String uri, String displayPath) {
        Lut l = new Lut();
        l.code = code;
        l.title = title;
        l.creatorName = creatorName;
        recordDownload(l, cubeName, bytes, uri, displayPath);
    }

    public void recordDownload(Lut l, String cubeName, int bytes,
                               String uri, String displayPath) {
        DlSql.recordDownload(getWritableDatabase(), l, cubeName, bytes, uri, displayPath);
    }

    public List<Dl> listDownloads() {
        return DlSql.listDownloads(getReadableDatabase());
    }

    public void removeDownload(String code) {
        DlSql.removeDownload(getWritableDatabase(), code);
    }

    public void clearDownloads() {
        DlSql.clearDownloads(getWritableDatabase());
    }

    /** 切换收藏。返回切换后的状态。 */
    public boolean togglePin(String code) {
        return DlSql.togglePinned(getWritableDatabase(), code);
    }

    public int pinnedCount() {
        return DlSql.pinnedCount(getReadableDatabase());
    }

    /** 只清未收藏的记录，返回删掉的条数。 */
    public int clearUnpinned() {
        return DlSql.clearUnpinned(getWritableDatabase());
    }

    public int dlCount() {
        return DlSql.dlCount(getReadableDatabase());
    }

    // ============================================================ 愿望清单

    /**
     * 一条收藏记录：LUT 本身 + 收藏时间 + 是否已下载。
     *
     * 携带完整 {@link Lut} 而不是只存 code，是为了让收藏列表能直接复用
     * 卡片渲染（缩略图、格调、下载量都在 Lut 里）。数据来自 JOIN，不是冗余存储。
     */
    public static class Fav {
        public Lut lut = new Lut();
        public long savedAt = 0L;
        /** 这条是否已下载到本地（决定按钮显示「导入 LUMIX Lab」还是「去下载」）。 */
        public boolean downloaded = false;
    }

    public void addFav(String code) {
        FavSql.add(getWritableDatabase(), code);
    }

    public void removeFav(String code) {
        FavSql.remove(getWritableDatabase(), code);
    }

    /** 切换收藏，返回切换后的状态。 */
    public boolean toggleFav(String code) {
        return FavSql.toggle(getWritableDatabase(), code);
    }

    public boolean isFav(String code) {
        return FavSql.isFav(getReadableDatabase(), code);
    }

    public List<Fav> listFavs() {
        return FavSql.list(getReadableDatabase());
    }

    public java.util.Set<String> favCodes() {
        return FavSql.allCodes(getReadableDatabase());
    }

    public int favCount() {
        return FavSql.count(getReadableDatabase());
    }

    public void clearFavs() {
        FavSql.clear(getWritableDatabase());
    }
}
