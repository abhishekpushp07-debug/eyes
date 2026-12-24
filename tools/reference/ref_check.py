import os
"""Mechanical checks on the script. Prints PASS/FAIL lines and a small stats table."""
import re, sys, os
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import ref_parse as _rp
_rp.SCRIPT = sys.argv[1]
from ref_parse import load, words
SCRIPT = sys.argv[1]

eps, bad = load()
fails = 0


def check(name, ok, detail=''):
    global fails
    fails += 0 if ok else 1
    print(('PASS ' if ok else 'FAIL ') + name + ((' :: ' + detail) if detail else ''))


def mins(t, prev):
    h, m = map(int, t.split(':'))
    v = h * 60 + m
    while v < prev - 600:          # past midnight in the finale
        v += 1440
    return v


check('no unparsed lines', not bad, str(bad[:3]))
check('episodes numbered from 1 with no gap', [e['n'] for e in eps] == list(range(1, len(eps) + 1)))

defined = {}                         # pin id -> (episode, position)
uses = {}                            # pin id -> [(episode, result)]
flags_set, flags_used = set(), set()
rows = []
for e in eps:
    it = e['items']
    rwp = [c for c in it if c['t'] == 'choice' and (any(o['kind'] == 'pin' for o in c['options'])
           or c['prompt'].startswith(('JIRAH', 'TALAASH')))]
    khata = [x for x in it if x['t'] == 'khata']
    main = [x for x in it if not x.get('branch')]
    check(f"EP{e['n']} has a hook line", len(e['logline'].split()) >= 8)
    check(f"EP{e['n']} has 2+ reply-with-proof moments", len(rwp) >= 2, f'{len(rwp)}')
    check(f"EP{e['n']} has a Khata page", len(khata) >= 1 or e['n'] == 2)   # 23 Feb is two episodes; its page is in EP3
    check(f"EP{e['n']} ends on a lock-screen notification", it[-1]['t'] == 'notif')
    check(f"EP{e['n']} has the judge's 06:00 message",
          any(x['t'] == 'msg' and x['who'] == 'Judge Sahab' and x['time'] == '06:00' for x in it)
          or e['n'] == 3)
    # every reply-with-proof gives the player a way to be wrong
    solo = [c['prompt'][:40] for c in rwp
            if len(c['options']) < 2 and c['options'] and c['options'][0]['outcome']]
    check(f"EP{e['n']} every proof moment has 2+ options", not solo, str(solo))
    # pins exist before they are needed
    late = []
    for pos, x in enumerate(it):
        if x['t'] == 'pin':
            check(f"pin {x['id']} defined once", x['id'] not in defined)
            defined[x['id']] = (e['n'], pos)
        if x['t'] == 'choice':
            for o in x['options']:
                flags_set.update(o['flags'])
                refs = list(o['pins']) + re.findall(r'\bP\d\d\b', o['outcome'] + ' ' + o['label'])
                for p in refs:
                    if p not in defined:
                        late.append(p)
                for p in o['pins']:
                    uses.setdefault(p, []).append((e['n'], o['result']))
        if x['t'] == 'branch':
            flags_used.update(re.split(r'[+\-]', x['name']))
    check(f"EP{e['n']} every pin is on the phone before it is needed", not late, str(late))
    # clock runs forward inside the day (archive threads and branches excluded)
    prev, back = 0, []
    for x in main:
        if x['t'] == 'msg' and ':' in x['time'] and 'ARCHIVE' not in (x['thread'] or ''):
            if e['n'] == 1 and x['who'] == 'Judge Sahab':
                continue
            v = mins(x['time'], prev)
            if v < prev:
                back.append(f"{x['time']} {x['who']} (line {x['line']})")
            prev = max(prev, v)
    check(f"EP{e['n']} clock runs forward", not back, str(back[:4]))
    rows.append((e['n'], e['title'], words(e), sum(x['t'] == 'msg' for x in it),
                 sum(x['t'] == 'pin' for x in it), len(rwp),
                 sum(x['t'] == 'choice' for x in it) - len(rwp)))

unused = sorted(p for p in defined if not any(r == 'right' for _, r in uses.get(p, [])))
print('INFO pins never the right answer anywhere:', unused)
check('every branch flag is set by some choice', flags_used <= flags_set | {''},
      str(flags_used - flags_set))

