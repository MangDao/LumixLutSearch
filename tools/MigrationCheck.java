package io.github.lumixlut.search;

import java.util.*;

// JVM-only doubles used by check_jdbc.py, never packaged with the Android app.
class Context {
    Context getApplicationContext() { return this; }
}

abstract class SQLiteOpenHelper {
    SQLiteOpenHelper(Context c, String name, Object factory, int version) {}
    public abstract void onCreate(SQLiteDatabase db);
    public abstract void onUpgrade(SQLiteDatabase db, int oldVersion, int version);
    public void onOpen(SQLiteDatabase db) {}
}

class Anniv25 {
    static final List<Item> ITEMS = List.of(new Item());
    static Object byLutCode(String code) { return code.equals("local") ? ITEMS.get(0) : null; }
    static class Item {
        Lut toLut(Context context) {
            Lut l = new Lut();
            l.code = "local";
            l.enriched = true;
            return l;
        }
    }
}

class MigrationCheck {
    static Set<String> columns(SQLiteDatabase db, String table) {
        Set<String> result = new TreeSet<>();
        try (Cursor c = db.rawQuery("PRAGMA table_info(" + table + ")", null)) {
            while (c.moveToNext()) result.add(c.getString(1) + ":" + c.getString(2) + ":" + c.getInt(5));
        }
        return result;
    }

    static int scalar(SQLiteDatabase db, String sql) {
        try (Cursor c = db.rawQuery(sql, null)) {
            assert c.moveToFirst();
            return c.getInt(0);
        }
    }

    static void run() throws Exception {
        Db helper = new Db(new Context());
        SQLiteDatabase fresh = new SQLiteDatabase();
        helper.onCreate(fresh);
        assert Db.VERSION == 7;
        for (int old = 1; old <= 6; old++) {
            SQLiteDatabase db = new SQLiteDatabase();
            // Reconstruct the historical columns described by Db.onUpgrade.
            db.execSQL("CREATE TABLE lut(code TEXT PRIMARY KEY,title TEXT,creator_code TEXT,"
                    + "creator_name TEXT,genre_code TEXT,photo_style TEXT,country_code TEXT,"
                    + "downloads INTEGER DEFAULT 0,overview TEXT,thumb_path TEXT,"
                    + (old >= 2 ? "thumb_before TEXT,thumb_after TEXT," : "")
                    + "enriched INTEGER DEFAULT 0)");
            db.execSQL("CREATE INDEX ix_dl ON lut(downloads DESC)");
            db.execSQL("CREATE INDEX ix_style ON lut(photo_style)");
            db.execSQL("INSERT INTO lut(code,title,overview,thumb_path,enriched) VALUES('A','film','keep','path',1)");
            if (old == 3) {
                db.execSQL("CREATE TABLE dl(code TEXT PRIMARY KEY,cube_name TEXT,bytes INTEGER DEFAULT 0,"
                        + "uri TEXT,display_path TEXT,saved_at INTEGER DEFAULT 0,title TEXT,creator_name TEXT)");
            } else if (old > 3) {
                Db.createDlTable(db);
            }
            if (old >= 3) db.execSQL("INSERT INTO dl(code,cube_name) VALUES('A','file.cube')");
            if (old >= 4) db.execSQL("UPDATE dl SET pinned=1 WHERE code='A'");
            if (old >= 5) {
                Db.createFavTable(db);
                db.execSQL("INSERT INTO fav(code,saved_at) VALUES('A',456)");
            }
            if (old == 6) Db.seedAnniv(db, new Context());
            Set<String> before = columns(db,"lut");
            db.beginTransaction();
            try {
                helper.onUpgrade(db, old, Db.VERSION);
                // Simulate a failed upgrade by deliberately rolling back the DDL.
            } finally {
                db.endTransaction();
            }
            assert before.equals(columns(db,"lut"));
            db.beginTransaction();
            try {
                helper.onUpgrade(db, old, Db.VERSION);
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }
            helper.onOpen(db);
            helper.onOpen(db);
            for (String t : List.of("lut","dl","fav")) {
                assert columns(db,t).equals(columns(fresh,t)) : old + " " + t;
            }
            assert scalar(db,"SELECT COUNT(*) FROM lut WHERE code='local'")==1;
            assert scalar(db,"SELECT COUNT(*) FROM lut WHERE code='A' AND overview='keep' AND detail_lang IS NULL")==1;
            assert scalar(db,"SELECT COUNT(*) FROM sqlite_master WHERE type='index' AND name IN ('ix_dl','ix_style')")==2;
            if (old == 1) assert scalar(db,"SELECT COUNT(*) FROM lut WHERE thumb_after='path'")==1;
            if (old >= 3) assert scalar(db,"SELECT COUNT(*) FROM dl WHERE cube_name='file.cube'")==1;
            if (old >= 4) assert scalar(db,"SELECT pinned FROM dl WHERE code='A'")==1;
            if (old >= 5) assert scalar(db,"SELECT saved_at FROM fav WHERE code='A'")==456;
            db.conn.close();
        }
        fresh.conn.close();
        System.out.println("PASS reconstructed v1-v6 to v7, rollback, reopen, pins, favorites, metadata");
    }
}
