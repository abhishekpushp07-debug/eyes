#!/usr/bin/env python3
"""breaks.py for several modules with one compile: their tables share one tree, and each break runs the tests of its own table.

  several.py <folder outside the tree> tables/model.py tables/compiler.py tables/engine.py tables/sim.py [name...]

It breaks a checkout of your last commit, <folder>/tree, and never your files. With names only those breaks run, and nothing is
compiled again. Behind them `data.py <folder> tables/simdata.py` finds its classes. CLEAN must be green for every table; a break
that says GREEN has no test that holds it. A break that stands in no table of a module says nothing about the other modules.
"""
import json, os, runpy, subprocess, sys
from concurrent.futures import ThreadPoolExecutor

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../../../tools/book3/shards'))
import shards  # noqa: E402

out, paths, names = os.path.abspath(sys.argv[1]), [a for a in sys.argv[2:] if a.endswith('.py')], [a for a in sys.argv[2:] if not a.endswith('.py')]
tables = [runpy.run_path(path) for path in paths]
root = os.path.join(out, 'tree')


def put_in():
    head = subprocess.check_output(['git', 'rev-parse', 'HEAD'], text=True).strip()
    os.makedirs(out, exist_ok=True)
    if not os.path.isdir(root):
        subprocess.run(['git', 'worktree', 'add', '-q', '--detach', root, head], check=True)
    subprocess.run(['git', 'checkout', '-q', '--detach', '-f', head], cwd=root, check=True)
    before, files, faults = {}, {}, []
    for name, path, right, wrong in (one for table in tables for one in table['BREAKS']):
        if path not in before:
            before[path] = files[path] = open(os.path.join(root, path)).read()
        if before[path].count(right) != 1 or right not in files[path]:
            faults.append(f'{name}: stands {before[path].count(right)} times in {path}')
            continue
        files[path] = files[path].replace(right, f'(if (System.getProperty("M") == "{name}") {{ {wrong} }} else {{ {right} }})')
    if faults:
        sys.exit('\n'.join(faults))
    for path, text in files.items():
        open(os.path.join(root, path), 'w').write(text)
    os.environ['BROKEN'] = '1'
    shards.compiled(root, out, *(table['MODULE'] for table in tables))


def verdict(one):
    table, name = one
    how = json.load(open(f'{out}/{table["MODULE"][1:].replace(":", ".")}.json'))
    count, red = shards.run(how, table['TESTS'], os.path.join(out, 'runs', table['MODULE'][1:].replace(':', '.') + '-' + name), f'-DM={name}')
    return f'{table["MODULE"]} {name}', 'RED ' + '; '.join(line.split(' | ')[0] for line in red[:4]) if red else f'GREEN {count}'


if not names:
    put_in()
jobs = [(table, name) for table in tables for name in ['CLEAN', *(b[0] for b in table['BREAKS'])] if not names or name in names]
with ThreadPoolExecutor(shards.SLOTS) as pool:
    for name, said in pool.map(verdict, jobs):
        print(f'{name:34} {said}', flush=True)
