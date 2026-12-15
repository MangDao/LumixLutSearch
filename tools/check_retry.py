"""Exercise Api.post against loopback. --real-time retains actual retry intervals."""
import argparse
from pathlib import Path
import subprocess
import tempfile
import re

parser=argparse.ArgumentParser()
parser.add_argument('--real-time',action='store_true')
parser.add_argument('--cycles',type=int,default=1)
args=parser.parse_args()
src=Path(__file__).resolve().parents[1]/'app/src/main/java/io/github/lumixlut/search/Api.java'
s=src.read_text('utf8')
s=s[:s.index('    private static JSONObject postJson')]+s[s.index('    public interface Progress'):s.index('    /** 题材字典')]
s=re.sub(r'import org.json.*?;','',s)
s=re.sub(r'public static final String BASE = .*?;', 'static String BASE;',s)
s=s.replace('private static byte[] post(', 'static byte[] post(')
if not args.real_time:
    s=s.replace('3000L << attempt','30L << attempt').replace('THROTTLE_MS = 800','THROTTLE_MS = 8')
s+="""
}
class JSONObject {}
"""
test="""
package io.github.lumixlut.search;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import com.sun.net.httpserver.*;
public class Check {
    static final List<Long> times=Collections.synchronizedList(new ArrayList<>());
    static final List<Long> delays=new ArrayList<>();
    static void request(String endpoint)throws IOException{
        times.clear();delays.clear();
        Api.post(endpoint,null,"application/json",(n,wait,cause)->{
            assert n==delays.size()+1;
            delays.add(wait);
        });
    }
    static void run(String[] args)throws Exception{
        HttpServer server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/",ex->{
            times.add(System.nanoTime());
            int status=switch(ex.getRequestURI().getPath()){
                case "/recover"->times.size()==2?200:503;
                case "/fatal"->404;
                default->503;
            };
            ex.sendResponseHeaders(status,-1);ex.close();
        });
        server.start();
        Api.BASE="http://127.0.0.1:"+server.getAddress().getPort()+"/";
        long unit=Long.parseLong(args[0]);
        for(int j=0;j<Integer.parseInt(args[1]);j++) {
            try{request("fatal");throw new AssertionError();}
            catch(Api.ApiException e){assert e.code==404 && times.size()==1 && delays.isEmpty();}
            request("recover");
            assert times.size()==2 && delays.equals(List.of(unit));
            try{request("exhaust");throw new AssertionError();}
            catch(Api.ApiException e){
                assert e.code==503 && times.size()==4 && delays.equals(List.of(unit,unit*2,unit*4));
                long after=(System.nanoTime()-times.get(3))/1000000;
                assert after<Math.max(200,unit):"unexpected final wait "+after;
                System.out.println("PASS cycle="+(j+1)+" waits="+delays+" final response ms="+after);
            }
            Thread.currentThread().interrupt();
            try{request("fatal");throw new AssertionError();}
            catch(InterruptedIOException e){assert Thread.interrupted() && times.isEmpty();}
            CountDownLatch retrying=new CountDownLatch(1);
            FutureTask<Boolean> work=new FutureTask<>(()->{
                try{
                    Api.post("cancel",null,"application/json",(n,w,c)->retrying.countDown());
                    return false;
                }catch(InterruptedIOException e){return Thread.currentThread().isInterrupted();}
            });
            Thread thread=new Thread(work);
            thread.start();
            assert retrying.await(4,TimeUnit.SECONDS);
            thread.interrupt();
            assert work.get(2,TimeUnit.SECONDS) && times.size()==1;
        }
        server.stop(0);
    }
    public static void main(String[] args){
        try{run(args);System.out.println("PASS cancellation and recovery");System.exit(0);}
        catch(Throwable e){e.printStackTrace();System.exit(1);}
    }
}
"""
with tempfile.TemporaryDirectory() as temp:
    Path(temp,'Api.java').write_text(s,encoding='utf8')
    Path(temp,'Check.java').write_text(test,encoding='utf8')
    subprocess.run(['javac','-encoding','UTF-8','-d',temp,'Check.java','Api.java'],cwd=temp,check=True)
    subprocess.run(['java','-ea','-cp',temp,'io.github.lumixlut.search.Check',
                    '3000' if args.real_time else '30',str(args.cycles)],cwd=temp,check=True,timeout=20+args.cycles*40)
