"""Breaks the files of the fixture p69 and not the code: one after the other, in the checkout of breaks.py. No compile.
  cart_data.py <folder of breaks.py> [names]     after breaks.py has compiled :script:compiler, :sim and :engine into that folder"""
import json, os, re, subprocess, sys
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../../../tools/book3/shards'))
import shards
out = sys.argv[1]; root = out + '/tree'
hows = {m: json.load(open(f'{out}/{m}.json')) for m in ('script.compiler', 'sim', 'engine')}
A = 'titles/_fixtures/p69/after/seasons/s1/e1.bind.toml'; A2 = 'titles/_fixtures/p69/after/seasons/s1/e2.bind.toml'
B = 'titles/_fixtures/p69/seasons/s1/e1.bind.toml'; L = 'titles/_fixtures/p69/after/book/second-look.toml'
def sub(a, b, n=1):
    def go(t):
        assert a in t, a
        return t.replace(a, b, n)
    return go
def swap(a, b): return lambda t: t.replace(a, '@@', 1).replace(b, a, 1).replace('@@', b, 1)
BREAKS = [
    ('CLEAN', A, lambda t: t),
    ('film-time', A, sub('text = "21:32.', 'text = "21:23.')),
    ('film-swap', A, swap('moment(gate, 9.2, 2.6)', 'moment(gate, 2.4, 2)')),
    ('film-wide', A, sub('moment(gate, 5.48, 0.88)', 'moment(gate, 5.48, 1.3)')),
    ('room-swap', A, swap('spot(storeroom, square)', 'spot(storeroom, crate)')),
    ('no-yes', L, lambda t: t[t.index('[[look]]', 9):]),
    ('no-first-film', B, sub('assets = ["gate"]', 'assets = []')),
    ('thing-swap', A2, swap('thing(gate, lamp)', 'thing(gate, light)')),
    ('spot-swap', A2, swap('spot(storeroom, lamp)', 'spot(storeroom, ladder)')),
    ('no-still', A, sub('still = "gate-in"\n', '')),
]
only = sys.argv[2:]
for name, path, change in BREAKS:
    if only and name not in only: continue
    file = f'{root}/{path}'; before = open(file).read()
    try:
        open(file, 'w').write(change(before))
        how = hows['script.compiler']
        made = subprocess.run([how['java'], '-Xmx1g', '-cp', ':'.join(how['cp']), 'studio.script.compiler.CartTitleKt', f'{root}/script/compiler/build/fixtures/cart'], cwd=how['dir'], text=True, capture_output=True)
        if made.returncode:
            print(f'{name:14} REFUSED {made.stderr.strip()[-400:].splitlines()[0][:300]}', flush=True); continue
        said = []
        for module, test in (('script.compiler', 'studio.script.compiler.CartTitleTest'), ('sim', 'studio.sim.CartStoryTest'), ('engine', 'studio.engine.SecondLookSaveTest')):
            count, red = shards.run(hows[module], [test], f'{out}/runs/data-{name}-{module}')
            said.append(f'{test.split(".")[-1]} ' + ('RED ' + '; '.join(r.split('(')[0] for r in red) if red else f'green {count}'))
        print(f'{name:14} ' + ' | '.join(said), flush=True)
    finally:
        open(file, 'w').write(before)
