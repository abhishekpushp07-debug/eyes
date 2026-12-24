"""Check the fourth story book in plan_v4/.
usage: python3 -I gen/bookcheck.py plan_v4
It reads the ten files, and fails on anything that does not add up:
episode skeletons, phones, weekdays, scenes, the clue list against the
episodes, every truth against its clues, who was where on three nights,
the court's limits, the suspects, the envelopes, the decisions that
travel, the last hour and its endings."""
import re, sys, os, datetime
d = sys.argv[1]
def rd(n): return open(os.path.join(d, n), encoding='utf-8').read()
fails = []
def bad(*a): fails.append(a)
F = {k: rd(v) for k, v in dict(story='00_story.md', people='01_people_love.md', sus='02_suspense.md', ep='03_episodes.md',
     under='04_underneath.md', how='05_how_it_was_done.md', court='06_court.md', fair='07_suspects_fair_play.md',
     wins='08_wins_choices.md', last='09_last_hour.md').items()}

def section(text, head):
    """text under a heading line that starts with `head` (## or ###), up to the next heading of the same or higher level"""
    m = re.search(r'^(#{2,3}) ' + re.escape(head) + r'[^\n]*\n', text, re.M)
    if not m: bad('no section', head); return ''
    lvl = len(m.group(1)); rest = text[m.end():]
    n = re.search(r'^#{2,%d} ' % lvl, rest, re.M)
    return rest[:n.start()] if n else rest
def rows(text):
    out = []
    for l in text.split('\n'):
        if not l.startswith('|') or re.match(r'^\|\s*-', l): continue
        out.append([c.strip() for c in l.strip().strip('|').split('|')])
    return out[1:] if out else []          # drop the header row
def tables(text):
    """every table in the text, as a list of row lists (header dropped)"""
    out, cur = [], []
    for l in text.split('\n') + ['']:
        if l.startswith('|'):
            cur.append(l)
        elif cur:
            out.append(rows('\n'.join(cur))); cur = []
    return out
def epnums(s): return [int(x) for x in re.findall(r'(?<![\d.])(\d{1,2})(?![\d.])', s)]

# ---------- 1. episodes
labels = ['When', 'Phones', 'Kind', 'Hook', 'They believe', 'The turn', 'The player knows', 'In the frame', 'Love', 'Danger',
          'Play', 'Won for good', 'Clues', 'From the earlier plan', 'Lock']
blocks = {}
for m in re.finditer(r'^## Episode (\d+) · (.+?)\n(.*?)(?=^## Episode |\Z)', F['ep'], re.M | re.S):
    blocks[int(m.group(1))] = (m.group(2), m.group(3))
if sorted(blocks) != list(range(1, 16)): bad('episodes', sorted(blocks))
holds = {'Mysa': 0, 'Abhishek': 0, 'Vikrant': 0, 'Ira': 0}
wd = ['Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday', 'Sunday']
mon = {'February': 2, 'March': 3}
ndates = 0; epclues = {}; epphones = {}
def field(body, k):
    m = re.search(r'^- ' + re.escape(k) + r': (.*)$', body, re.M)
    return m.group(1) if m else ''
for n, (title, body) in sorted(blocks.items()):
    got = re.findall(r'^- ([^:\n]+?): \S', body, re.M)
    if got != labels: bad(n, 'labels', [k for k in labels if k not in got], [k for k in got if k not in labels])
    ph = field(body, 'Phones'); epphones[n] = ph
    for k in holds:
        if k in ph: holds[k] += 1
    when = field(body, 'When'); months = re.findall(r'(February|March)', when)
    for m in re.finditer(r'(Monday|Tuesday|Wednesday|Thursday|Friday|Saturday|Sunday) (\d+)(?: (February|March))?', when):
        month = m.group(3) or (months[0] if len(set(months)) == 1 else None)
        if not month: continue
        ndates += 1
        real = wd[datetime.date(2028, mon[month], int(m.group(2))).weekday()]
        if real != m.group(1): bad(n, 'weekday', m.group(0), 'is a', real)
    for s in re.findall(r'Scene (\d+)', body):
        if not re.search(r'^### ' + s + r' · ', F['people'], re.M): bad(n, 'scene not written', s)
    epclues[n] = re.findall(r'\bC(\d\d)\b', field(body, 'Clues'))
