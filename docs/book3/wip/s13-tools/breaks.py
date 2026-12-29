#!/usr/bin/env python3
"""Breaks many rules with ONE compile. Run it in your worktree: it breaks a checkout of your last commit, <folder>/tree, and never your files.

  breaks.py <folder outside the tree> table.py

table.py holds
  MODULE = ':engine'                      the module whose tests run
  TESTS = ['studio.engine.PhonesTest']
  BREAKS = [('name', 'path/of/File.kt', 'expression as it stands, once in the file', 'broken expression'), ...]
Each expression becomes (if (System.getProperty("M") == "name") broken else right). The clean run and every broken one then go side by
side without Gradle. Keep the folder, the second time is quicker. CLEAN must be green; a break that says GREEN has no test that holds it.
JOBS=<n> runs at once (3 for a pure module, 2 for an Android one), WAIT=<seconds> for one run.
"""
import json, os, re, runpy, subprocess, sys
from concurrent.futures import ThreadPoolExecutor

here = os.path.dirname(os.path.abspath(__file__))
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
pure = 'p.sh' if module.startswith((':script', ':engine', ':sim', ':kernel')) else 'g.sh'
log = subprocess.run(['bash', f'tools/book3/{pure}', '-I', f'{here}/cp.init.gradle', '--no-configuration-cache', f'{module}:printTestCp'],
                     cwd=root, env={**os.environ, 'CP_OUT': out}, text=True, capture_output=True).stdout
if 'exit 0' not in log:
    sys.exit(log[-3000:])
how = json.load(open(f'{out}/{module[1:].replace(":", ".")}.json'))


def run(name):
    home = os.path.join(out, 'runs', name)
    os.makedirs(home, exist_ok=True)
    call = [how['java'], *how['args'], f'-DM={name}', f'-Djava.io.tmpdir={home}', '-cp', ':'.join(how['cp']), 'org.junit.runner.JUnitCore', *tests]
    try:
        done = subprocess.run(call, cwd=how['dir'], text=True, capture_output=True, timeout=int(os.environ.get('WAIT', 600)))
        said = done.stdout + done.stderr
    except subprocess.TimeoutExpired:
        said = 'Failures: it never ended'
    open(f'{home}/log.txt', 'w').write(said)
    red = re.findall(r'^\d+\) (.*)$', said, re.M)
    count = re.search(r'^OK \((\d+) tests?\)', said, re.M)
    if count:
        return name, f'GREEN {count[1]}'
    return name, 'RED ' + ('; '.join(red[:6]) if red else said[-300:])


jobs = int(os.environ.get('JOBS', 3 if pure == 'p.sh' else 2))
with ThreadPoolExecutor(jobs) as pool:
    for name, verdict in pool.map(run, ['CLEAN', *(b[0] for b in breaks)]):
        print(f'{name:24} {verdict}', flush=True)
