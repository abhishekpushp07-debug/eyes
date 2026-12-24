"""Random play. Walk the parsed script with random choices, carrying flags from episode to episode,
and report: which ends are reached, whether every branch can be entered, and words read on a path."""
import os, re, sys, random, collections
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from parse import load

def holds(cond, S):
    return all((nm in S) == (sg != '-') for sg, nm in re.findall(r'([+\-]?)([A-Z0-9_]+)', cond))

def wc(*texts):
    return sum(len(t.split()) for t in texts if t)

def play(ep, S, rnd, seen=None, best=False):
    """One pass through one episode. Returns words read. S is updated in place."""
    on, words = True, wc(ep['logline'])
    for x in ep['items']:
        t = x['t']
        if t == 'branch':
            on = holds(x['name'], S)
            if seen is not None:
                seen[(ep['n'], x['line'])] += on
            continue
        if t == 'branch_end':
            on = True; continue
        if not on or t == 'note':
            continue
        if t == 'choice':
            opts = x['options']
            if best:
                o = next((o for o in opts if o['result'] == 'right'), opts[0])
            else:
                o = rnd.choice(opts)
            S.update(o['flags'])
            words += wc(x['prompt'], o['label'], o['outcome'])
        else:
            words += wc(x.get('text'), x.get('title'), x.get('desc'), x.get('name') if t == 'thread' else '')
    return words

if __name__ == '__main__':
    N = int(sys.argv[1]) if len(sys.argv) > 1 else 4000
    eps, bad = load(); assert not bad
    rnd = random.Random(20280229)
    seen = collections.Counter(); total = {}
    for e in eps:
        for x in e['items']:
            if x['t'] == 'branch': total[(e['n'], x['line'])] = x['name']
    ends5, ends8, e9 = collections.Counter(), collections.Counter(), collections.Counter()
    ends11, plea12, e10 = collections.Counter(), collections.Counter(), collections.Counter()
    bad11 = bad12 = 0
    e13, plea14, ends15 = collections.Counter(), collections.Counter(), collections.Counter()
    bad14 = bad15 = 0
    def ending(S):
        """Which of the eight endings this play reached, or 0 if none or more than one."""
        picked = [f for f in ('END7', 'END6', 'END1', 'END2', 'END4', 'RASM15') if f in S]
        if len(picked) != 1: return 0
        f = picked[0]
        if f != 'RASM15': return int(f[3])
        if 'LAMP15' in S and 'GOLI15' in S: return 8 if 'GAYAB13' in S else 3
        return 5
    wmin, wmax = collections.defaultdict(lambda: 10**9), collections.defaultdict(int)
    bad5 = bad8 = 0
    for i in range(N):
        S = set()
        for e in eps:
            w = play(e, S, rnd, seen)
            wmin[e['n']] = min(wmin[e['n']], w); wmax[e['n']] = max(wmax[e['n']], w)
            if e['n'] == 5:
                got = [f for f in ('LIKHA', 'BACHA', 'GAYA') if f in S]
                bad5 += len(got) != 1; ends5[tuple(got)] += 1
            if e['n'] == 8:
                got = [f for f in ('LIKHA8', 'BACHA8', 'GAYA8') if f in S]
                bad8 += len(got) != 1; ends8[tuple(got)] += 1
            if e['n'] == 9:
                e9['clean' if 'SAAF' in S else 'he knew'] += 1
                e9['SAAF without RAKHA or with LIKHDIYA'] += ('SAAF' in S) and not ('RAKHA' in S and 'LIKHDIYA' not in S)
                e9['stood at the grave'] += 'SEWRI' in S
                e9['got the name at the grave'] += ('SEWRI' in S and 'SACH7' in S)
            if e['n'] == 10:
                e10['she turned back herself'] += 'MAANI' in S
                e10['caught the constable'] += 'KOHNI' in S
            if e['n'] == 11:
                got = [f for f in ('LIKHA11', 'BACHA11', 'GAYA11') if f in S]
                bad11 += len(got) != 1; ends11[tuple(got)] += 1
                ends11['wrote, and the spoon was never found'] += ('LIKHA11' in S and 'CHAMACH' not in S)
            if e['n'] == 12:
                got = [f for f in ('RAAZ12', 'BHAVE12', 'SAAL12', 'DARWAZA12') if f in S]
                bad12 += len(got) != 1; plea12[tuple(got)] += 1
            if e['n'] == 13:
                e13['she is gone by morning'] += 'GAYAB13' in S
                e13['he was silent twice'] += ('CHUP1' in S and 'CHUP2' in S)
                e13['he matched the bars'] += 'BAAR13' in S
            if e['n'] == 14:
                got = [f for f in ('IMAAN14', 'JEET14', 'INKAAR14') if f in S]
                bad14 += len(got) != 1; plea14[tuple(got)] += 1
                plea14['she warned him about the ninth tablet'] += 'BATAYA_G' in S
                plea14['Ratan wrote'] += 'LIKHA_R' in S
            if e['n'] == 15:
                k = ending(S); bad15 += k == 0; ends15[k] += 1
    never = sorted(k for k in total if seen[k] == 0)
    print('runs', N)
    print('EP5 ends', dict(ends5), 'runs without exactly one end:', bad5)
    print('EP8 ends', dict(ends8), 'runs without exactly one end:', bad8)
    print('EP9', dict(e9))
    print('EP10', dict(e10))
    print('EP11 ends', dict(ends11), 'runs without exactly one end:', bad11)
    print('EP12 pleas', dict(plea12), 'runs without exactly one plea:', bad12)
    if e13: print('EP13', dict(e13))
    if plea14: print('EP14 pleas', dict(plea14), 'runs without exactly one plea:', bad14)
    if ends15:
        names = {1: 'Likha', 2: 'Papa ka beta', 3: 'Bari', 4: 'Paanchvi kursi', 5: 'Taameel', 6: 'Abhiyojan', 7: 'Khata band', 8: 'Naya roznama', 0: 'NONE'}
        print('EP15 endings', {names[k]: ends15[k] for k in sorted(ends15)}, 'runs without exactly one ending:', bad15,
              'endings never reached:', [names[k] for k in range(1, 9) if not ends15[k]])
    print('branches', len(total), 'never entered:', [(k, total[k]) for k in never])
    print('words on a random path, min-max:', {n: (wmin[n], wmax[n]) for n in sorted(wmin)})
    S = set()
    print('words on the best path:', {e['n']: play(e, S, rnd, best=True) for e in eps})
