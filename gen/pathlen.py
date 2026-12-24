"""Words one player actually reads on one path: branch text only where the condition holds,
and for each decision the prompt plus the one option taken (the first right one)."""
import re, sys
def holds(cond, S):
    return all((nm in S) == (sg != '-') for sg, nm in re.findall(r'([+\-]?)([A-Z0-9_]+)', cond))
def path_words(path, S):
    n, on, took = 0, True, False
    for ln in open(path, encoding='utf-8'):
        s = ln.rstrip('\n')
        if not s or s.startswith('#'): continue
        if s.startswith('% IF '): on = holds(s[5:].split('|')[0].strip(), S); continue
        if s.startswith('% END'): on = True; continue
        if not on: continue
        if s.startswith('? '): took = False; n += len(s.split()); continue
        if s.startswith('- ['):
            if took or s.startswith('- [x') or ' ~]' in s or ' x]' in s: continue
            took = True
            for f in re.findall(r'\{([A-Z0-9_]+)\}', s): S.add(f)
            n += len(re.sub(r'\{[A-Z0-9_]+\}', '', s).split()); continue
        n += len(s.split())
    return n
for label, S in (('best path', set()), ):
    S = set(S)
    print(label, [path_words('script/e%d.txt' % i, S) for i in range(1, 1 + len(__import__('glob').glob('script/e*.txt')))], 'flags', len(S))
