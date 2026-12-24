"""Builds the playable test page of Chapter 1 from chapters/e01/e01.txt. Builders' notes and branch descriptions are cut out. usage, from the root of the branch: python3 gen/chapters/play/build.py chapters/e01/e01.txt gen/chapters/play/template.html out.html"""
import pathlib, re, sys
src = pathlib.Path(sys.argv[1]).read_text(encoding='utf-8').splitlines()
KEEP = re.compile(r'^# (PHONE:|AWAY:|AWAY END$|HINT \d:|SEEN:|REAL TIME:)')
SAY = {'? Thali ke neeche kya likhe?', '? Mysa use kya jawab de?', '? Use kya kahe?', '? Mysa use kya kahe?', '? Papa ko aaj ki line.', '? Kaaran ke khaane mein kya likhe?'}
out = []
for l in src:
    s = l.strip()
    if s == '# HOW: place a call':
        s = '# PRESS'
    elif s.startswith('#') and not KEEP.match(s):
        continue
    if s.startswith('% IF '):
        s = s.split('|')[0].rstrip()
    if s.startswith('- [') and ' => ' in s:
        head, tail = s.split(' => ', 1)
        tail = re.sub(r'Calling · (.+?) · ringing', lambda m: 'Calling ‧ ' + m.group(1) + ' ‧ ringing', tail)
        tail = tail.replace('Screenshot · saved · ', 'Screenshot ‧ saved ‧ ').replace('21.17 · do neele tick', '21.17 ‧ do neele tick')
        tail = re.sub(r'(Draft, deleted at [\d.]+) · ', r'\1 ‧ ', tail)
        s = head + ' => ' + tail
    if s in SAY:
        out.append('# SAY')
    out.append(s)
# the unread things of the chat with Daksh are opened at 21:16, when that chat is opened
a = next(i for i, s in enumerate(out) if s == '@ Daksh R. (client)' and out[i + 1].startswith('# SEEN: 20:40'))
b = next(i for i, s in enumerate(out) if s.startswith('+ P20 |'))
block = out[a + 1:b + 1]
del out[a:b + 1]
c = next(i for i, s in enumerate(out) if s.startswith('* 21:16 · Voice note'))
out[c + 1:c + 1] = block
text = '\n'.join(l for l in out if l)
assert '</script' not in text
tpl = pathlib.Path(sys.argv[2]).read_text(encoding='utf-8')
assert tpl.count('/*SCRIPT*/') == 1
pathlib.Path(sys.argv[3]).write_text(tpl.replace('/*SCRIPT*/', '\n' + text + '\n'), encoding='utf-8')
print('page built:', len(text.splitlines()), 'script lines,', pathlib.Path(sys.argv[3]).stat().st_size, 'bytes')