# Ledger: every clue the season map relies on must be in the episode the map says it is in
raw = {e['n']: open(os.path.join(SCRIPT, 'e%d.txt' % e['n']), encoding='utf-8').read() for e in eps}
ledger = [(1, "Ira's cloth tote stands on top of the crate", 'the tote'), (1, 'Dono ko apni tareekh se teen din pehle', 'hours, not three days'),
          (1, '— P', 'she signs with P'), (2, 'Paragraph numbers with a bracket', 'the bracket'),
          (3, 'Aap hamesha jali chhod jaate hain', 'the light'), (3, 'the waste-paper basket is full', 'the basket'),
          (4, 'batti to roz madam hi bujhati hain', 'a madam switches off his light'), (4, 'samay lagbhag 21.15', 'the minute is in the FIR'),
          (4, '29/2 Wadhwa N.H.', "the leap day is booked in the hospital's name"), (4, '13.05 Zarine madam OUT', "Zarine's lunch hour"),
          (4, 'Use laane wale ko kuch pata nahi hai', 'the carrier does not know'), (5, '1) Your Founder', 'the bracket returns'),
          (5, 'Datta bhai ne banaya tha', 'who built the sign'), (5, 'written by hand in blue ink', 'the only handwriting'),
          (5, 'Teesri qataar', 'row three'), (6, 'A. Sawant', 'the ticket'), (6, "B/o Sunanda K.", 'the child'),
          (6, 'initialled in ink: "— P"', 'the receipt'), (6, 'tablet ki strip', 'who supplies the tablet'),
          (1, 'Raju peda ki tray', 'the boy goes into the tent'), (2, "the caterer's boy takes a covered tray in", 'the boy in the camera log'), (4, 'Raju Gupta', 'the bottle is solved, falsely'), (4, 'Yahan Di ka kaam baaki hai', 'she refuses leave and stays'), (4, 'aapko pata tha ki yeh jhooth hai', 'she asks him the one question'), (4, 'upar ki qataar, baayen se daayen', 'her habit with the crate'),
          (6, 'Sits at the back. Ignore.', 'the uncle'), (6, "puts it into Mrs D'Mello's hand", 'her handwriting is kept'), (2, 'takes one from the top row, left end', 'her habit with the crate, early'), (4, 'Faisle mein wahi minute hai', 'the leak from the hospital is his'), (4, 'jhoothi gawahi ki saza, agar gawah khud bata de', "the search on a junior's phone"), (4, 'aur kuch nahi kiya', 'the court read it at 20.39'), (6, 'tester', 'the man who followed the nurse'), (6, '29 February 2016 ko chali gayi', 'the day the dancer died'),
          (4, 'Anjali Ashok Sawant', 'the name on paper'), (4, 'Jo intezaam bachav paksh dhoondh le', 'the defence is allowed to work'),
          (4, '13.10 Ganpat OUT, dak', 'the office boy and the post'), (5, 'Tumne maara', 'the verb'), (6, 'court mein wahi aapka expert bana', 'the doctor at Karjat'),
          (4, 'Di use naam se jaanti thi', 'Ira speaks for the boy'), (5, "Rhea D'Mello woh thi jo", 'the first line'),
          (6, 'reads four lines for Rhea', 'Ira reads in church')]
for n, s, label in ledger:
    if n in raw:
        check(f'EP{n} carries the clue: {label}', s in raw[n])
import re as _re
for n in (4, 5, 6):
    if n in raw:
        vis = [l for l in raw[n].split('\n') if not l.startswith('# ')]
        own = [l for l in vis if _re.match(r'\d\d:\d\d Ira:', l)]
        named = [l for l in vis if _re.search(r'\bIra\b', l)]
        check(f'EP{n} keeps Ira in sight', len(named) >= 1, str(len(named)))
        court = [l for l in vis if ('~Khata:' in l or '••001:' in l) and _re.search(r'\bIra\b|Deshmukh', l)]
        check(f'EP{n}: the court never names Ira', len(court) == 0, str(len(court)))
        tools = [l for l in vis if l.startswith('? ') and _re.search(r'COMPARE|GHADI|TALAASH|JIRAH', l) and _re.search(r'\bIra\b|Deshmukh', l)]
        check(f'EP{n}: Ira is not the subject of a puzzle', len(tools) == 0, str(len(tools)))
        case = [l for l in own if _re.search(r'police|Kamat|Kale|bottle|adalat|tareekh|lab |camera|Kunal|Sethi', l, _re.I)]
        check(f'EP{n}: Ira never asks about the case', len(case) == 0, str(len(case)))
        check(f'EP{n}: she is not written out', 'Nashik pahunch' not in raw[n] and 'your two juniors' not in raw[n] and 'ja rahi hoon' not in ' '.join(own))
for e in eps:
    if e['n'] != 2:
        check(f"EP{e['n']} shows the 21.00 tablet reminder", 'Reminder · "Tablet"' in raw[e['n']])
tools = sum(1 for e in eps for x in e['items'] if x['t'] == 'choice' and
            any(k in x['prompt'] for k in ('COMPARE', 'GHADI', 'TALAASH', 'JIRAH')))
check('COMPARE, GHADI, TALAASH and JIRAH are used 3+ times an episode on average', tools >= 3 * len(eps), str(tools))
cards = sum(x['t'] == 'event' and x['text'].startswith('Jay ka niyam') for e in eps for x in e['items'])
check('rule cards shown so far match the season map', cards == {3: 3, 6: 7}.get(len(eps), cards), str(cards))

print()
print('EP  title                 words  msgs pins proof other-choices')
for r in rows:
    print(f'{r[0]:<3} {r[1]:<21} {r[2]:>5} {r[3]:>5} {r[4]:>4} {r[5]:>5} {r[6]:>6}')
print(f"ALL {'':<21} {sum(r[2] for r in rows):>5} {sum(r[3] for r in rows):>5} "
      f"{sum(r[4] for r in rows):>4} {sum(r[5] for r in rows):>5} {sum(r[6] for r in rows):>6}")
print('\nFAILS:', fails)
