"""Free-response solve test. The script is cut just after each chosen question, with that question's
options removed, so a solver has to produce the answer from what is on the phone. The next file opens
with the options and outcomes the game actually has."""
import re
from pathlib import Path
SRC, OUT = Path('script'), Path('solve')
TARGETS = [
 "? GHADI · Read the group's own info again.",
 "? COMPARE · The stage at 16.02 and at 19.31.",
 "? TALAASH · Meera wants a reason.",
 "? TALAASH · What on this phone can read a message you never sent?",
 "? Are they right? Read rule two again.",
 "? GHADI · The page was made at 22.19.",
 "? TALAASH · So who was at Cooper",
 "? GHADI · This is every entry the camera made.",
 "? JIRAH · Which ground do you go for first, and with what?",
 "? JIRAH · Ground 2 rests on Ira's word alone",
 "? She is right. What turns a sent time into a taken time?",
 "? Who, or what, is the third?",
 "? TALAASH · A typist who sat outside a court.",
 '? Swipe on "I left before the music"',
]
lines = []
for n in (1, 2, 3):
    for ln in (SRC / f'e{n}.txt').read_text(encoding='utf-8').splitlines():
        if ln.startswith('# ART:'):
            body = re.sub(r'(Nothing in the game[^.]*\.|It rhymes[^.;]*[.;]|nobody in the game[^.]*\.)', '', ln[6:]).strip()
            lines.append('[IMAGE: ' + body + ']')
        elif ln.startswith('# '):
            continue
        else:
            lines.append(ln)
OUT.mkdir(exist_ok=True)
for f in OUT.glob('S*.txt'): f.unlink()
files, cur, k, i = [], [], 0, 0
pending = None
while i < len(lines):
    ln = lines[i]
    if k < len(TARGETS) and ln.startswith(TARGETS[k]):
        cur.append(ln)
        cur.append('')
        cur.append(f'>>> QUESTION {k+1}. Answer the prompt above in your own words, using only what has been on this phone so far. Commit to your answer before you open the next file.')
        files.append(cur); cur = []
        j = i + 1; opts = []
        while j < len(lines) and lines[j].startswith('- ['):
            opts.append(lines[j]); j += 1
        cur.append(f'[THE GAME\'S OWN OPTIONS AND OUTCOMES FOR QUESTION {k+1}:]'); cur += opts; cur.append('[END OF ANSWER]'); cur.append('')
        k += 1; i = j; continue
    if ln.startswith('K | Teen jagah, teen samay'):
        blanked = [re.sub(r'\[[^\]]+\]', '[____]', x) for x in lines[i:i+3]]
        cur += blanked + ['', f'>>> QUESTION {len(TARGETS)+1}. Fill every blank on this notebook page from what has been on this phone. "nahi pata" is allowed where nothing on the phone answers it. Commit before you open the next file.']
        files.append(cur); cur = [f'[THE GAME\'S OWN ANSWERS FOR QUESTION {len(TARGETS)+1}:]'] + lines[i:i+3] + ['[END OF ANSWER]', '']
        i += 3; continue
    cur.append(ln); i += 1
files.append(cur)
assert k == len(TARGETS), k
for n, f in enumerate(files, 1):
    (OUT / f'S{n:02d}.txt').write_text('\n'.join(f), encoding='utf-8')
print(len(files), 'files;', [len(' '.join(f).split()) for f in files])
