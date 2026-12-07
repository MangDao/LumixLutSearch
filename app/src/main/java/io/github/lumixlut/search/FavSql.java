package io.github.lumixlut.search;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 愿望清单表 `fav` 的全部读写。
 *
 * 表结构在 {@link Db}（`createFavTable`）。这张表只存 code + 收藏时间，
 * 标题/缩略图/格调全部靠 JOIN {@code lut} 拿——理由见 Db 里的注释。
 *
 * 和 {@code dl.pinned} 的分工：
 *   pinned = 「我下过的里面挑几个置顶」（下载列表内部排序）
 *   fav    = 「我还没下但想留着」（跨全库的愿望清单）
 * 两者独立，一个 LUT 可以既下载又收藏，也可以只收藏不下载。
 */
public final class FavSql {

    private FavSql() { }

    static void add(SQLiteDatabase db, String code) {
        if (code == null || code.isEmpty()) return;
        ContentValues v = new ContentValues();
        v.put("code", code);
        v.put("saved_at", System.currentTimeMillis());
        db.insertWithOnConflict("fav", null, v, SQLiteDatabase.CONFLICT_REPLACE);
    }

    static void remove(SQLiteDatabase db, String code) {
        db.delete("fav", "code=?", new String[]{code});
    }

    /** 切换收藏，返回切换后的状态。 */
    static boolean toggle(SQLiteDatabase db, String code) {
        if (isFav(db, code)) {
            remove(db, code);
            return false;
        }
        add(db, code);
        return true;
    }

    static boolean isFav(SQLiteDatabase db, String code) {
        if (code == null || code.isEmpty()) return false;
        try (Cursor c = db.rawQuery("SELECT 1 FROM fav WHERE code=?", new String[]{code})) {
            return c.moveToFirst();
        }
    }

    static int count(SQLiteDatabase db) {
        try (Cursor c = db.rawQuery("SELECT COUNT(*) FROM fav", null)) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }

    /**
     * 收藏的 LUT 列表，最近收藏的在最前。
     *
     * INNER JOIN：lut 表里没有的 code 自动过滤（那种条目没标题没图、
     * 点了也进不去详情，留着只是空壳）。
     *
     * 顺带用子查询标出「是否已下载」，省得 Java 层再查一遍。
     */
    static List<Store.Fav> list(SQLiteDatabase db) {
        List<Store.Fav> out = new ArrayList<>();
        try (Cursor c = db.rawQuery(
                "SELECT l.code,l.title,l.creator_code,l.creator_name,l.genre_code,"
                        + "l.photo_style,l.country_code,l.downloads,l.overview,"
                        + "l.thumb_path,l.thumb_before,l.thumb_after,l.enriched,"
                        + "f.saved_at,"
                        + "(SELECT 1 FROM dl WHERE dl.code = l.code) AS downloaded"
                        + " FROM fav f INNER JOIN lut l ON l.code = f.code"
                        + " ORDER BY f.saved_at DESC", null)) {
            while (c.moveToNext()) {
                Store.Fav f = new Store.Fav();
                f.lut.code = LutSql.nz(c.getString(0));
                f.lut.title = LutSql.nz(c.getString(1));
                f.lut.creatorCode = LutSql.nz(c.getString(2));
                f.lut.creatorName = LutSql.nz(c.getString(3));
                f.lut.genreCode = LutSql.nz(c.getString(4));
                f.lut.photoStyle = LutSql.nz(c.getString(5));
                f.lut.countryCode = LutSql.nz(c.getString(6));
                f.lut.downloads = c.getInt(7);
                f.lut.overview = LutSql.nz(c.getString(8));
                f.lut.thumbPath = LutSql.nz(c.getString(9));
                f.lut.thumbBefore = LutSql.nz(c.getString(10));
                f.lut.thumbAfter = LutSql.nz(c.getString(11));
                f.lut.enriched = c.getInt(12) != 0;
                f.savedAt = c.getLong(13);
                f.downloaded = c.getInt(14) != 0;
                out.add(f);
            }
        }
        return out;
    }

    /** 一次取出所有收藏的 code，给列表批量标星用（避免每行查一次库）。 */
    static Set<String> allCodes(SQLiteDatabase db) {
        Set<String> out = new HashSet<>();
        try (Cursor c = db.rawQuery("SELECT code FROM fav", null)) {
            while (c.moveToNext()) {
                String code = c.getString(0);
                if (code != null) out.add(code);
            }
        }
        return out;
    }

    static void clear(SQLiteDatabase db) {
        db.delete("fav", null, null);
    }
}