print('episodes', len(blocks), 'each with', len(labels), 'parts | phone held in episodes:', holds, '| weekdays checked against 2028:', ndates)
if min(holds['Mysa'], holds['Abhishek'], holds['Vikrant']) < 8 or holds['Ira'] != 1: bad('phones', holds)

# ---------- 2. clues and truths
hold = section(F['fair'], 'What the player holds')
tb = tables(hold)
truths = [r for r in tb[0] if re.fullmatch(r'T\d\d', r[0])] if len(tb) > 0 else []
clues = [r for r in tb[1] if re.fullmatch(r'C\d\d', r[0])] if len(tb) > 1 else []
cl = {}
for r in clues:
    if len(r) != 4 or not re.fullmatch(r'E\d\d', r[1]) or not r[3]: bad('clue row', r); continue
    if r[0] in cl: bad('clue twice', r[0])
    cl[r[0]] = (int(r[1][1:]), r[2], r[3])
if sorted(cl) != ['C%02d' % i for i in range(1, len(cl) + 1)]: bad('clue numbers not continuous')
for c, (e, phone, what) in cl.items():
    if c[1:] not in epclues.get(e, []): bad('clue not in its episode', c, e)
    if phone not in holds: bad('clue phone', c, phone)
    elif phone not in epphones.get(e, ''): bad('clue on a phone not held in that episode', c, e, phone)
for n, lst in epclues.items():
    for c in lst:
        if 'C' + c not in cl: bad('episode lists an unknown clue', n, c)
        elif cl['C' + c][0] != n: bad('episode lists a clue of another episode', n, c)
    if len(lst) != len(set(lst)): bad('episode lists a clue twice', n)
used = set(); early = 0
for r in truths:
    if len(r) != 4 or not re.fullmatch(r'E\d\d', r[2]): bad('truth row', r); continue
    paid = int(r[2][1:]); cs = [x.strip() for x in r[3].split(',')]
    if len(cs) < 3: bad('truth with under three clues', r[0])
    eps = set()
    for c in cs:
        if c not in cl: bad('truth names an unknown clue', r[0], c); continue
        used.add(c); eps.add(cl[c][0])
        if cl[c][0] >= paid: bad('clue not before the reveal', r[0], c, cl[c][0], paid)
    if len(eps) < 2 and paid >= 3: bad('truth with clues in one episode only', r[0])
    if eps and paid - min(eps) >= 2: early += 1
if [r[0] for r in truths] != ['T%02d' % i for i in range(1, len(truths) + 1)]: bad('truth numbers')
print('truths', len(truths), '| clues', len(cl), '| clues used by a truth', len(used), '| truths with a clue two or more episodes early', early)
if len(truths) < 20 or len(cl) < 80: bad('ledger too small', len(truths), len(cl))

# ---------- 3. who was where
def tmin(s, day0=0):
    m = re.fullmatch(r'(?:(\d+) (February|March), )?(\d\d)\.(\d\d)', s.strip())
    if not m: return None
    day = day0
    if m.group(1): day = int(m.group(1)) + (0 if m.group(2) == 'February' else 29)
    return day * 1440 + int(m.group(3)) * 60 + int(m.group(4))
nights = {'22 February': 'Daksh Raizada', '28 and 29 February': 'Lata Pawar', '3 and 4 March': 'Narmada Salunke'}
nint = nstep = 0
for night, who in nights.items():
    wt = rows(section(F['how'], 'Who was where: ' + night))
    iv = []
    for r in wt:
        a, b = tmin(r[0]), tmin(r[1])
        if a is None or b is None or b < a: bad('interval', night, r); continue
        iv.append((a, b, r[2], r[3])); nint += 1
    for i in range(len(iv)):
        for j in range(i + 1, len(iv)):
            x, y = iv[i], iv[j]
            if x[2] == y[2] and x[3] != y[3] and x[0] <= y[1] and y[0] <= x[1]: bad('in two places at once', night, x, y)
    sec = section(F['how'], who)
    tt = tables(sec)
    if not tt: bad('no minute-by-minute table', who); continue
    for r in tt[0]:
        t = tmin(r[0]); nstep += 1
        if t is None: bad('step time', who, r[0]); continue
        if not any(a <= t <= b and p == r[1] and pl == r[2] for a, b, p, pl in iv): bad('step outside whereabouts', who, r[:3])
