"""Apply the people layer to the fifteen episode plans. Run once only: it refuses a file that already has '### Pull'.
usage: python3 -I v2_apply.py <plan dir> <patch file> [<patch file> ...]"""
import re, sys, os

plan = sys.argv[1]
patches = sys.argv[2:]

def parse(paths):
    eps = {}; cur = None; d = None; buf = None
    def flush():
        nonlocal d, buf
        if d is None: return
        kind, arg = d
        lines = [x for x in buf]
        while lines and not lines[-1].strip(): lines.pop()
        e = eps[cur]
        if kind == 'PULL': e['pull'] = lines
        elif kind == 'NEW': e['new'].append((int(arg), lines[0]))
        elif kind == 'APP': e['chg'].append(('app', int(arg), lines[0]))
        elif kind == 'SET': e['chg'].append(('set', int(arg), lines[0]))
        elif kind == 'TIME': e['chg'].append(('time', int(arg), lines[0].strip()))
        elif kind == 'SUB':
            i = lines.index('=>')
            e['chg'].append(('sub', int(arg), '\n'.join(lines[:i]).rstrip(), '\n'.join(lines[i + 1:]).rstrip()))
        elif kind == 'FLAG': e['flag'] += lines
        elif kind == 'LINE': e['line'] += lines
        elif kind == 'MEDIA': e['media'] += lines
        elif kind == 'BUDGET': e['budget'] += lines
        d = None; buf = None
    for p in paths:
        for raw in open(p, encoding='utf-8').read().split('\n'):
            if raw.startswith('@'):
                flush()
                parts = raw[1:].split(' ', 1)
                if parts[0] == 'EP':
                    cur = int(parts[1]); eps[cur] = dict(pull=[], new=[], chg=[], flag=[], line=[], media=[], budget=[])
                else:
                    d = (parts[0], parts[1] if len(parts) > 1 else None); buf = []
            elif d is not None:
                buf.append(raw)
        flush()
    return eps

TAG = re.compile(r' · (KEEP|RESKIN|NEW)\b')
BEAT = re.compile(r'^(\d+)\. (.*)$')
REF = re.compile(r'\b(beats?) (\d+(?:(?:, | and | or |-| to )\d+)*)')

def sections(L):
    idx = {}
    for i, l in enumerate(L):
        if l.startswith('### '): idx[l[4:].strip()] = i
    return idx

def sec_end(L, name):
    idx = sections(L); s = idx[name]
    e = len(L)
    for i in range(s + 1, len(L)):
        if L[i].startswith('### ') or L[i].startswith('## '): e = i; break
    while e - 1 > s and not L[e - 1].strip(): e -= 1
    return e  # insert position: after the last non-blank line of the section

