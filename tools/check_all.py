"""Run local regression checks. Optional Xerial JDBC jar enables integration coverage."""
import argparse
from pathlib import Path
import subprocess
import sys
import xml.etree.ElementTree as ET
import re

tools = Path(__file__).resolve().parent
parser = argparse.ArgumentParser()
parser.add_argument('--jdbc', type=Path, help='Path to sqlite-jdbc-3.21.0.1.jar')
args = parser.parse_args()
for name in ['compact', 'sync', 'details', 'search', 'search_requests', 'tabs', 'catalog_db', 'retry', 'cache']:
    print('Checking', name, flush=True)
    subprocess.run([sys.executable, str(tools/f'check_{name}.py')], check=True)
if args.jdbc:
    subprocess.run([sys.executable, str(tools/'check_jdbc.py'), str(args.jdbc.resolve())],check=True)
else:
    print('Skipped optional SQLite JDBC integration. Supply --jdbc to run it.')
res = tools.parent/'app/src/main/res'
for folder in ['values','values-en','values-ja','values-zh-rTW']:
    nodes = ET.parse(res/folder/'strings.xml').findall('string')
    formats = {n.attrib['name']: sorted(re.findall(r'%(\d+\$)?[-0-9.]*([dsf])',''.join(n.itertext())))
               for n in nodes}
    if len(formats)!=len(nodes):
        raise AssertionError('Duplicate resources in '+folder)
    if folder=='values':
        baseline = formats
    for key in formats.keys() | baseline.keys():
        if formats.get(key)!=baseline.get(key):
            raise AssertionError(f'{folder} mismatch: {key}')
    print('PASS',folder,len(nodes),'strings')
print('PASS all selected checks')
