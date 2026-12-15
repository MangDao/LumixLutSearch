"""Run SQL from the production Java files on host SQLite, with no Android SDK."""
import json
from pathlib import Path
import re
import sqlite3

src = Path(__file__).resolve().parents[1]/'app/src/main/java/io/github/lumixlut/search'
schema = (src/'Db.java').read_text(encoding='utf8')
store = (src/'Store.java').read_text(encoding='utf8')
queries = (src/'LutSql.java').read_text(encoding='utf8')


def sql(source, prefix):
    start = source.index('"'+prefix)
    return ''.join(json.loads(token) for token in re.findall(r'"[^"\n]*"', source[start:source.index(';',start)]))


create = sql(schema, 'CREATE TABLE lut')
upgrade = sql(schema, 'ALTER TABLE lut ADD COLUMN detail_lang')
insert = sql(store, 'INSERT OR IGNORE INTO lut')
update = sql(store, 'UPDATE lut SET ')
pending = sql(queries, 'detail_lang IS NULL')
sample = sql(queries, 'enriched=0 OR length')
db = sqlite3.connect(':memory:')
db.execute(create)
expected = list(db.execute('pragma table_info(lut)'))
db.execute('DROP TABLE lut')
db.execute(create.replace(',detail_lang TEXT',''))
db.execute("INSERT INTO lut(code,title,overview,photo_style,enriched,downloads) VALUES('A','film','old','STD',1,150)")
db.execute(upgrade)
assert list(db.execute('pragma table_info(lut)')) == expected
assert db.execute('SELECT overview,detail_lang FROM lut').fetchone() == ('old',None)
db.commit()


def merge(code, downloads, fields):
    db.execute(insert, (code,))
    db.execute(update, (*fields[:5], downloads, *fields[5:], code))


def todo(lang, samples=False):
    predicate = pending + ' OR '+sample if samples else 'enriched=1 AND ('+pending+')'
    return [r[0] for r in db.execute('SELECT code FROM lut WHERE '+predicate+' ORDER BY code',(lang,))]


fields = ('title','C','creator','movie','JP','path','before','after')
with db:
    merge('A',100,fields)
    merge('B',120,fields)
    merge('A',99,('',)*8)
assert todo('en') == ['A'] and todo('en',True) == ['A','B']
assert db.execute("SELECT title,creator_code,creator_name,genre_code,country_code,thumb_path,thumb_before,thumb_after,downloads,enriched,overview,photo_style FROM lut WHERE code='A'").fetchone() == (*fields,150,1,'old','STD')
with db:
    db.execute("UPDATE lut SET detail_lang='en',thumb_before='' WHERE code='A'")
    merge('A',155,('',)*8)
assert todo('en') == [] and todo('en',True) == ['A','B']
assert todo('ja') == ['A']
assert db.execute("SELECT downloads FROM lut WHERE code='A'").fetchone()==(155,)
try:
    with db:
        merge('C',200,fields)
        merge('B',500,fields)
        db.execute("INSERT INTO lut(code) VALUES('B')")
except sqlite3.IntegrityError:
    pass
else:
    raise AssertionError('expected transaction failure')
assert db.execute("SELECT code,downloads FROM lut ORDER BY code").fetchall()==[('A',155),('B',120)]
print('PASS SQLite',sqlite3.sqlite_version,'v6 migration, v7 schema, merge, language retry, samples, rollback')
