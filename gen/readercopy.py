"""Player-view copy for cold readers: build notes removed, pictures kept as descriptions,
and (optionally) two names swapped so that a leaked name cannot steer the reader.
usage: readercopy.py <out file> [first episode] [last episode] [--swap]"""
import re, sys, os
HERE = os.path.dirname(os.path.abspath(__file__))
out = sys.argv[1]; a = int(sys.argv[2]) if len(sys.argv) > 2 else 1; b = int(sys.argv[3]) if len(sys.argv) > 3 else 99
swap = '--swap' in sys.argv
KEEP = ('Transcript on tap', 'Spoken, not typed', 'Face to face', 'Everything in this room is said aloud', 'The second phone')
DROP = re.compile(r'game|Episode|rhymes|recognisable|points at|laid beside|nobody points', re.I)
lines = []
n = a
while n <= b and os.path.exists(os.path.join(HERE, '..', 'script', 'e%d.txt' % n)):
    for ln in open(os.path.join(HERE, '..', 'script', 'e%d.txt' % n), encoding='utf-8').read().split('\n'):
        if ln.startswith('# ART:'):
            keep = [s for s in re.split(r'(?<=[.;])\s+', ln[6:].strip()) if not DROP.search(s)]
            if keep: lines.append('[PICTURE: ' + ' '.join(keep) + ']')
        elif ln.startswith('# '):
            if ln[2:].startswith(KEEP): lines.append('[SCREEN NOTE: ' + ln[2:] + ']')
        else:
            lines.append(re.sub(r'\s*\{[A-Z0-9_+\-]+\}', '', ln))
    lines.append(''); n += 1
txt = '\n'.join(lines)
if swap:
    txt = re.sub(r'\bIra\b', 'Neha', txt)
    txt = re.sub(r'\bAnaya\b', 'Ira', txt)
    txt = re.sub(r'\bPhilomena\b', 'Pauline', txt)
    txt = re.sub(r'\bTanvi\b', 'Philomena', txt)
legend = '''HOW TO READ THIS SCRIPT
This is the script of a mobile game played entirely on the phone of Samar Kapoor, a criminal lawyer in Mumbai. You are Samar.
"= EP" starts an episode. "@" opens a chat thread. "HH:MM Name: text" is a message ("ME" is Samar). "*" is something the phone shows or a line of narration.
"+ Pnn | title | text" is a pin: evidence the player saves and can use later. "?" is a decision or puzzle; the lines under it starting "- [ok]", "- [x]" or "- [pin Pnn]" are the options
(ok = accepted, x = wrong, "pin ... ~" = near miss) and the text after "=>" is what happens. "% IF NAME | reason ... % END" is text shown only on some paths, depending on earlier choices.
"K |" is a fill-in notebook page; "!" is the last lock-screen notification of an episode.

'''
open(out, 'w', encoding='utf-8').write(legend + txt)
print(out, 'words', len(txt.split()), 'swap', swap)
