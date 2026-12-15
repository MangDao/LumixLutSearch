"""Run Syncer with fake API and storage using JDK 17. No network or Android needed."""
import subprocess, tempfile, pathlib, os
src = pathlib.Path(__file__).resolve().parents[1]/'app/src/main/java/io/github/lumixlut/search/Syncer.java'
java = pathlib.Path(os.environ.get('JAVA_HOME',''))/'bin' if os.environ.get('JAVA_HOME') else pathlib.Path()
with tempfile.TemporaryDirectory() as tmp:
    pathlib.Path(tmp,'Check.java').write_text("""
package io.github.lumixlut.search;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
class Lut { String code; int downloads; }
class Store {
    int calls, rows;
    void upsertList(List<Lut> items) {
        calls++; rows+=items.size();
        if(Api.mode==10 && items.get(0).downloads!=99)throw new AssertionError("overlap lost downloads");
    }
}
class Api {
    interface Progress {}
    static String language="en"; static String lang(){return language;}
    static int mode;
    static final CountDownLatch entered = new CountDownLatch(1);
    static final CountDownLatch resume = new CountDownLatch(1);
    static List<Lut> filter(String lang,int limit,int offset,String genre,String c,String[] codes,Progress p) throws IOException {
        if(mode==7) language="ja";
        if (mode == 8 && "movie".equals(genre)) {
            entered.countDown();
            try {
                if (!resume.await(5, TimeUnit.SECONDS)) throw new IOException("Timed out");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException(e);
            }
        }
        int rows = switch(mode) {
            case 0 -> 0;
            case 1 -> { if(offset>0) throw new IOException("offline"); yield limit; }
            case 2 -> genre==null ? 4 : 0;
            case 3 -> "movie".equals(genre)? (offset==0?limit:3) : 9;
            case 4 -> { if("still".equals(genre)) throw new IOException("offline"); yield 1; }
            case 6 -> "movie".equals(genre) && offset<500 ? limit : 0;
            case 7, 8, 10 -> 1;
            case 9 -> offset==0?limit:1;
            case 11 -> limit+1;
            case 12 -> "still".equals(genre)?5:0;
            case 13 -> 2;
            default -> limit;
        };
        List<Lut> result=new ArrayList<>();
        for(int i=0;i<rows;i++){
            Lut row=new Lut();
            row.code=mode==10?"overlap":genre+"-"+(mode==9?i:mode==13?0:offset+i);
            row.downloads="movie".equals(genre)?99:21;
            result.add(row);
        }
        return result;
    }
}
public class Check {
    public static void main(String[] args) throws Exception {
        int[] expected={-1,-1,4,112,-1,-1,500,-1,2,-1,1,-1,5,-1};
        int bad=0;
        for(int i=0;i<expected.length;i++){
            if(i==8) continue; // blocking case exercised separately below
            Api.language="en";
            Store s=new Store(); Api.mode=i; int actual=-1;
            try { actual=Syncer.syncCatalog(s,null,null); } catch(IOException e){}
            boolean ok=actual==expected[i] && s.calls==(expected[i]<0?0:1) && s.rows==Math.max(0,expected[i]);
            System.out.println(i+" "+(ok?"PASS":"FAIL")+" returned="+actual+" writes="+s.calls+" rows="+s.rows);
            if(!ok)bad++;
        }
        if(bad>0)throw new AssertionError(bad+" scenarios failed");
        Api.mode = 8;
        ExecutorService worker = Executors.newSingleThreadExecutor();
        Store first = new Store();
        Store second = new Store();
        try {
            Future<Integer> active = worker.submit(() -> Syncer.syncCatalog(first, null, null));
            if (!Api.entered.await(5, TimeUnit.SECONDS)) throw new AssertionError("First sync did not start");
            try {
                Syncer.syncCatalog(second, null, null);
                throw new AssertionError("Concurrent sync was accepted");
            } catch(IOException e) {
                if (!e.getMessage().contains("already in progress")) throw e;
            } finally {
                Api.resume.countDown();
            }
            if (active.get(5, TimeUnit.SECONDS) != 2 || second.calls != 0) throw new AssertionError();
            if (Syncer.syncCatalog(second, null, null) != 2 || second.calls != 1) throw new AssertionError();
            System.out.println("PASS concurrent request rejected and later retry succeeds");
        } finally {
            worker.shutdownNow();
        }
    }
}
""", encoding='utf8')
    subprocess.run([str(java/'javac'),'-encoding','UTF-8','-d',tmp,str(src),'Check.java'],cwd=tmp,check=True)
    subprocess.run([str(java/'java'),'-cp',tmp,'io.github.lumixlut.search.Check'],cwd=tmp,check=True)
