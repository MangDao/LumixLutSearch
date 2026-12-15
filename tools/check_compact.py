from pathlib import Path
import subprocess
import tempfile

src=Path(__file__).resolve().parents[1]/'app/src/main/java/io/github/lumixlut/search/Ui.java'
text=src.read_text('utf8')
start=text.index('    static String compactForLanguage')
methods=text[start:text.index('    // ---',start)]
cases=[('en', 0, '0'), ('en', 999, '999'), ('en', 1000, '1,000'), ('en', 9999, '9,999'), ('en', 10000, '10K'), ('en', 15000, '15K'), ('en', 999949, '999.9K'), ('en', 999950, '1M'), ('en', 999999, '1M'), ('en', 1000000, '1M'), ('en', 1500000, '1.5M'), ('en', 999949999, '999.9M'), ('en', 999950000, '1B'), ('en', 1000000000, '1B'), ('en', 2000000000, '2B'), ('en', -15000, '-15K'), ('ja', 9999, '9,999'), ('ja', 10000, '1万'), ('ja', 15000, '1.5万'), ('ja', 99995000, '9999.5万'), ('ja', 100000000, '1億'), ('zh', 15000, '1.5万'), ('zh-CN', 100000000, '1亿'), ('zh-TW', 10000, '1萬'), ('zh-TW', 15000, '1.5萬'), ('zh-TW', 100000000, '1億'), ('zh-Hant', 15000, '1.5萬'), ('fr', 15000, '15K')]
java='class Check {\n'+methods+'public static void main(String[] args){\n'
for lang,n,expected in cases:
    java+=f'assert compactForLanguage("{lang}",{n}).equals("{expected}"): "{lang} {n}";\n'
with tempfile.TemporaryDirectory() as tmp:
    f=Path(tmp)/'Check.java'
    f.write_text(java+'}}',encoding='utf8')
    subprocess.run(['java','-ea','-Dfile.encoding=UTF-8',str(f)],check=True)
print('PASS compact labels',len(cases))