print('nights checked', len(nights), '| intervals', nint, '| steps placed', nstep)
need = {'Daksh Raizada': ['What the police believed', 'Why they were wrong', 'How it is solved', 'What the player wins', 'What the player cannot win', 'On replay'],
        'Narmada Salunke': ['How she died when both ways had been stopped', 'How the junior came through a police door', 'Why ten centimetres made the detective a suspect',
                            'The small mistake', 'Why he does not defend himself', 'How it is solved', 'What the player wins', 'What the player cannot win', 'On replay'],
        'Kunal Sethi': ['The place', 'The thing', 'How it is solved', 'What the player wins'],
        'Lata Pawar': ['The place', 'The thing', 'What the police believed', 'What the player wins'],
        'Mysa Sahay · 9 March': ['The place', 'The thing', 'The hand that gives', 'What can be made safe', 'What cannot']}
for who, keys in need.items():
    sec = section(F['how'], who)
    for k in keys:
        if not re.search(r'^- ' + re.escape(k), sec, re.M): bad('date block lacks', who, k)

# ---------- 4. the court
lim = rows(section(F['court'], 'Nine limits'))
if [r[0] for r in lim] != [str(i) for i in range(1, 10)]: bad('limits', [r[0] for r in lim])
for r in lim:
    shown, usedin = epnums(r[2]), epnums(r[3])
    if not shown or not usedin or min(usedin) < shown[0]: bad('limit used before it is shown', r[0], shown, usedin)
six = rows(section(F['court'], 'Six people, and what each can do'))
beat = rows(section(F['court'], 'Twelve times they beat it by thinking'))
if len(six) != 6: bad('court people', len(six))
if len(beat) != 12: bad('beats', len(beat))
print('court: people', len(six), '| limits', len(lim), '| times beaten', len(beat))

# ---------- 5. suspects and envelopes
five = rows(section(F['fair'], 'Five at one table'))
if len(five) != 5 or sum(1 for r in five if r[3] == 'Left') != 2: bad('five at the table', len(five))
ft = tables(section(F['fair'], 'The frame, person by person'))
frame = ft[0] if ft else []
if len(frame) < 7 or any(len(r) != 7 or not all(r) for r in frame): bad('frame rows', len(frame))
env = rows(section(F['fair'], 'Three sealed envelopes'))
if len(env) != 3: bad('envelopes', len(env))
for r in env:
    a = epnums(r[1]); b = epnums(r[3].replace('21.01 on 9 March', '15'))
    if not a or not b or b[0] <= a[0]: bad('envelope opened before it is sealed', r[0])
inv = rows(section(F['fair'], 'The investigation, episode by episode'))
if [r[0] for r in inv] != [str(i) for i in range(1, 16)]: bad('investigation rows')
rules = re.findall(r'^\d+\. ', section(F['fair'], 'Ten rules of fair play'), re.M)
if len(rules) != 10: bad('fair play rules', len(rules))
print('suspects in the frame', len(frame), '| at the table', len(five), '| envelopes', len(env), '| investigation rows', len(inv))

# ---------- 6. wins and decisions
saved = rows(section(F['wins'], 'Who can be saved, and who cannot'))
dec = rows(section(F['wins'], 'Decisions that travel'))
for r in dec:
    e = epnums(r[0]); felt = epnums(r[4])
    if not e or not felt or min(felt) < e[0]: bad('decision felt before it is made', r[:3])
    if not re.search(r'[A-Z]{3}', r[3]): bad('decision with no flag', r[:3])
if len(saved) < 12 or len(dec) < 30: bad('wins tables', len(saved), len(dec))
print('who can be saved', len(saved), '| decisions that travel', len(dec), '| with a later episode among them:', sum(1 for r in dec if max(epnums(r[4])) > epnums(r[0])[0]))

# ---------- 7. the last hour
ready = rows(section(F['last'], 'What stands ready for nine o\'clock'))
hour = rows(section(F['last'], 'The hour, on three phones'))
t = [tmin(r[0]) for r in hour]
if None in t or t != sorted(t): bad('hour not in order')
for r in hour:
    if r[1].replace("'s", '') not in holds: bad('hour phone', r[1])
