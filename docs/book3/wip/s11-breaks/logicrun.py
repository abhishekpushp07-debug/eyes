"""breaks.py for build-logic: its tests run in a build of their own. logicrun.py <out> <table>"""
import json, os, runpy, subprocess, sys
from concurrent.futures import ThreadPoolExecutor
SHARDS = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../../../tools/book3/shards')
sys.path.insert(0, SHARDS)
import shards
out, table = os.path.abspath(sys.argv[1]), runpy.run_path(sys.argv[2])
root = os.path.join(out, 'tree')
head = subprocess.check_output(['git', 'rev-parse', 'HEAD'], text=True).strip()
os.makedirs(out, exist_ok=True)
if not os.path.isdir(root):
    subprocess.run(['git', 'worktree', 'add', '-q', '--detach', root, head], check=True)
subprocess.run(['git', 'checkout', '-q', '--detach', '-f', head], cwd=root, check=True)
before = {}
for name, path, right, wrong in table['BREAKS']:
    file = os.path.join(root, path)
    text = open(file).read()
    before.setdefault(file, text)
    assert before[file].count(right) == 1, f'{name}: stands {before[file].count(right)} times in {path}'
    assert right in text, f'{name}: another break has changed it'
    open(file, 'w').write(text.replace(right, f'(if (System.getProperty("M") == "{name}") {{ {wrong} }} else {{ {right} }})'))
done = subprocess.run(['flock', '/tmp/book3-pure-0.lock', '../gradlew', '--console=plain', '--max-workers=3', '-Dorg.gradle.jvmargs=-Xmx3g -Dfile.encoding=UTF-8',
                       '-Pkotlin.daemon.jvmargs=-Xmx2560m', '-I', os.path.join(SHARDS, 'cp.init.gradle'), '--no-configuration-cache', ':convention:printTestCp'],
                      cwd=root + '/build-logic', env={**os.environ, 'CP_OUT': out, 'BROKEN': '1', 'STUDIO_PURE': '1'}, text=True, capture_output=True)
if done.returncode:
    sys.exit(done.stdout[-3000:] + done.stderr[-4000:])
how = json.load(open(f'{out}/convention.json'))
def verdict(name):
    count, red = shards.run(how, table['TESTS'], os.path.join(out, 'runs', name), f'-DM={name}')
    return name, 'RED ' + '; '.join(line for line in red[:6]) if red else f'GREEN {count}'
with ThreadPoolExecutor(shards.SLOTS) as pool:
    for name, said in pool.map(verdict, ['CLEAN', *(one[0] for one in table['BREAKS'])]):
        print(f'{name:24} {said}', flush=True)
