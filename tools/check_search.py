import json,re,sqlite3,pathlib,subprocess,tempfile
path = pathlib.Path(__file__).resolve().parents[1].joinpath('app/src/main/java/io/github/lumixlut/search/LutSql.java')
src = path.read_text(encoding='utf8')
helper = re.search(r'private static String escapeLike\(.*?\n    }',src,re.S)[0]
keywords = ['Warm_01','50%','_','!','normal','!_%', '50x']
with tempfile.TemporaryDirectory() as tmp:
    p = pathlib.Path(tmp,'Check.java')
    p.write_text('class Check {'+helper+' public static void main(String[] args){for(String word:args)System.out.println(escapeLike(word));}}')
    values = subprocess.check_output(['java','-Dfile.encoding=UTF-8',str(p),*keywords],text=True).splitlines()
assert len(values)==len(keywords)
db=sqlite3.connect(':memory:')
db.execute('create table lut(code text, title text, creator_name text, overview text, downloads int)')
db.executemany('insert into lut values(?,?,?,?,?)',[
    ('1','Warm_01','a','Warm_01',40),('2','WarmX01','a','',50),
    ('3','50% Film','a','',10),('4','50x Film','b','',90),
    ('5','other','a','Warm_01',90),('6','NORMAL','a','',11),
    ('7','gamma','a','!_%',60),('8','wow!','a','',20),
    ('9','faded','Warm_01','',12),('Warm_01_code','cool','a','Warm_01',9),
    ('11','vintage Warm_01','a','',95)])
def query(marker, start=0):
    i=src.index(marker,start)+len(marker)
    j=src.index(';',i)
    e=src[i:j]
    return ''.join(json.loads(token) if token.startswith('"') else {
        'COLS':'code','w':' WHERE 1=1','orderBy(f, true)':' ORDER BY rank ASC, downloads DESC'
    }[token] for token in re.findall(r'"[^"\n]*"|\bCOLS\b|\bw\b|orderBy\(f, true\)',e))
group=src.index('public static Store.Grouped searchGrouped')
main=query('sql = "SELECT " + COLS + ", CASE"'.split('"SELECT')[0],src.index('// rank 4: code'))
a=query('String sqlA = ',group)
b=query('String sqlB = ',group)
suggest=query('String sql = ',src.index('public static List<Lut> suggest'))
count=json.loads(re.search(r'"SELECT COUNT\(\*\) FROM lut WHERE title[^"]+"',src)[0])
def ids(sql,args):return [row[0] for row in db.execute(sql,args)]
expected=[(['1','9','11','Warm_01_code'],['5'],['1','9','11'],2),(['3'],[],['3'],1),(['11','1','9','Warm_01_code'],['5','7'],['11','1','9'],0),(['8'],['7'],['8'],0),(['6'],[],['6'],1),([],['7'],[],0),(['4'],[],['4'],1)]
for kw,esc,(names,desc,hints,total) in zip(keywords,values,expected):
    pre=esc+'%'
    con='%'+esc+'%'
    ranking=[pre]*2+[con]*3
    assert ids(a,[*ranking,*([con]*3),100])==names, (kw,ids(a,[*ranking,*([con]*3),100]))
    assert ids(b,[con]*4+[100])==desc, kw
    assert ids(suggest,[pre,pre,con,con,100])==hints, kw
    assert db.execute(count,(pre,pre)).fetchone()[0]==total,kw
    assert set(ids(main,[*ranking,*([con]*4),100]))==set(names+desc),kw
    print('PASS',repr(kw))
db.executemany('insert into lut values(?,?,?,?,?)',[
    ('aa',None,None,'rainy',42),('bb','dark',None,'rainy',42),
    ('cc','rainy',None,'rainy',42),('dd',None,'rainy','rainy',42)])
assert ids(b,['%rainy%']*4+[100])==['aa','bb']
assert ids(a,['rainy%']*2+['%rainy%']*6+[100])==['cc','dd']
print('PASS nullable fields, stable ties and group exclusion')
