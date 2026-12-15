"""Exercise production DetailBatch with a deterministic fake API. JDK 17, no network."""
import argparse
from pathlib import Path
import subprocess
import tempfile

parser = argparse.ArgumentParser()
parser.add_argument('--cycles', type=int, default=10)
parser.add_argument('--delay-ms', type=int, default=0)
args = parser.parse_args()
src = Path(__file__).resolve().parents[1]/'app/src/main/java/io/github/lumixlut/search/DetailBatch.java'
with tempfile.TemporaryDirectory() as temp:
    check = Path(temp)/'Check.java'
    check.write_text("""
package io.github.lumixlut.search;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
class Lut {
    String code;
    Lut(String code) { this.code=code; }
}
class Store {
    Map<String,String> rows = new HashMap<>();
    boolean upsertDetail(Lut l, String lang) {
        if (!Api.lang.equals(lang) || Api.closed) throw new AssertionError("stale write");
        if (Api.faults && l.code.equals("13")) return false;
        if (lang.equals(rows.put(l.code, lang))) throw new AssertionError("duplicate "+l.code);
        return true;
    }
}
class Api {
    interface Progress {}
    static class ApiException extends IOException {
        boolean fatal=true;
        int code;
        ApiException(int code){this.code=code;}
    }
    static int outage;
    static volatile String lang;
    static volatile boolean closed;
    static boolean faults;
    static int calls, delay, stopAt, mode;
    static String lang() { return lang; }
    static Lut detail(String code, String language, Progress p) throws IOException {
        calls++;
        if(outage==1)throw new IOException("offline");
        if(outage>1)throw new ApiException(outage);
        if (calls == stopAt && mode != 0) {
            Thread change = new Thread(() -> {
                if (mode==1) closed=true;
                else lang="other";
            });
            change.start();
            try { change.join(); } catch (InterruptedException e) { throw new AssertionError(e); }
        }
        try { Thread.sleep(delay); } catch (InterruptedException e) { throw new AssertionError(e); }
        if (faults) {
            switch(Integer.parseInt(code)%37) {
                case 0: throw new IOException("offline");
                case 1: return null;
                case 2: return new Lut("wrong");
            }
        }
        return new Lut(code);
    }
}
public class Check {
    static DetailBatch run(Store s, List<String> list, String lang) {
        return DetailBatch.run(s,list,lang,null,()->Api.closed,(i,n)->{
            if (i!=Api.calls || n!=list.size() || i%5!=0) throw new AssertionError("progress");
        });
    }
    public static void main(String[] args) {
        Api.lang="en";
        for(int status:new int[]{1,401,403,404,429}) {
            Api.outage=status; Api.calls=0;
            DetailBatch stopped=run(new Store(),List.of("a","b","c","d","e"),"en");
            int expected=(status==1?3:status==404?5:1);
            if(Api.calls!=expected || stopped.remaining!=5 || stopped.saved!=0)throw new AssertionError(status);
        }
        Api.outage=0;
        System.out.println("PASS outage, authorization, missing rows and throttling");
        Api.delay=Integer.parseInt(args[1]);
        Store s=new Store();
        List<String> all=new ArrayList<>();
        for(int i=0;i<210;i++) all.add(""+i);
        Random r=new Random(712);
        for (int j=0;j<Integer.parseInt(args[0]);j++) {
            String lang=new String[]{"en","ja","zh-CN"}[j%3];
            Api.lang=lang; Api.closed=false; Api.calls=0;
            Api.stopAt=1+r.nextInt(all.size()); Api.mode=j%3;
            Api.faults=true;
            Collections.shuffle(all,r);
            DetailBatch first=run(s,all,lang);
            int expected=Api.mode==0?210:Api.stopAt;
            int streak=0;
            for(int k=0;k<expected;k++) {
                streak=Integer.parseInt(all.get(k))%37==0?streak+1:0;
                if(streak==3){expected=k+1;break;}
            }
            if(Api.calls!=expected) throw new AssertionError("cancellation");
            List<String> retry=new ArrayList<>();
            for (int i=0;i<all.size();i++) {
                String code=all.get(i);
                boolean failed=i>=expected || (Api.mode!=0 && i>=Api.stopAt-1)
                        || Integer.parseInt(code)%37<3 || code.equals("13");
                if (failed==lang.equals(s.rows.get(code))) throw new AssertionError("row "+code);
                if (failed) retry.add(code);
            }
            if (first.remaining!=retry.size() || first.saved+first.remaining!=210)
                throw new AssertionError("counts");
            Api.faults=false; Api.mode=0; Api.calls=0; Api.lang=lang; Api.closed=false;
            DetailBatch second=run(s,retry,lang);
            if (second.saved!=retry.size() || second.remaining!=0 || Api.calls!=retry.size()
                || s.rows.size()!=210 || !s.rows.values().stream().allMatch(lang::equals))
                throw new AssertionError("recovery");
            System.out.printf("PASS %d lang=%s first=%d saved=%d retried=%d total=210%n",
                    j+1,lang,expected,first.saved,second.saved);
        }
    }
}
""",encoding="utf8")
    subprocess.run(['javac','-encoding','UTF-8','-d',temp,str(src),str(check)],check=True)
    subprocess.run(['java','-cp',temp,'io.github.lumixlut.search.Check',
                    str(args.cycles),str(args.delay_ms)],check=True)
