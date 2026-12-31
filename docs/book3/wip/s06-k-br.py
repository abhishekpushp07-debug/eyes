#!/usr/bin/env python3
"""br.py <out with app.json> <report> <line>... ; a line is  break|title[ episode][ roads]  or  break|[:module ]+ClassWord,ClassWord
Each line is one Java of its own. Prints what the walk said."""
import json, os, re, subprocess, sys, time
from concurrent.futures import ThreadPoolExecutor
ROOT = subprocess.check_output(['git', 'rev-parse', '--show-toplevel'], text=True).strip()
sys.path.insert(0, f'{ROOT}/tools/book3/shards')
import shards

def one(out, how, line):
    name, what = line.split('|', 1)
    env, words = dict(os.environ), ['OrderedWalkTest']
    if what.startswith(':'):
        module, what = what.split()
        how = json.load(open(f'{out}/{module[1:].replace(":", ".")}.json'))
    if what.startswith('+'):
        words = what[1:].split(',')
    else:
        title, *rest = what.split()
        env.update(STUDIO_WALK_TITLE=title, STUDIO_WALK_ROADS='best', STUDIO_WALK_EPISODE='')
        for word in rest:
            env['STUDIO_WALK_EPISODE' if word.isdigit() else 'STUDIO_WALK_ROADS'] = word
    classes = shards.found(how, words)
    home = f'{out}/{re.sub("[^a-zA-Z0-9]+", "-", line)}'
    os.makedirs(home, exist_ok=True)
    call = [how['java'], *how['args'], *([f'-Dstudio.break={name}'] if name != 'none' else []), f'-Djava.io.tmpdir={home}', '-cp', ':'.join([shards.starter(how), *how['cp']]), 'Parts', *classes]
    with shards.slot():
        begun = time.time()
        try:
            said = subprocess.run(call, cwd=how['dir'], env=env, text=True, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=1500).stdout
        except subprocess.TimeoutExpired as late:
            said = 'TIMEOUT ' + str(late.stdout or '')[-2000:]
    open(f'{home}/log.txt', 'w').write(said)
    good = re.search(r'^OK \((\d+) tests?\)', said, re.M)
    red = [f'{a.split("(")[0][:60]}: {b[:330]}' for a, b in re.findall(r'^\d+\) (.*)\n(.{0,600})', said, re.M)]
    finds = sorted(set(re.findall(r'^finding=(.*)$', said, re.M)))
    mark = 'RED  ' if red else 'FOUND' if finds else 'green' if good else 'DEAD '
    text = f'{mark} {line}  [{time.time() - begun:.0f} s] ' + ''.join(f'\n      {x}' for x in red[:6] + [f[:200] for f in finds[:4]])
    print(text, flush=True)
    return text

def main(out, report, *lines):
    how = json.load(open(f'{out}/app.json'))
    if lines and lines[0].startswith('@'):
        lines = [l.strip() for l in open(lines[0][1:]) if l.strip() and not l.startswith('#')]
    with ThreadPoolExecutor(int(os.environ.get('JAVAS', 1))) as pool:
        texts = list(pool.map(lambda line: one(out, how, line), lines))
    open(report, 'w').write('\n'.join(texts) + '\n')

main(*sys.argv[1:])
