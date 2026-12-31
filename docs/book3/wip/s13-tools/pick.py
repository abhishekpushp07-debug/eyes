"""pick.py <breaks folder> table.py ...  name@table ...   runs the named breaks first and then every other one of the tables, on what is compiled. No Gradle."""
import json, os, runpy, sys
from concurrent.futures import ThreadPoolExecutor
sys.path.insert(0, '/home/user/s13-s04/tools/book3/shards')
import shards
out = os.path.abspath(sys.argv[1])
tables = {os.path.basename(p)[:-3]: runpy.run_path(p) for p in sys.argv[2:] if p.endswith('.py')}
first = [a.split('@') for a in sys.argv[2:] if '@' in a]
rest = [] if os.environ.get('ONLY') else [[n, t] for t, x in tables.items() for n in ['CLEAN', *(b[0] for b in x['BREAKS'])]]
jobs = first + [j for j in rest if j not in first]
def verdict(job):
    name, t = job; x = tables[t]
    how = json.load(open(f"{out}/{x['MODULE'][1:].replace(':', '.')}.json"))
    count, red = shards.run(how, x['TESTS'], f'{out}/runs/{t}-{name}', f'-DM={name}')
    return t, name, 'RED ' + '; '.join(l.split(' | ')[0] for l in red[:9]) if red else f'GREEN {count}'
with ThreadPoolExecutor(shards.SLOTS) as pool:
    for t, name, said in pool.map(verdict, jobs):
        print(f'{t:12} {name:28} {said}', flush=True)