eps = parse(patches)
tot_new = 0; problems = 0
for n in sorted(eps):
    e = eps[n]; p = os.path.join(plan, f'e{n:02d}.md')
    s = open(p, encoding='utf-8').read()
    if '### Pull' in s:
        print(f'E{n:02d}: already has a Pull section; refusing'); problems += 1; continue
    L = s.split('\n'); idx = sections(L)
    b0 = idx['Beats']; b1 = min(i for i in range(b0 + 1, len(L)) if L[i].startswith('### '))
    beats = []  # (oldnum or None, text)
    pre = []; post = []
    seen = False
    for i in range(b0 + 1, b1):
        m = BEAT.match(L[i])
        if m:
            beats.append([int(m.group(1)), m.group(2)]); seen = True
        elif not seen: pre.append(L[i])
        else:
            post.append(L[i])
    # a non-blank line between two beats would be moved: refuse that
    inside = [L[i] for i in range(b0 + 1, b1) if not BEAT.match(L[i]) and L[i].strip()]
    if inside: print(f'E{n:02d}: non-beat lines inside the beat list: {inside[:2]}'); problems += 1
    old = {b[0]: b for b in beats}
    assert [b[0] for b in beats] == list(range(1, len(beats) + 1)), (n, 'beats not 1..N')
    # changes
    for c in e['chg']:
        k = c[1]
        if k not in old: print(f'E{n:02d}: no beat {k}'); problems += 1; continue
        t = old[k][1]
        if c[0] == 'app':
            ms = list(TAG.finditer(t))
            if not ms: print(f'E{n:02d} beat {k}: no tag'); problems += 1; continue
            j = ms[-1].start(); base = t[:j]; add = c[2]
            if re.search(r'[.?!]["\u201d\']?$', base) and add[:1] in '.;':
                rest = add[1:].lstrip(); add = ' ' + rest[:1].upper() + rest[1:]
            t = base + add + t[j:]
        elif c[0] == 'set': t = c[2]
        elif c[0] == 'time':
            j = t.index(' · '); t = c[2] + t[j:]
        elif c[0] == 'sub':
            if t.count(c[2]) != 1: print(f'E{n:02d} beat {k}: substring found {t.count(c[2])} times: {c[2][:50]!r}'); problems += 1; continue
            t = t.replace(c[2], c[3])
        old[k][1] = t
    # insert new beats
    out = []
    for b in beats:
        out.append(b)
        for after, text in e['new']:
            if after == b[0]: out.append([None, text]); tot_new += 1
    bad_after = [a for a, _ in e['new'] if a not in old]
    if bad_after: print(f'E{n:02d}: new beats after missing {bad_after}'); problems += 1
    mapping = {}
    for i, b in enumerate(out, 1):
        if b[0] is not None: mapping[b[0]] = i
    beat_lines = [f'{i}. {b[1]}' for i, b in enumerate(out, 1)]
    # rebuild file
    newL = L[:b0 + 1] + pre + beat_lines + post + L[b1:]
    # remap references outside the beat list
    nref = 0
    def remap(m):
        nums = re.split(r'(, | and | or |-| to )', m.group(2))
        res = []
        for x in nums:
            if x.isdigit():
                k = int(x)
                if k not in mapping: raise SystemExit(f'E{n:02d}: reference to beat {k} that does not exist')
                res.append(str(mapping[k]))
            else: res.append(x)
        return m.group(1) + ' ' + ''.join(res)
    lo = b0 + 1 + len(pre); hi = lo + len(beat_lines)
    for i in range(len(newL)):
        if lo <= i < hi: continue
        t2 = REF.sub(remap, newL[i])
        if t2 != newL[i]: nref += 1; newL[i] = t2
    # pull section, before '### Bollywood layer'
    j = next(i for i, l in enumerate(newL) if l.startswith('### Bollywood layer'))
    newL = newL[:j] + ['### Pull', ''] + e['pull'] + [''] + newL[j:]
    def add(name, items, bullet=True):
        nonlocal_L = newL
        if not items: return
        k = sec_end(nonlocal_L, name)
        ins = [('- ' + x if bullet and not x.startswith('- ') else x) for x in items]
        nonlocal_L[k:k] = ins
    add('Choices and flags', e['flag']); add('Lines', e['line']); add('Media', e['media']); add('Ending and budget', e['budget'])
    open(p, 'w', encoding='utf-8').write('\n'.join(newL))
    # report: time order
    def tm(t):
        m = re.match(r'(\d\d)\.(\d\d)', t)
        return int(m.group(1)) * 60 + int(m.group(2)) if m else None
    seq = [tm(b[1]) for b in out]; drops = []
    prev = None
    for i, v in enumerate(seq, 1):
        if v is not None and prev is not None and v < prev: drops.append(f'{i}:{out[i-1][1][:5]}')
        if v is not None: prev = v
    print(f'E{n:02d}: beats {len(beats)} -> {len(out)}, changed {len(e["chg"])}, refs remapped on {nref} lines, lines {len(L)} -> {len(newL)}, clock goes back at {drops}')
print('new beats', tot_new, 'problems', problems)
