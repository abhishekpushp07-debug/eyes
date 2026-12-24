"""Check the three-phone story book in plan_v3/.
usage: python3 -I gen/storycheck.py plan_v3"""
import re, sys, os, datetime
d = sys.argv[1]
def rd(n): return open(os.path.join(d, n), encoding='utf-8').read()
fails = []
ep = rd('03_episodes.md'); story = rd('00_story.md'); people = rd('01_people_love.md'); sus = rd('02_suspense.md'); under = rd('04_underneath.md')
labels = ['When', 'Phones', 'Kind', 'Hook', 'They believe', 'The turn', 'The player knows', 'Love', 'Danger', 'Play', 'From the earlier plan', 'Lock']
blocks = {}
for m in re.finditer(r'^## Episode (\d+) · (.+?)\n(.*?)(?=^## Episode |\Z)', ep, re.M | re.S):
    blocks[int(m.group(1))] = (m.group(2), m.group(3))
if sorted(blocks) != list(range(1, 16)): fails.append(('episodes', sorted(blocks)))
holds = {'Mysa': 0, 'Abhishek': 0, 'Vikrant': 0, 'Ira': 0}
wd = ['Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday', 'Sunday']
mon = {'February': 2, 'March': 3}
ndates = 0
for n, (title, body) in sorted(blocks.items()):
    miss = [k for k in labels if not re.search(r'^- ' + re.escape(k) + r': \S', body, re.M)]
    if miss: fails.append((n, 'missing', miss))
    ph = re.search(r'^- Phones: (.*)$', body, re.M).group(1)
    for k in holds:
        if k in ph: holds[k] += 1
    when = re.search(r'^- When: (.*)$', body, re.M).group(1)
    # "Tuesday 22 February", "Friday 3 and Saturday 4 March", "Monday 28 and Tuesday 29 February"
    months = re.findall(r'(February|March)', when)
    for m in re.finditer(r'(Monday|Tuesday|Wednesday|Thursday|Friday|Saturday|Sunday) (\d+)(?: (February|March))?', when):
        month = m.group(3) or (months[0] if len(set(months)) == 1 else None)
        if not month: continue
        ndates += 1
        real = wd[datetime.date(2028, mon[month], int(m.group(2))).weekday()]
        if real != m.group(1): fails.append((n, 'weekday', m.group(0), 'is a', real))
    for s in re.findall(r'Scene (\d+)', body):
        if not re.search(r'^### ' + s + r' · ', people, re.M): fails.append((n, 'scene not written', s))
print('episodes', len(blocks), '| phone held in episodes:', holds, '| dates checked against the 2028 calendar:', ndates)
if min(holds['Mysa'], holds['Abhishek'], holds['Vikrant']) < 8 or holds['Ira'] != 1: fails.append(('phones', holds))
# ledger
led = sus.split('### Reveals, and where each is planted')[1].split('\n### ')[0]
nrev = nplant = 0
for line in led.split('\n'):
    c = [x.strip() for x in line.strip().strip('|').split('|')]
    if len(c) != 3 or not re.fullmatch(r'E\d\d', c[1]): continue
    nrev += 1; paid = int(c[1][1:])
    for it in [x.strip() for x in c[2].split(';') if x.strip()]:
        m = re.fullmatch(r'E(\d\d): (.+)', it)
        if not m: fails.append(('ledger', c[0], it)); continue
        e, phrase = int(m.group(1)), m.group(2); nplant += 1
        if e >= paid: fails.append(('planted too late', c[0], it))
        elif phrase.lower() not in blocks[e][1].lower(): fails.append(('phrase not in episode', c[0], it))
print('reveals', nrev, 'plants', nplant)
# people
majors = ['Adv. Mysa Sahay', 'Abhishek', 'Insp. Vikrant Kadam', 'Ira Deshmukh']
for name in majors:
    m = re.search(r'^### ' + re.escape(name) + r'.*?(?=^### )', people, re.M | re.S)
    if not m: fails.append(('no card', name)); continue
    rows = [l for l in m.group(0).split('\n') if l.startswith('|') and not l.startswith('| ---') and not l.startswith('| Movement')]
    if len(rows) != 5: fails.append(('movements', name, len(rows)))
    for lab in ['Wants', 'Wound']:
        if not re.search(r'^- ' + lab + r': \S', m.group(0), re.M): fails.append((name, lab))
love = people.split('## The love story, in fifteen steps')[1].split('\n## ')[0]
steps = [int(x) for x in re.findall(r'^\| (\d+) \|', love, re.M)]
if steps != list(range(1, 16)): fails.append(('love steps', steps))
scenes = [int(x) for x in re.findall(r'^### (\d+) · ', people, re.M)]
if scenes != list(range(1, len(scenes) + 1)) or len(scenes) < 13: fails.append(('scenes', scenes))
nlines = len(re.findall(r'^- .*"', people.split('## The scenes, written')[1].split('\n## ')[0], re.M))
print('majors', len(majors), '| love steps', len(steps), '| scenes written', len(scenes), 'with', nlines, 'spoken or typed lines')
# story
films = [l for l in story.split('## What the author\'s eleven films gave this game')[1].split('\n## ')[0].split('\n') if l.startswith('|') and not l.startswith('| ---') and not l.startswith('| Film')]
rev = [l for l in story.split('## Eighteen times the player is wrong')[1].split('\n## ')[0].split('\n') if re.match(r'^\| \d+ \|', l)]
if len(films) != 11: fails.append(('films', len(films)))
if len(rev) != 18: fails.append(('reversals', len(rev)))
dang = [int(x) for x in re.findall(r'^\| (\d+) \|', sus.split('### The danger comes closer in every episode')[1].split('\n### ')[0], re.M)]
if dang != list(range(1, 16)): fails.append(('danger rows', dang))
flags = re.findall(r'^\| ([A-Z_0-9, or]+?) \|', under.split('### New flags')[1].split('\n### ')[0], re.M)
print('films', len(films), '| reversals', len(rev), '| danger rows', len(dang), '| flag rows', len(flags))
words = sum(len(rd(f).split()) for f in ('00_story.md', '01_people_love.md', '02_suspense.md', '03_episodes.md', '04_underneath.md'))
print('words in the story book:', words)
print('problems:', fails)
print('FAILS:', len(fails))
