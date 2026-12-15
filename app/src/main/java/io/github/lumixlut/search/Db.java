package io.github.lumixlut.search;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

/**
 * 库的「物理层」：只有打开、建表、逐版本迁移。
 *
 * 从这里劈出来的原因：`Store` 原来同时管
 *  ① 表结构与迁移　② SQL 拼装　③ LUT 领域读写　④ 下载表读写
 * 改一处要在 700 多行里找四个地方。现在表结构只在这个文件里，
 * `Store` 继承它，**所有调用点一个都不用改**（`new Store(ctx)` 与
 * `store.query(...)` 等签名不变）。
 *
 * 注意：迁移一律 ALTER/CREATE，**不要 DROP** —— 重建会把用户已同步、
 * 已补齐的整个目录清空，几百条数据白下。
 */
public class Db extends SQLiteOpenHelper {

    static final String NAME = "catalog.db";

    /**
     * v2：新增 thumb_before / thumb_after（滑动对比用的官方样张）。
     * v3：新增 dl 表（本工具下载过的 .cube 记录）。
     * v4：dl 表新增 pinned（下载列表内置顶）。
     * v5：新增 fav 表（愿望清单：没下载过的 LUT 也能收藏）。
     * v6：25 周年专题的 3 条也写进 lut 表，收藏才能关联到。
     * v7：逐条记录成功获取详情时使用的语言，旧数据保留为未知。
     */
    static final int VERSION = 7;

    /** 存一份 Context 给 seedAnniv 用（专题条目的简介要按语言取）。 */
    private final Context appCtx;

    public Db(Context ctx) {
        super(ctx, NAME, null, VERSION);
        this.appCtx = ctx.getApplicationContext() != null ? ctx.getApplicationContext() : ctx;
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE lut ("
                + "code TEXT PRIMARY KEY,"
                + "title TEXT,"
                + "creator_code TEXT,"
                + "creator_name TEXT,"
                + "genre_code TEXT,"
                + "photo_style TEXT,"
                + "country_code TEXT,"
                + "downloads INTEGER DEFAULT 0,"
                + "overview TEXT,"
                + "thumb_path TEXT,"
                + "thumb_before TEXT,"
                + "thumb_after TEXT,"
                + "enriched INTEGER DEFAULT 0,detail_lang TEXT)");
        db.execSQL("CREATE INDEX ix_dl ON lut(downloads DESC)");
        db.execSQL("CREATE INDEX ix_style ON lut(photo_style)");
        createDlTable(db);
        createFavTable(db);
        seedAnniv(db, appCtx);
    }

    static void createDlTable(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS dl ("
                + "code TEXT PRIMARY KEY,"
                + "cube_name TEXT,"
                + "bytes INTEGER DEFAULT 0,"
                + "uri TEXT,"
                + "display_path TEXT,"
                + "saved_at INTEGER DEFAULT 0,"
                + "title TEXT,"
                + "creator_name TEXT,"
                + "pinned INTEGER DEFAULT 0)");
        db.execSQL("CREATE INDEX IF NOT EXISTS ix_dl_time ON dl(saved_at DESC)");
    }

    /**
     * 愿望清单表。
     *
     * **只存 code，不存标题/缩略图**：数据全在 lut 表里，收藏只是一个「标记」。
     * 好处是 LUT 改名、换样张、下载量变化都会自动跟着变，不用回填。
     *
     * 和 dl.pinned 的区别：pinned 是「我下过的里面挑几个置顶」，
     * fav 是「我还没下但想留着」。两个概念，两张表，互不干扰。
     */
    static void createFavTable(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS fav ("
                + "code TEXT PRIMARY KEY,"
                + "saved_at INTEGER DEFAULT 0)");
        db.execSQL("CREATE INDEX IF NOT EXISTS ix_fav_time ON fav(saved_at DESC)");
    }

