#!/usr/bin/env python3
"""Breaks many rules with ONE compile. Run it in your worktree: it breaks a checkout of your last commit, <folder>/tree, and never your files.

  breaks.py <folder outside the tree> table.py

table.py holds
  MODULE = ':engine'                      the module whose tests run
  TESTS = ['studio.engine.PhonesTest']
  BREAKS = [('name', 'path/of/File.kt', 'expression as it stands, once in the file', 'broken expression'), ...]
Break one operand and never the whole condition of an if: behind the switch the compiler no longer knows that a name is not null.
Each expression becomes (if (System.getProperty("M") == "name") broken else right). The clean run and every broken one then go side by
side without Gradle. Keep the folder, the second time is quicker. CLEAN must be green; a break that says GREEN has no test that holds it.
The runs share the three slots of shards.py. WAIT=<seconds> for one run.
"""
import os, runpy, subprocess, sys
from concurrent.futures import ThreadPoolExecutor

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../../../tools/book3/shards'))
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../../../tools/book3/shards'))
import shards  # noqa: E402

out, table = os.path.abspath(sys.argv[1]), runpy.run_path(sys.argv[2])
module, tests, breaks = table['MODULE'], table['TESTS'], table['BREAKS']
root = os.path.join(out, 'tree')
head = subprocess.check_output(['git', 'rev-parse', 'HEAD'], text=True).strip()
os.makedirs(out, exist_ok=True)
if not os.path.isdir(root):
    subprocess.run(['git', 'worktree', 'add', '-q', '--detach', root, head], check=True)
subprocess.run(['git', 'checkout', '-q', '--detach', '-f', head], cwd=root, check=True)
before = {}
for name, path, right, wrong in breaks:
    file = os.path.join(root, path)
    text = open(file).read()
    before.setdefault(file, text)
    # Two breaks of one expression lie inside each other, so the count is taken in the file as it was.
    assert before[file].count(right) == 1, f'{name}: stands {before[file].count(right)} times in {path}'
    open(file, 'w').write(text.replace(right, f'(if (System.getProperty("M") == "{name}") {{ {wrong} }} else {{ {right} }})'))
os.environ['BROKEN'] = '1'
how, = shards.compiled(root, out, module)


def verdict(name):
    count, red = shards.run(how, tests, os.path.join(out, 'runs', name), f'-DM={name}')
    return name, 'RED ' + '; '.join(line.split(' | ')[0] for line in red[:6]) if red else f'GREEN {count}'


with ThreadPoolExecutor(shards.SLOTS) as pool:
    for name, said in pool.map(verdict, ['CLEAN', *(one[0] for one in breaks)]):
        print(f'{name:24} {said}', flush=True)
