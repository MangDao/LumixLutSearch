"""Run ImageLoader against loopback HTTP, stub Android UI and use ImageIO decoding."""
from pathlib import Path
import subprocess
import re
import tempfile
import argparse

p=argparse.ArgumentParser()
p.add_argument('--cycles',type=int,default=1)
p.add_argument('--delay-ms',type=int,default=60)
args=p.parse_args()
source=Path(__file__).resolve().parents[1]/'app/src/main/java/io/github/lumixlut/search/ImageLoader.java'
loader=re.sub('import android.*?;','',source.read_text('utf8')).replace('android.graphics.BitmapFactory','BitmapFactory')
stubs="""
package io.github.lumixlut.search;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.nio.file.*;
import com.sun.net.httpserver.*;
import javax.imageio.ImageIO;

class Context {
    Context getApplicationContext(){return this;}
    File getCacheDir(){return new File(".");}
    Context getAssets(){return this;}
    InputStream open(String path){throw new AssertionError();}
}
class Prefs {static volatile boolean enabled=true;static boolean cacheSamples(Context ctx){return enabled;}}
class Bitmap {
    static class Config {static int RGB_565=1;}
    boolean isRecycled(){return false;}
    int getByteCount(){return 1024;}
}
class BitmapFactory {
    static class Options {int inPreferredConfig;}
    static Bitmap decodeByteArray(byte[] data,int offset,int size,Options... opts) throws IOException {
        return ImageIO.read(new ByteArrayInputStream(data))==null?null:new Bitmap();
    }
    static Bitmap decodeStream(InputStream in){throw new AssertionError();}
}
class LruCache<K,V> extends ConcurrentHashMap<K,V> {
    LruCache(int n){}
    protected int sizeOf(K k,V v){return 1;}
    void evictAll(){clear();}
}
class Looper {static Looper getMainLooper(){return new Looper();}}
class Handler {
    Handler(Looper looper){}
    void post(Runnable job){job.run();}
}
public class Check {
    static final AtomicInteger hits=new AtomicInteger();
    static final AtomicInteger errors=new AtomicInteger();
    static volatile CountDownLatch entered;
    static final ImageLoader loader=ImageLoader.get();
    static CompletableFuture<Boolean> display(String path){
        CompletableFuture<Boolean> result=new CompletableFuture<>();
        loader.load(path,new ImageLoader.Callback(){
            public void onLoaded(Bitmap b){result.complete(true);}
            public void onFailed(){result.complete(false);}
        });
        return result;
    }
    static void run(String[] args)throws Exception{
        ImageLoader.init(new Context());
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        ImageIO.write(new java.awt.image.BufferedImage(8,8,1),"png",out);
        byte[] png=out.toByteArray();
        HttpServer server=HttpServer.create(new java.net.InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/",ex->{
            String path=ex.getRequestURI().getPath();
            hits.incrementAndGet();
            if(path.contains("slow")){
                entered.countDown();
                try{Thread.sleep(Long.parseLong(args[1]));}catch(InterruptedException e){throw new IOException(e);}
            }
            byte[] data=path.contains("bad")?new byte[]{1,2,3}:png;
            boolean error=path.contains("error");
            if(error)errors.incrementAndGet();
            ex.sendResponseHeaders(error?503:200,data.length);
            try(OutputStream body=ex.getResponseBody()){body.write(data);}
        });
        server.start();
        String base="http://127.0.0.1:"+server.getAddress().getPort()+"/";
        assert !loader.cacheOnDisk("");
        assert !loader.cacheOnDisk(base+"bad");
        assert !loader.cacheOnDisk(base+"error");
        assert errors.get()==3 && ImageLoader.diskCount()==0;
        for(int i=0;i<Integer.parseInt(args[0]);i++){
            ImageLoader.clearDisk();
            String u=base+"img"+i;
            int start=hits.get();
            Prefs.enabled=false;
            assert display(u).get(3,TimeUnit.SECONDS);
            assert ImageLoader.diskCount()==0;
            Prefs.enabled=true;
            assert loader.cacheOnDisk(u);
            assert ImageLoader.diskCount()==1 && ImageLoader.diskBytes()==png.length;
            assert loader.cacheOnDisk(u) && hits.get()==start+2;
            File file=new File("samples").listFiles()[0];
            Files.write(file.toPath(),new byte[]{0,1});
            assert loader.cacheOnDisk(u) && hits.get()==start+3;
            assert Arrays.equals(Files.readAllBytes(file.toPath()),png);
            entered=new CountDownLatch(1);
            String slow=base+"slow"+i;
            FutureTask<Boolean> task=new FutureTask<>(()->loader.cacheOnDisk(slow));
            Thread worker=new Thread(task);worker.start();
            assert entered.await(5,TimeUnit.SECONDS);
            var shared=display(slow);
            task.cancel(true);
            worker.join(1000);
            assert !worker.isAlive();
            assert shared.get(Long.parseLong(args[1])+5000,TimeUnit.MILLISECONDS);
            assert hits.get()==start+4 && ImageLoader.diskCount()==2;
            if(i%10==0)System.out.println("PASS "+(i+1)+" HTTP requests="+hits.get());
        }
        server.stop(0);
    }
    public static void main(String[] args){
        try{run(args);System.out.println("PASS cache cycles="+args[0]);System.exit(0);}
        catch(Throwable t){t.printStackTrace();System.exit(1);}
    }
}
"""
with tempfile.TemporaryDirectory() as temp:
    Path(temp,'Check.java').write_text(stubs,encoding='utf8')
    Path(temp,'ImageLoader.java').write_text(loader,encoding='utf8')
    subprocess.run(['javac','-encoding','UTF-8','-d',temp,'ImageLoader.java','Check.java'],cwd=temp,check=True)
    subprocess.run(['java','-ea','-Djava.awt.headless=true','-Xmx96m','-cp',temp,
                    'io.github.lumixlut.search.Check',str(args.cycles),str(args.delay_ms)],cwd=temp,check=True,
                   timeout=60+args.cycles*(args.delay_ms/1000+10))