    /**
     * 每次打开库都补一遍专题条目。
     *
     * 放在 onOpen 而不是只在 onCreate/onUpgrade：
     *   1. 专题文案、缩略图路径改了以后，**升级即生效**，不用再写迁移脚本
     *   2. v6 之前已经建好的库（比如从 v5 升上来的）也能补上
     *
     * 用 REPLACE 覆盖是安全的：这 3 条的数据源是代码里的常量，
     * 不存在「用户改过不该覆盖」的字段（enriched 恒为 true）。
     */
    @Override
    public void onOpen(SQLiteDatabase db) {
        super.onOpen(db);
        try { seedAnniv(db, appCtx); } catch (Exception ignored) { }
    }

    /**
     * 把 25 周年专题的 3 条也写进 `lut` 表。
     *
     * 【为什么要写进来】
     * 专题条目原本只存在于 {@link Anniv25#ITEMS}（硬编码），不进数据库。
     * 但收藏表是靠 `INNER JOIN lut ON lut.code = fav.code` 查的——
     * lut 里没有它们，收藏就查不出来，收藏页会是空的。
     *
     * 与其为专题单开一套收藏逻辑（两套渲染、两套查询），不如直接让它们
     * 成为 lut 表里的普通条目：收藏、搜索、统计全部自动复用。
     *
     * 【会不会污染「共 N 枚」的统计】
     * 会。`store.count()` 从 210 变成 213。这是**有意的**——用户视角里
     * 它们就是可用的 LUT，算进去才一致。发现页顶部那个「全部 213」
     * 是按 {@link Store.Filter} 查的，专题条目 genreCode 为空，不会混进
     * 题材筛选的结果里，只会在「全部」中出现。
     */
    static void seedAnniv(SQLiteDatabase db, android.content.Context c) {
        for (Anniv25.Item it : Anniv25.ITEMS) {
            Lut l = it.toLut(c);
            db.execSQL("INSERT OR REPLACE INTO lut ("
                            + "code,title,creator_code,creator_name,genre_code,photo_style,"
                            + "country_code,downloads,overview,thumb_path,thumb_before,"
                            + "thumb_after,enriched) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)",
                    new Object[]{l.code, l.title, l.creatorCode, l.creatorName,
                            l.genreCode, l.photoStyle, l.countryCode, l.downloads,
                            l.overview, l.thumbPath, l.thumbBefore, l.thumbAfter,
                            l.enriched ? 1 : 0});
        }
    }

    /**
     * 逐版本迁移，全部用 ALTER/CREATE，不 DROP。
     * 重建会把用户已同步/已补齐的整个目录清空，几百条数据白下。
     */
    @Override
    public void onUpgrade(SQLiteDatabase db, int o, int n) {
        // Existing rows have no reliable language after a partial refresh.
        if (o < 7) db.execSQL("ALTER TABLE lut ADD COLUMN detail_lang TEXT");
        if (o < 2) {
            try { db.execSQL("ALTER TABLE lut ADD COLUMN thumb_before TEXT"); }
            catch (Exception ignored) { }
            try { db.execSQL("ALTER TABLE lut ADD COLUMN thumb_after TEXT"); }
            catch (Exception ignored) { }
            try { db.execSQL("UPDATE lut SET thumb_after = thumb_path WHERE thumb_after IS NULL"); }
            catch (Exception ignored) { }
        }
        if (o < 3) {
            try { createDlTable(db); } catch (Exception ignored) { }
        }
        if (o < 4) {
            // 老库的 dl 表没有 pinned：补一列，默认 0（未收藏）。
            // 用 try 包住是因为「v3 之前就建过 dl 表但结构略异」的脏库可能已经有过这列。
            try { db.execSQL("ALTER TABLE dl ADD COLUMN pinned INTEGER DEFAULT 0"); }
            catch (Exception ignored) { }
        }
        if (o < 5) {
            try { createFavTable(db); } catch (Exception ignored) { }
        }
        // 专题条目每次升级都要补：v6 之前的老库没有这 3 条
        if (o < 6) {
            try { seedAnniv(db, appCtx); } catch (Exception ignored) { }
        }
    }
}
