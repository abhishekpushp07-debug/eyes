"""Breaks of titles, one after the other, with the classes that breaks.py compiled into <out>/tree. data.py <out> <table>"""
import json, os, runpy, sys
from concurrent.futures import ThreadPoolExecutor
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../../../tools/book3/shards'))
import shards
out, table = os.path.abspath(sys.argv[1]), runpy.run_path(sys.argv[2])
how = json.load(open(f'{out}/{table["MODULE"][1:].replace(":", ".")}.json'))
tree = os.path.join(out, 'tree')
for name, path, right, wrong in table['BREAKS']:
    file = os.path.join(tree, path)
    text = open(file).read()
    assert text.count(right) == 1, (name, text.count(right))
    try:
        open(file, 'w').write(text.replace(right, wrong))
        count, red = shards.run(how, table['TESTS'], os.path.join(out, 'runs', name))
    finally:
        open(file, 'w').write(text)
    print(f'{name:24}', 'RED ' + '; '.join(red[:4]) if red else f'GREEN {count}', flush=True)
