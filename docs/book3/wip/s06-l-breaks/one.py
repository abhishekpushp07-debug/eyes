"""one.py <module json> <log> [ENV=x ...] name|ClassWord,ClassWord ...   a class word that starts with = is the whole simple name"""
import json, os, subprocess, sys, tempfile
sys.path.insert(0, '/home/user/s06-j/tools/book3/shards'); import shards
how, log, rest = json.load(open(sys.argv[1])), sys.argv[2], sys.argv[3:]
env = dict(os.environ); items = []
for r in rest:
    if '|' not in r: k, v = r.split('=', 1); env[k] = v; continue
    name, words = r.split('|'); got = []
    for w in words.split(','):
        got += [c for c in shards.found(how, [w.lstrip('=')]) if not w.startswith('=') or c.split('.')[-1] == w[1:]]
    assert got, r
    items.append(name + '|' + ','.join(dict.fromkeys(got)))
folder = tempfile.mkdtemp(prefix='breaks-')
subprocess.run([how['java'] + 'c', '-cp', ':'.join(how['cp']), '-d', folder, os.path.dirname(os.path.abspath(__file__)) + '/Breaks.java'], check=True)
with shards.slot(), open(log, 'w') as out:
    left = items
    while left:
        code = subprocess.run([how['java'], *how['args'], f'-Djava.io.tmpdir={folder}', '-cp', ':'.join([folder, *how['cp']]), 'Breaks', *left], cwd=how['dir'], env=env, stdout=out, stderr=subprocess.STDOUT).returncode
        done = open(log).read().count('\n### green') + open(log).read().count('\n### RED') + open(log).read().count('\n### HANGS') + open(log).read().startswith('### ')
        if code == 0 or done <= len(items) - len(left): break
        left = items[done:]
