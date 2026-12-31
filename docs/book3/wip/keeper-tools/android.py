#!/usr/bin/env python3
"""The Android modules one after the other in three parts each (S13's shards.py), compiled once for all of them, so another build may run beside it.
   s11-android.py <folder outside the tree> :ui:phone :surfaces :app       in the worktree; a line for each finished module, its reds below it"""
import os, subprocess, sys, time
root = subprocess.check_output(['git', 'rev-parse', '--show-toplevel'], text=True).strip()
sys.path.insert(0, f'{root}/tools/book3/shards')
import json, shards
from concurrent.futures import ThreadPoolExecutor
out, modules = os.path.abspath(sys.argv[1]), sys.argv[2:]
seconds = json.load(open(f'{root}/tools/book3/shards/seconds.json'))
hows = shards.compiled(root, out, *modules)
print('compiled', flush=True)
for module, how in zip(modules, hows):
    begun = time.time(); parts = shards.split(shards.found(how, ()), seconds)
    with ThreadPoolExecutor(shards.SLOTS) as pool:
        kept = shards.results(how) if hasattr(shards, 'results') else '-Dnothing=kept'
        results = list(pool.map(lambda one: shards.run(how, one[1], f'{out}/{module[1:].replace(":", ".")}-{one[0]}', kept), enumerate(parts)))
    red = [line for _, failed in results for line in failed]
    print(f'{module}: {sum(done for done, _ in results)} tests in {sum(map(len, parts))} classes, {len(red)} failed, {time.time() - begun:.0f} s', *(f'  RED {line[:420]}' for line in red), sep='\n', flush=True)
