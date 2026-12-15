"""Run production SQL and Java binding order against a supplied Xerial JDBC jar (JDK 17)."""
from pathlib import Path
import argparse
import subprocess
import tempfile
import re

parser = argparse.ArgumentParser()
parser.add_argument('jar',type=Path)
parser.add_argument('--rounds',type=int,default=10)
parser.add_argument('--delay',type=int,default=0,help='pause between rounds, ms')
args = parser.parse_args()
src = Path(__file__).resolve().parents[1]/'app/src/main/java/io/github/lumixlut/search'
read = lambda name: (src/(name+'.java')).read_text('utf8')
store = read('Store')
lut = read('Lut')
schema = read('Db')
create = schema[schema.index('db.execSQL("CREATE TABLE lut'):schema.index('db.execSQL("CREATE INDEX ix_dl')]
upgrade = re.search(r'db.execSQL\("ALTER TABLE lut ADD COLUMN detail_lang TEXT"\);',schema)[0]
java = '''
package io.github.lumixlut.search;
import java.util.*;
import java.sql.*;
class Cursor implements AutoCloseable {
    final PreparedStatement st;
    final ResultSet rs;
    Cursor(PreparedStatement st) throws SQLException {this.st=st;rs=st.executeQuery();}
    boolean moveToFirst(){return moveToNext();}
    boolean moveToNext(){try{return rs.next();}catch(SQLException e){throw new AssertionError(e);}}
    String getString(int i){try{return rs.getString(i+1);}catch(SQLException e){throw new AssertionError(e);}}
    int getInt(int i){try{return rs.getInt(i+1);}catch(SQLException e){throw new AssertionError(e);}}
    public void close(){try{st.close();}catch(SQLException e){throw new AssertionError(e);}}
}
class SQLiteDatabase {
    Connection conn;
    boolean ok;
    SQLiteDatabase() throws SQLException {conn=DriverManager.getConnection("jdbc:sqlite::memory:");}
    PreparedStatement bind(String sql,Object[] args) throws SQLException {
        PreparedStatement st=conn.prepareStatement(sql);
        if(args!=null)for(int i=0;i<args.length;i++) st.setObject(i+1,args[i]);
        return st;
    }
    void execSQL(String sql,Object... args){
        try(PreparedStatement st=bind(sql,args)){st.executeUpdate();}
        catch(SQLException e){throw new IllegalStateException(sql,e);}
    }
    Cursor rawQuery(String sql,String[] args){
        try{return new Cursor(bind(sql,args));}catch(SQLException e){throw new IllegalStateException(sql,e);}
    }
    void beginTransaction(){ok=false;try{conn.setAutoCommit(false);}catch(SQLException e){throw new AssertionError(e);}}
    void setTransactionSuccessful(){ok=true;}
    void endTransaction(){
        try{if(ok)conn.commit();else conn.rollback();conn.setAutoCommit(true);}
        catch(SQLException e){throw new AssertionError(e);}
    }
}
class Lut {
''' + lut.split('public class Lut {')[1].split('public static Lut fromList')[0] + '''
}
class Store {
    SQLiteDatabase db;
    SQLiteDatabase getWritableDatabase(){return db;}
''' + store[store.index('    public void upsertList'):store.index('    /** 写入详情')] + '''
''' + ''.join(re.findall(r'    public static final (?:int SORT_|String FACET_).*?;',store)) + '''
''' + ''.join(re.findall(r'    public static class (?:Filter|Grouped|Creator) \{.*?\n    }',store,re.S)) + '''
}
public class Check {
    static List<String> codes(List<Lut> items){return items.stream().map(x->x.code).toList();}
    public static void main(String[] args) throws Exception {
        Class.forName("org.sqlite.JDBC");
        MigrationCheck.run();
        SQLiteDatabase db=new SQLiteDatabase();
        try(Cursor c=db.rawQuery("SELECT sqlite_version()",null)){c.moveToNext();System.out.println(c.getString(0));}
        ''' + create.replace(',detail_lang TEXT','') + upgrade + '''
        Store s=new Store(); s.db=db;
        Locale.setDefault(Locale.forLanguageTag("tr-TR"));
        Store.Filter master=new Store.Filter();
        master.creator="user1"; master.genres.add("movie"); master.countries.add("in");
        master.styles.add("cinema"); master.sort=Store.SORT_TITLE;
        Store.Filter snapshot=master.copy();
        snapshot.reset(false,false);
        assert snapshot.creator.equals("user1") && snapshot.genres.size()==1;
        assert snapshot.countries.isEmpty() && snapshot.styles.isEmpty() && snapshot.sort==Store.SORT_TITLE;
        assert master.countries.size()==1 && master.styles.size()==1;
        snapshot.reset(true,true);
        assert snapshot.isEmpty() && snapshot.sort==Store.SORT_DOWNLOADS;
        Random random=new Random(301);
        String[] words={"%","_","!","!_%","cat","film","'","风","夏","絵","17","x%_","a"};
        for(int pass=0;pass<Integer.parseInt(args[0]);pass++) {
            db.execSQL("DELETE FROM lut");
            List<Lut> rows=new ArrayList<>();
            int n=1+random.nextInt(300);
            for(int i=0;i<n;i++) {
                Lut l=new Lut();l.code="code"+i;
                l.title=words[random.nextInt(words.length)]+words[random.nextInt(words.length)];
                l.creatorName=words[random.nextInt(words.length)];
                l.creatorCode="user"+i%3;
                l.genreCode=i%2==0?"movie":"still";
                l.countryCode=i%3==0?"IN":"JP";
                l.downloads=random.nextInt(20);
                l.overview=words[random.nextInt(words.length)];
                rows.add(l);
            }
            s.upsertList(rows);
            assert LutSql.pendingDetails(db,"en",false).isEmpty();
            assert LutSql.pendingDetails(db,"en",true).size()==n;
            db.beginTransaction();
            for(Lut l:rows)db.execSQL("UPDATE lut SET overview=?,enriched=1,detail_lang='ja' WHERE code=?",l.overview,l.code);
            db.setTransactionSuccessful();db.endTransaction();
            s.upsertList(rows);
            db.execSQL("INSERT INTO lut(code) VALUES('local')");
            assert LutSql.pendingDetails(db,"en",false).size()==n;
            assert LutSql.pendingDetails(db,"ja",false).isEmpty();
            db.execSQL("DELETE FROM lut WHERE code='local'");
            for(String q:words) {
                Store.Filter f=new Store.Filter();f.keyword=q;
                if(random.nextBoolean())f.genres.add("movie");
                if(random.nextBoolean())f.creator="user1";
                List<String> expected=new ArrayList<>();
                for(Lut l:rows) {
                    if(!f.genres.isEmpty()&&!f.genres.contains(l.genreCode))continue;
                    if(!f.creator.isEmpty()&&!f.creator.equals(l.creatorCode))continue;
                    if(l.title.contains(q)||l.creatorName.contains(q)||l.code.contains(q)||l.overview.contains(q))
                        expected.add(l.code);
                }
                Map<String,Integer> countries=new HashMap<>();
                for(Lut l:rows)if(expected.contains(l.code))countries.merge(l.countryCode,1,Integer::sum);
                Store.Filter facet=f.copy();
                facet.countries.add("in");
                assert LutSql.facetCounts(db,facet,Store.FACET_COUNTRY).equals(countries):q+" country counts";
                assert LutSql.query(db,facet).size()==countries.getOrDefault("IN",0):q+" locale";
                List<String> got=codes(LutSql.query(db,f));
                Store.Grouped groups=LutSql.searchGrouped(db,f,500);
                List<String> split=new ArrayList<>(codes(groups.byName));split.addAll(codes(groups.byDesc));
                assert got.equals(split):q+" group order";
                assert got.size()==expected.size() && new HashSet<>(got).containsAll(expected):q+" contents";
                assert LutSql.countPrefix(db,q)==rows.stream().filter(l->l.title.startsWith(q)||l.creatorName.startsWith(q)).count();
                assert LutSql.suggest(db,q,500).size()==rows.stream().filter(l->l.title.contains(q)||l.creatorName.contains(q)).count();
            }
            if(pass%10==0)System.out.println("PASS "+(pass+1)+" rows="+n);
            Thread.sleep(Integer.parseInt(args[1]));
        }
        db.conn.close();
        System.out.println("PASS all rounds="+args[0]);
    }
}
'''
with tempfile.TemporaryDirectory() as tmp:
    root = Path(tmp)
    (root/'Db.java').write_text(re.sub('import android.*?;','',schema).replace('android.content.Context','Context'),encoding='utf8')
    (root/'MigrationCheck.java').write_bytes(Path(__file__).with_name('MigrationCheck.java').read_bytes())
    (root/'Check.java').write_text(java,encoding='utf8')
    (root/'LutSql.java').write_text(re.sub('import android.*?;','',read('LutSql')),encoding='utf8')
    subprocess.run(['javac','-encoding','UTF-8','-d',tmp,'Check.java','LutSql.java','Db.java','MigrationCheck.java'],cwd=tmp,check=True)
    import os
    subprocess.run(['java','-ea','-Xmx128m','-cp',tmp+os.pathsep+str(args.jar.resolve()),
                    'io.github.lumixlut.search.Check',str(args.rounds),str(args.delay)],cwd=tmp,check=True)
