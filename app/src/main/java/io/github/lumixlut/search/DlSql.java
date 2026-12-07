package io.github.lumixlut.search;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.util.ArrayList;
import java.util.List;

/**
 * 下载记录表 `dl` 的全部读写。
 *
 * 表结构在 {@link Db}（`createDlTable`），LUT 的查询在 {@link LutSql}；
 * 这里只管"本工具下载过哪些 .cube"。
 *
 * 为什么单独一个表而不是每次扫 MediaStore：扫盘在 Android 11+ 受 scoped storage
 * 限制、也不记得这枚 .cube 对应哪条 LUT（缩略图/格调都没法显示）。
 *
 * 方法都是静态、显式接 `SQLiteDatabase`；`Store` 里保留同名薄封装，
 * 所以 `DownloadsActivity` 的调用点一个字都不用改。
 *
 * ===== v2.6 起：列表查询改为 LEFT JOIN lut =====
 *
 * 用户反馈「下载列表只有文字，想不起来是什么风格」。缩略图其实一直都在
 * `lut.thumb_after` 里，只是 `dl` 表没存。两个选择：
 *   ① 给 dl 加 thumb 列并回写 —— 要处理「老记录没图」的回填，且图址一变就过期
 *   ② 查询时 JOIN 回 lut —— 一条 SQL 解决，图/格调/题材全是最新的
 *
 * 选 ②：`dl.code` 与 `lut.code` 本来就是同一个主键，JOIN 零成本（最多几十行）。
 * 坏处是「lut 表被清空」时会丢图 —— 但那种情况下 App 本身也搜不到东西了，
 * 列表退化成纯文字，不会崩，可接受。
 */
public final class DlSql {

    private DlSql() { }

    /**
     * 记录一次成功下载。
     *
     * 同一 code 重复下载时覆盖（文件名可能因改名而不同，以最后一次为准）。
     *
     * **注意 pinned 不能被覆盖**：用户收藏过的条目重新下载一次，
     * 不该悄悄取消收藏。所以这里先查旧值再带上，而不是直接 INSERT REPLACE。
     */
    static void recordDownload(SQLiteDatabase db, Lut l, String cubeName, int bytes,
                               String uri, String displayPath) {
        int oldPinned = 0;
        try (Cursor c = db.rawQuery("SELECT pinned FROM dl WHERE code=?", new String[]{l.code})) {
            if (c.moveToFirst()) oldPinned = c.getInt(0);
        } catch (Exception ignored) {
            // v4 之前的老库没有 pinned 列时走这里；按未收藏处理即可
        }

        ContentValues v = new ContentValues();
        v.put("code", l.code);
        v.put("cube_name", cubeName);
        v.put("bytes", bytes);
        v.put("uri", uri == null ? "" : uri);
        v.put("display_path", displayPath == null ? "" : displayPath);
        v.put("saved_at", System.currentTimeMillis());
        v.put("title", l.title);
        v.put("creator_name", l.creatorName);
        v.put("pinned", oldPinned);
        db.insertWithOnConflict("dl", null, v, SQLiteDatabase.CONFLICT_REPLACE);
    }

    /**
     * 全部下载记录，最近的在最前。
     *
     * 顺带把 lut 表里的缩略图与格调带出来给列表渲染用（LEFT JOIN：
     * 就算 lut 里找不到这条也不会漏掉记录本身）。
     *
     * 排序：收藏的永远在前，组内再按时间倒序。
     */
    static List<Store.Dl> listDownloads(SQLiteDatabase db) {
        List<Store.Dl> out = new ArrayList<>();
        try (Cursor c = db.rawQuery(
                "SELECT d.code,d.cube_name,d.bytes,d.uri,d.display_path,d.saved_at,"
                        + "d.title,d.creator_name,d.pinned,"
                        + "l.thumb_after,l.thumb_path,l.photo_style,l.genre_code"
                        + " FROM dl d LEFT JOIN lut l ON l.code = d.code"
                        + " ORDER BY d.pinned DESC, d.saved_at DESC", null)) {
            while (c.moveToNext()) {
                Store.Dl d = new Store.Dl();
                d.code = LutSql.nz(c.getString(0));
                d.cubeName = LutSql.nz(c.getString(1));
                d.bytes = c.getInt(2);
                d.uri = LutSql.nz(c.getString(3));
                d.displayPath = LutSql.nz(c.getString(4));
                d.savedAt = c.getLong(5);
                d.title = LutSql.nz(c.getString(6));
                d.creatorName = LutSql.nz(c.getString(7));
                d.pinned = c.getInt(8) != 0;

                // 缩略图：优先「套用后」的样张，退到通用 thumb_path
                String after = LutSql.nz(c.getString(9));
                String path  = LutSql.nz(c.getString(10));
                d.thumbPath = after.isEmpty() ? path : after;
                d.photoStyle = LutSql.nz(c.getString(11));
                d.genreCode  = LutSql.nz(c.getString(12));
                out.add(d);
            }
        }
        return out;
    }

    /** 切换收藏状态，返回切换后的值。 */
    static boolean togglePinned(SQLiteDatabase db, String code) {
        int cur = 0;
        try (Cursor c = db.rawQuery("SELECT pinned FROM dl WHERE code=?", new String[]{code})) {
            if (c.moveToFirst()) cur = c.getInt(0);
        }
        int next = (cur != 0) ? 0 : 1;
        ContentValues v = new ContentValues();
        v.put("pinned", next);
        db.update("dl", v, "code=?", new String[]{code});
        return next != 0;
    }

    static int pinnedCount(SQLiteDatabase db) {
        try (Cursor c = db.rawQuery("SELECT COUNT(*) FROM dl WHERE pinned=1", null)) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }

    static void removeDownload(SQLiteDatabase db, String code) {
        db.delete("dl", "code=?", new String[]{code});
    }

    static void clearDownloads(SQLiteDatabase db) {
        db.delete("dl", null, null);
    }

    /**
     * 只清未收藏的记录。
     *
     * 收藏是用户主动标记「这个我要留着」的信号，清空时绕开它更符合预期；
     * 想连收藏一起清，先取消收藏再清即可。
     */
    static int clearUnpinned(SQLiteDatabase db) {
        try {
            return db.delete("dl", "pinned=0", null);
        } catch (Exception e) {
            return 0;
        }
    }

    static int dlCount(SQLiteDatabase db) {
        try (Cursor c = db.rawQuery("SELECT COUNT(*) FROM dl", null)) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }
}
