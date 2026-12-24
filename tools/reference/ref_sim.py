"""Reference flag-level simulation with the book's resolve rules (commit / retry / patience).
Usage: python3 -I ref_sim.py <script dir> <runs>"""
import sys, re, random, collections
sys.path.insert(0, __import__('os').path.dirname(__import__('os').path.abspath(__file__))); import ref_parse as rp
rp.SCRIPT = sys.argv[1]; RUNS = int(sys.argv[2])
eps, _ = rp.load()
METER = ('M+', 'M-')
def holds(cond, S): return all((nm in S) == (sg != '-') for sg, nm in re.findall(r'([+\-]?)([A-Z0-9_]+)', cond))
def resolve_mode(ch):
    o = ch['options']
    if any(x['kind'] == 'pin' for x in o):
        return 'commit' if any(x['result'] != 'right' and [f for f in x['flags'] if f not in METER] for x in o) else 'patience'
    if all(x['result'] != 'wrong' for x in o): return 'commit'
    if any(x['result'] != 'wrong' and [f for f in x['flags'] if f not in METER] for x in o): return 'commit'
    return 'retry'
def play(e, S, rnd, stats):
    on = True
    for it in e['items']:
        if it['t'] == 'branch': on = holds(it['name'], S); continue
        if it['t'] == 'branch_end': on = True; continue
        if not on or it['t'] != 'choice': continue
        opts = list(it['options']); mode = resolve_mode(it); stats[mode] += 1
        if mode == 'commit':
            S.update(f for f in rnd.choice(opts)['flags'] if f not in METER)
        elif mode == 'retry':
            left = opts[:]
            while True:
                o = rnd.choice(left); left.remove(o)
                S.update(f for f in o['flags'] if f not in METER)
                if o['result'] != 'wrong': break
                if not left: stats['RETRY_NO_RIGHT'] += 1; break
        else:
            patience, left = 3, opts[:]
            while left and patience > 0:
                if rnd.random() < 0.15: break                      # player steps away
                o = rnd.choice(left); left.remove(o)
                if o['result'] == 'right': S.update(f for f in o['flags'] if f not in METER); break
                if o['result'] == 'wrong': S.update(f for f in o['flags'] if f not in METER); patience -= 1
ends = collections.Counter(); stats = collections.Counter(); carries = [set() for _ in eps]
for r in range(RUNS):
    rnd = random.Random(r); S = set()
    for i, e in enumerate(eps):
        play(e, S, rnd, stats)
        if e['n'] == 5: ends[tuple(sorted(S & {'LIKHA', 'BACHA', 'GAYA'}))] += 1
        carries[i].add(frozenset(S))
print('E5 ending-flag combinations over', RUNS, 'runs:', dict(ends))
print('choices resolved by mode:', {k: v for k, v in stats.items()})
print('distinct flag sets at end of each episode:', [len(c) for c in carries])
