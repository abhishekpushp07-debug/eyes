"""Played copy for cold readers: what ONE player sees. Branches are resolved by that player's own
flags, and each decision shows every option but only the outcome of the one taken.
A reader of the full script reads every branch; a player reads one. This copy is for measuring that.
usage: playcopy.py <out file> <first played ep> <last played ep> <last ep in full> <seed> [--swap]
Episodes first..last are played on one path; the episodes after them, up to <last ep in full>,
are added in full (every branch), because a reader has to judge every ending."""
import os, re, sys, random
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from parse import OPT, FLAG
from play import holds

out, a, b, full_to, seed = sys.argv[1], int(sys.argv[2]), int(sys.argv[3]), int(sys.argv[4]), int(sys.argv[5])
swap = '--swap' in sys.argv
rnd = random.Random(seed)
KEEP = ('Transcript on tap', 'Spoken, not typed', 'Face to face', 'Everything in this room is said aloud', 'The second phone')
DROP = re.compile(r'game|Episode|rhymes|recognisable|points at|laid beside|nobody points', re.I)


def src(n):
    return open(os.path.join(HERE, '..', 'script', 'e%d.txt' % n), encoding='utf-8').read().split('\n')


def note(ln, lines):
    """Build notes are dropped; pictures and screen notes are kept, as in readercopy.py."""
    if ln.startswith('# ART:'):
        keep = [s for s in re.split(r'(?<=[.;])\s+', ln[6:].strip()) if not DROP.search(s)]
        if keep: lines.append('[PICTURE: ' + ' '.join(keep) + ']')
    elif ln[2:].startswith(KEEP):
        lines.append('[SCREEN NOTE: ' + ln[2:] + ']')


def right(tag):
    return tag == 'ok' or (tag.startswith('pin ') and len(tag[4:].split()) == 1)


S, lines = set(), []
for n in range(a, b + 1):
    L, on, i = src(n), True, 0
    while i < len(L):
        ln = L[i]; i += 1
        if ln.startswith('% IF'):
            on = holds(ln[4:].split('|')[0], S); continue
        if ln.startswith('% END'):
            on = True; continue
        if ln.startswith('? '):
            opts = []
            while i < len(L) and L[i].startswith('- ['):
                m = OPT.match(L[i]); i += 1
                opts.append((m.group(1), m.group(2).strip(), (m.group(3) or '').strip()))
            if not on: continue
            good = [o for o in opts if right(o[0])]
            puzzle = len(good) < len(opts)
            pick = rnd.choice(good) if (puzzle and good and rnd.random() < 0.75) else rnd.choice(opts)
            S.update(FLAG.findall(pick[2]))
            lines.append(ln)
            for o in opts:
                lines.append(('   (x) ' if o is pick else '   ( ) ') + o[1])
            verdict = '' if not puzzle else (' [right]' if right(pick[0]) else ' [not right]')
            lines.append('   =>' + verdict + ' ' + FLAG.sub('', pick[2]).strip())
            continue
        if not on: continue
        if ln.startswith('# '):
            note(ln, lines); continue
        lines.append(ln)
    lines.append('')
for n in range(b + 1, full_to + 1):
    for ln in src(n):
        if ln.startswith('# '): note(ln, lines)
        else: lines.append(re.sub(r'\s*\{[A-Z0-9_+\-]+\}', '', ln))
    lines.append('')
if '--endings' in sys.argv:              # the played copy ends on one ending; add every ending in full, from the last decision on
    L = src(b); k = next(i for i, l in enumerate(L) if l.startswith("# Nine o'clock"))
    lines.append('PART THREE. THE LAST MINUTE OF THE LAST EPISODE AGAIN, AS FULL SCRIPT: EVERY CHOICE AND ALL EIGHT ENDINGS.')
    lines.append('("% IF NAME | reason ... % END" is shown only on some paths; options start "- [ok]"; the text after "=>" is what happens.)')
    for ln in L[k:]:
        if ln.startswith('# '): note(ln, lines)
        else: lines.append(re.sub(r'\s*\{[A-Z0-9_+\-]+\}', '', ln))
txt = '\n'.join(lines)
if swap:
    txt = re.sub(r'\bIra\b', 'Neha', txt)
    txt = re.sub(r'\bAnaya\b', 'Ira', txt)
    txt = re.sub(r'\bPhilomena\b', 'Pauline', txt)
    txt = re.sub(r'\bTanvi\b', 'Philomena', txt)
legend = '''HOW TO READ THIS SCRIPT
This is the script of a mobile game played entirely on the phone of Samar Kapoor, a criminal lawyer in Mumbai. You are Samar.
"= EP" starts an episode. "@" opens a chat thread. "HH:MM Name: text" is a message ("ME" is Samar). "*" is something the phone shows or a line of narration.
"+ Pnn | title | text" is a pin: evidence the player saves and can use later. "K |" is a fill-in notebook page; "!" is the last lock-screen notification of an episode.
PART ONE (Episodes %d to %d) is ONE PLAYER'S PLAY-THROUGH. "?" is a decision or puzzle; under it are all the options the player saw; "(x)" marks the one this player took,
and the line after "=>" is what happened. Text that belongs to other choices is not shown, exactly as in the game.
PART TWO (Episodes %d to %d) is the FULL SCRIPT, with every path. There the options under "?" start "- [ok]", "- [x]" or "- [pin Pnn]" (ok = accepted, x = wrong),
the text after "=>" is what happens, and "%% IF NAME | reason ... %% END" is text shown only on some paths, depending on earlier choices.

''' % (a, b, b + 1, full_to)
if b >= full_to:                         # everything is played: there is no full-script part two
    legend = legend.split('PART TWO')[0] + 'PART THREE, at the very end, repeats the last minute of the last episode as FULL SCRIPT, with every choice and all eight endings.\n\n'
open(out, 'w', encoding='utf-8').write(legend + txt)
print(out, 'words', len(txt.split()), 'seed', seed, 'swap', swap, 'flags', len(S))
print('last episode:', ' '.join(sorted(f for f in S if f.endswith('15') or f in ('END1','END2','END4','END6','END7','MAA_G'))))
print(' '.join(sorted(f for f in S if re.match(r'(LIKHA|BACHA|GAYA)\d*$|(RAAZ|BHAVE|SAAL|DARWAZA)12$|SACH1$|Q_NAU10$', f))))
