"""Deterministic reordering of production rank/filter callbacks with small JDK UI doubles."""
from pathlib import Path
import subprocess
import tempfile
import re

src=Path(__file__).resolve().parents[1]/'app/src/main/java/io/github/lumixlut/search'
main=(src/'MainActivity.java').read_text(encoding='utf8')
store=(src/'Store.java').read_text(encoding='utf8')

def method(name):
    start=main.index('    private void '+name+'(')
    return main[start:main.index('\n    }',start)+6]

methods='\n'.join(method(n) for n in ['loadRank','runFilterQuery','postActive','dropTab','applyRankState'])
labels=sorted(set(re.findall(r'R.string.(\w+)',methods)))
check="""
import java.util.*;
class R {static class string { static int """+','.join(labels)+""";}}
class Lut {
    String key;
    Lut(String key){this.key=key;}
}
class Store {
    static final int SORT_DOWNLOADS=0,SORT_TITLE=1;
    """+re.search(r'    public static class Filter \{.*?\n    }',store,re.S)[0]+"""
    static class Creator{}
    List<Lut> query(Filter f){return List.of(new Lut(f.keyword));}
    List<Lut> rankingBy(int n,Filter f){return List.of(new Lut(f.creator));}
    List<Creator> topCreators(int n,int min,Filter f){return List.of(new Creator());}
}
class View {
    static final int VISIBLE=0,GONE=8;
    int visibility=GONE,updates;
    void setVisibility(int v){visibility=v;}
    void setText(String s){}
    void notifyDataSetChanged(){updates++;}
}
class Queue {
    List<Runnable> pending=new ArrayList<>();
    void post(Runnable r){pending.add(r);}
    void execute(Runnable r){pending.add(r);}
    void postDelayed(Runnable r,int ms){pending.add(r);}
    void removeCallbacks(Runnable r){pending.remove(r);}
    void step(Random rand){pending.remove(rand.nextInt(pending.size())).run();}
}
public class Check {
    final int LUT_LIMIT=200,CREATOR_LIMIT=50,BOARD_LUT=1,BOARD_CREATOR=2,TAB_RANK=1,TAB_FILTER=2,SKELETON_DELAY_MS=100;
    long rankVersion,filterVersion;
    boolean activityClosed;
    String rankGenre="",rankCreator="";
    int rankBoard=BOARD_LUT;
    View rankSkeleton=new View(),rankList=new View(),rankAdapter=new View(),creatorAdapter=new View(),
        rankEmpty=new View(),browseAdapter=new View(),browseSkeleton=new View(),browseList=new View(),
        filterEmpty=new View(),filterSummary=new View(),filterSharedHint=new View();
    Queue ui=new Queue(),pool=new Queue();
    Store store=new Store();
    Store.Filter filter=new Store.Filter();
    List<Lut> shown=new ArrayList<>(),rankData=new ArrayList<>();
    List<Store.Creator> creatorData=new ArrayList<>();
    List<View> tabViews=new ArrayList<>();
    boolean isFinishing(){return false;}
    boolean isDestroyed(){return activityClosed;}
    String getString(int id,Object... args){return "";}
    void refreshRankCondRow(){}
    void refreshRankSummary(boolean empty){}
"""+methods+"""
    void run(int mode,Random random){
        for(int i=0;i<4;i++){
            filter.keyword="filter"+i;
            rankCreator="creator"+i;
            rankBoard=i%2==0?BOARD_CREATOR:BOARD_LUT;
            runFilterQuery();loadRank();
        }
        filter.keyword="modified";
        if(mode==1) { dropTab(TAB_RANK);dropTab(TAB_FILTER); }
        if(mode==2) activityClosed=true;
        while(!pool.pending.isEmpty()||!ui.pending.isEmpty()){
            if(!pool.pending.isEmpty()&&(ui.pending.isEmpty()||random.nextBoolean()))pool.step(random);
            else ui.step(random);
        }
        assert creatorAdapter.updates==0;
        assert rankSkeleton.visibility==View.GONE && browseSkeleton.visibility==View.GONE;
        if(mode==0) {
            assert shown.size()==1 && shown.get(0).key.equals("filter3");
            assert rankData.size()==1 && rankData.get(0).key.equals("creator3");
            assert browseAdapter.updates==1 && rankAdapter.updates==1;
        } else assert rankAdapter.updates==0 && browseAdapter.updates==0;
    }
    public static void main(String[] args){
        Random rand=new Random(224);
        for(int i=0;i<30000;i++)new Check().run(i%3,rand);
        System.out.println("PASS 30000 callback orderings including tab drop, snapshot, delayed loading and destroy");
    }
}
"""
with tempfile.TemporaryDirectory() as tmp:
    f=Path(tmp)/'Check.java'
    f.write_text(check,encoding='utf8')
    subprocess.run(['javac','-encoding','UTF-8','-d',tmp,str(f)],check=True)
    subprocess.run(['java','-ea','-cp',tmp,'Check'],check=True)