secs = re.findall(r'^- (\d\d)\.(\d\d)\.(\d\d)\.', section(F['last'], '20.57 to 21.01, second by second'), re.M)
if secs != sorted(secs) or len(secs) < 8: bad('seconds not in order', secs)
six_q = re.findall(r'^\d+\. ', section(F['last'], 'Six questions, answered'), re.M)
ends = rows(section(F['last'], 'The eight endings of the case'))
heart = rows(section(F['last'], 'The three endings of the heart'))
ans = rows(section(F['last'], 'Everything answered'))
winlose = rows(section(F['last'], 'On what the court wins or loses'))
fate = rows(section(F['last'], 'What becomes of everybody'))
if len(ready) != 10: bad('ready', len(ready))
if len(six_q) != 6: bad('six questions', len(six_q))
if [r[0] for r in ends] != [str(i) for i in range(1, 9)] or any(len(r) != 7 or not all(r) for r in ends): bad('endings')
if [r[0] for r in heart] != ['Saath', 'Udhaar', 'Akeli']: bad('heart', [r[0] for r in heart])
if len(ans) < 20 or len(winlose) != 7 or len(fate) < 12: bad('last-hour tables', len(ans), len(winlose), len(fate))
for r in ans:
    if not epnums(r[2]): bad('answer with no episode', r[0])
print('ready at nine', len(ready), '| rows of the hour', len(hour), '| seconds', len(secs), '| endings', len(ends), '+', len(heart), '| questions answered', len(ans))

# ---------- 8. people, story, suspense, underneath
majors = ['Adv. Mysa Sahay', 'Abhishek', 'Insp. Vikrant Kadam', 'Ira Deshmukh']
for name in majors:
    m = re.search(r'^### ' + re.escape(name) + r'.*?(?=^### )', F['people'], re.M | re.S)
    if not m: bad('no card', name); continue
    r5 = [l for l in m.group(0).split('\n') if l.startswith('|') and not l.startswith('| ---') and not l.startswith('| Movement')]
    if len(r5) != 5: bad('movements', name, len(r5))
steps = [int(x) for x in re.findall(r'^\| (\d+) \|', section(F['people'], 'The love story, in fifteen steps'), re.M)]
if steps != list(range(1, 16)): bad('love steps', steps)
scenes = [int(x) for x in re.findall(r'^### (\d+) · ', F['people'], re.M)]
if scenes != list(range(1, len(scenes) + 1)) or len(scenes) < 13: bad('scenes', scenes)
films = rows(section(F['story'], "What the author's eleven films gave this game"))
m = re.search(r'^## (\S+) times the player is wrong', F['story'], re.M)
word = {'Eighteen': 18, 'Twenty-four': 24, 'Twenty-six': 26}
rev = rows(section(F['story'], m.group(1) + ' times the player is wrong')) if m else []
if len(films) != 11: bad('films', len(films))
if not m or len(rev) != word.get(m.group(1)): bad('reversals', len(rev))
only = re.findall(r'^\d+\. ', section(F['story'], 'Five things only this game does'), re.M)
if len(only) != 5: bad('only this game', len(only))
dang = [r[0] for r in rows(section(F['sus'], 'The danger comes closer in every episode'))]
lock = [r[0] for r in rows(section(F['sus'], 'Every lock, and the question it leaves'))]
if dang != [str(i) for i in range(1, 16)] or lock != dang: bad('danger or lock rows', dang, lock)
flags = rows(section(F['under'], 'New flags'))
print('majors', len(majors), '| love steps', len(steps), '| scenes', len(scenes), '| films', len(films), '| reversals', len(rev), '| locks', len(lock), '| flag rows', len(flags))

# ---------- 9. things that must agree across the files
allt = '\n'.join(F.values())
for phrase, must in [('Neither can be made safe.', 0), ('22.50 to 22.57', 0)]:
    if allt.count(phrase) != must: bad('stale phrase', phrase, allt.count(phrase))
for k in ('story', 'ep', 'last'):
    if '20.59' not in F[k]: bad('20.59 missing in', k)
if '9 March, 20.57' not in field(blocks[1][1], 'Hook'): bad('cold open is not 20.57')
if 'Vakeel sahab, jis din tum kisi gawah ka naam poochhogi, us din main court aaunga.' not in F['ep']: bad('his line is not in the episodes')
for f in ('DIYA', 'LAMP15B', 'GOLI15B'):
    pass
words = {k: len(v.split()) for k, v in F.items()}
print('words:', words, '| total', sum(words.values()))
print('problems:', fails)
print('FAILS:', len(fails))
