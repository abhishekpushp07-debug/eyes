#!/usr/bin/env python3
"""Breaks many rules with ONE compile. Run it in your worktree: it breaks a checkout of your last commit, <folder>/tree, and never your files.

  breaks.py <folder outside the tree> table.py ...     several tables, also of several modules, are still one compile

table.py holds
  MODULE = ':engine'                      the module whose tests run
  TESTS = ['studio.engine.PhonesTest']
  FILES = {'path/of/New.kt': 'text'}      what the broken expressions need beside them, if they need anything
  BREAKS = [('name', 'path/of/File.kt', 'expression as it stands, once in the file', 'broken expression'), ...]
Break one operand and never the whole condition of an if: behind the switch the compiler no longer knows that a name is not null.
Each expression becomes (if (System.getProperty("M") == "name") broken else right). The clean run and every broken one then go side by
side without Gradle. Keep the folder, the second time is quicker. CLEAN must be green; a break that says GREEN has no test that holds it.
The runs share the three slots of shards.py. WAIT=<seconds> for one run. REV=<commit> breaks another commit than the last.
"""
import os, runpy, subprocess, sys
from concurrent.futures import ThreadPoolExecutor

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../../../tools/book3/shards'))
import shards  # noqa: E402

out, tables = os.path.abspath(sys.argv[1]), [runpy.run_path(path) for path in sys.argv[2:]]
root = os.path.join(out, 'tree')
head = subprocess.check_output(['git', 'rev-parse', os.environ.get('REV', 'HEAD')], text=True).strip()
os.makedirs(out, exist_ok=True)
if not os.path.isdir(root):
    subprocess.run(['git', 'worktree', 'add', '-q', '--detach', root, head], check=True)
subprocess.run(['git', 'checkout', '-q', '--detach', '-f', head], cwd=root, check=True)
subprocess.run(['git', 'clean', '-fdq'], cwd=root, check=True)
names = [one[0] for table in tables for one in table['BREAKS']]
assert len(names) == len(set(names)), f'twice: {sorted(name for name in names if names.count(name) > 1)}'
before = {}
for table in tables:
    for path, text in table.get('FILES', {}).items():
        os.makedirs(os.path.dirname(os.path.join(root, path)), exist_ok=True)
        open(os.path.join(root, path), 'w').write(text)
    for name, path, right, wrong in table['BREAKS']:
        file = os.path.join(root, path)
        text = open(file).read()
        before.setdefault(file, text)
        # Two breaks of one expression lie inside each other, so the count is taken in the file as it was.
        assert before[file].count(right) == 1, f'{name}: stands {before[file].count(right)} times in {path}'
        assert right in text, f'{name}: a break before it has cut it up, put the larger one first'
        open(file, 'w').write(text.replace(right, f'(if (System.getProperty("M") == "{name}") {{ {wrong} }} else {{ {right} }})'))
os.environ['BROKEN'] = '1'
modules = list(dict.fromkeys(table['MODULE'] for table in tables))
hows = dict(zip(modules, shards.compiled(root, out, *modules)))


def verdict(job):
    table, name = job
    label = f'CLEAN {os.path.basename(table["__file__"])[:-3]}' if name == 'CLEAN' else name
    count, red = shards.run(hows[table['MODULE']], table['TESTS'], os.path.join(out, 'runs', label.replace(' ', '-')), f'-DM={name}')
    return label, 'RED ' + '; '.join(line.split(' | ')[0] for line in red[:6]) if red else f'GREEN {count}'


jobs = [(table, name) for table in tables for name in ('CLEAN', *(one[0] for one in table['BREAKS']))]
with ThreadPoolExecutor(shards.SLOTS) as pool:
    for name, said in pool.map(verdict, jobs):
        print(f'{name:24} {said}', flush=True)
