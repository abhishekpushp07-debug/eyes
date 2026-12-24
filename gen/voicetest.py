"""Blind voice test. Take what Jay and Meera say in the later episodes (their own messages and their
quoted lines inside decision outcomes), strip names, mask forms of address and tum/aap, shuffle.
usage: voicetest.py <script dir> <out dir> <episode numbers...>   (episode 1 is always the reference)"""
import re, random, sys, json
from pathlib import Path
src, out, eps = Path(sys.argv[1]), Path(sys.argv[2]), sys.argv[3:]
PRON = r"tum|tumne|tumhe|tumhara|tumhari|tumhare|tumse|aap|aapne|aapko|aapka|aapki|aapke|aapse"
MASK = re.compile(r"\b(dikra|Mr\. Kapoor|Kapoor|Samar|Inspector|Kamat|Jay|Meera|Kiara|" + PRON + r")\b", re.I)
lines = {'Jay': [], 'Meera': []}
for n in eps:
    for ln in (src / f'e{n}.txt').read_text(encoding='utf-8').splitlines():
        m = re.match(r'^\d\d:\d\d (Jay|Meera): (.+)$', ln)
        if m: lines[m.group(1)].append(m.group(2))
        elif ln.startswith('- ['):
            for who, txt in re.findall(r'(Jay|Meera): "([^"]+)"', ln): lines[who].append(txt)
lines = {k: [MASK.sub('___', t) for t in v if len(t.split()) >= 6] for k, v in lines.items()}
rnd = random.Random(11)
n = min(10, len(lines['Jay']), len(lines['Meera']))
pick = [('Jay', t) for t in rnd.sample(lines['Jay'], n)] + [('Meera', t) for t in rnd.sample(lines['Meera'], n)]
rnd.shuffle(pick)
out.mkdir(parents=True, exist_ok=True)
(out / 'lines.txt').write_text('\n'.join(f'{i+1}. {t}' for i, (_, t) in enumerate(pick)), encoding='utf-8')
(out / 'key.json').write_text(json.dumps([w for w, _ in pick]))
ref = '\n'.join(l for l in (src / 'e1.txt').read_text(encoding='utf-8').splitlines() if not l.startswith('# '))
(out / 'e1_player.txt').write_text(re.sub(r"\b(" + PRON + r")\b", '___', ref, flags=re.I), encoding='utf-8')
print(out.name, {k: len(v) for k, v in lines.items()}, 'picked', 2 * n)
