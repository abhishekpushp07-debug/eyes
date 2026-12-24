"""Check the plan files: sections, line counts, media register, old line refs, names,
the Pull section of each episode, the reveal ledger, the new flags, and the people file.
usage: python3 -I gen/plancheck.py plan script_v1"""
import re, sys, glob, os
plan, script = sys.argv[1], sys.argv[2]
need = ['### What it has to do', '### Pull', '### Bollywood layer', '### Beats', '### Puzzles', '### Choices and flags', '### Media', '### Cut', '### Lines', '### Ending and budget']
pull_labels = ['Hook', 'She believes', 'The turn', 'In the frame', 'Heart', 'Phone or face', 'Rituals', 'Breath', 'Plants', 'Pays', 'Handover']
new_flags = ['SAATH_M', 'SAATH_I', 'SAATH_A', 'SAATH_V', 'DEKHA5', 'PAPA2', 'PAPA7', 'PAPA10', 'POOCHHA10', 'ABHI_FILE', 'ABHI_CHHUPA', 'KAATI', 'HUM_TEEN']
lens = {}
for n in range(1, 16):
    lens[n] = sum(1 for _ in open(os.path.join(script, f'e{n}.txt'), encoding='utf-8'))
tot_v = tot_shot = tot_drawn = 0; vids = []; exs = {}; fails = 0; rows = []; ep_text = {}
add_words = add_dec = 0
for n in range(1, 16):
    p = os.path.join(plan, f'e{n:02d}.md'); s = open(p, encoding='utf-8').read(); L = s.split('\n'); ep_text[n] = s
    nonblank = [x for x in L if x.strip()]
    miss = [h for h in need if h not in s]
    beats = len(re.findall(r'^\d+\. .* · (KEEP|RESKIN|NEW)', s, re.M))
    keep = len(re.findall(r'^\d+\. .* · KEEP', s, re.M)); resk = len(re.findall(r'^\d+\. .* · RESKIN', s, re.M)); new = len(re.findall(r'^\d+\. .* · NEW', s, re.M))
    nums = [int(x) for x in re.findall(r'^(\d+)\. .* · (?:KEEP|RESKIN|NEW)', s, re.M)]
    seq_ok = nums == list(range(1, len(nums) + 1))
    # every "beat N" named outside the list must exist
    refs = [int(x) for m in re.finditer(r'\bbeats? (\d+(?:(?:, | and | or |-| to )\d+)*)', s) for x in re.findall(r'\d+', m.group(1))]
    ref_ok = all(1 <= r <= len(nums) for r in refs)
    # old refs must point inside the old file
    bad = []
    for m in re.finditer(r'\b(?:e(\d+) )?L(\d+)(?:-(\d+))?', s):
        ep = int(m.group(1)) if m.group(1) else None
        hi = int(m.group(3) or m.group(2))
        cands = [ep] if ep else [int(x) for x in re.findall(r'`e(\d+)`', s.split('### What it has to do')[0])]
        if cands and all(hi > lens[c] for c in cands):
            bad.append(m.group(0))
    sec = dr = sh = 0
    for m in re.finditer(r'^- (V\d{4}) \| video \| (\d+) s \| (drawn|shot) \|', s, re.M):
        vids.append((m.group(1), int(m.group(2)), m.group(3))); sec += int(m.group(2))
        if m.group(3) == 'drawn': dr += int(m.group(2))
        else: sh += int(m.group(2))
    for m in re.finditer(r'^- (X\d{2}) \| exhibit \|', s, re.M):
        exs.setdefault(m.group(1), []).append(n)
    end = s.split('### Ending and budget')[1]
    words = re.search(r'about ([\d,]+) words', end); dec = re.search(r'(\d+) decisions', end)
    m = re.search(r'people layer adds about (\d+) words and (\d+|no) decision', end)
    aw = int(m.group(1)) if m else 0; ad = (0 if m.group(2) == 'no' else int(m.group(2))) if m else 0
    add_words += aw; add_dec += ad
    lock = 'Lock screen' in s or 'last screen' in s
    # the Pull section
    pull = s.split('### Pull')[1].split('\n### ')[0] if '### Pull' in s else ''
    pmiss = [k for k in pull_labels if not re.search(r'^- ' + re.escape(k) + r': \S', pull, re.M)]
    rit = re.search(r'^- Rituals: (.*)$', pull, re.M)
    lunch_ok = bool(rit and '14.00' in rit.group(1))
    ok = not miss and not bad and len(L) >= 100 and lock and not pmiss and lunch_ok and seq_ok and ref_ok and bool(m)
    fails += (not ok)
    rows.append((n, len(L), len(nonblank), beats, keep, resk, new, sec, dr, sh, words.group(1) if words else '?', dec.group(1) if dec else '?'))
    print(f"E{n:02d} lines {len(L):3d} beats {beats:2d} keep {keep:2d} reskin {resk:2d} new {new:2d} video {sec:3d}s words {words.group(1) if words else '?':>5}+{aw:<3d} dec {dec.group(1) if dec else '?':>2}+{ad} pull {'ok' if not pmiss else pmiss} lunch {'ok' if lunch_ok else 'NO'} numbering {'ok' if seq_ok else 'NO'} beat-refs {'ok' if ref_ok else 'NO'} {'OK' if ok else 'FAIL ' + str(miss) + str(bad[:3])}")
    tot_v += sec; tot_drawn += dr; tot_shot += sh
ids = [v[0] for v in vids]
dup = sorted({i for i in ids if ids.count(i) > 1})
fails += bool(dup)
print('videos', len(vids), 'seconds', tot_v, 'drawn', tot_drawn, 'shot', tot_shot, 'dup ids', dup)
print('exhibits', {k: v for k, v in sorted(exs.items())})
B = sum(r[3] for r in rows); K = sum(r[4] for r in rows); R = sum(r[5] for r in rows); N = sum(r[6] for r in rows)
print('beats', B, 'keep', K, 'reskin', R, 'new', N, 'kept or reskinned %', round(100 * (K + R) / B, 1))
W = sum(int(r[10].replace(',', '')) for r in rows); D = sum(int(r[11]) for r in rows)
print('plan lines', sum(r[1] for r in rows), 'words/path', W, '+', add_words, '=', W + add_words, 'decisions', D, '+', add_dec, '=', D + add_dec)
print('est MB: video drawn %.1f shot %.1f exhibits %.1f' % (tot_drawn * 0.04, tot_shot * 0.12, len(exs) * 0.6))

# the reveal ledger
pull_file = open(os.path.join(plan, '06_pull.md'), encoding='utf-8').read()
led = pull_file.split('### Reveals, and where each is planted')[1].split('\n### ')[0]
nrev = nplant = 0; lbad = []
for line in led.split('\n'):
    c = [x.strip() for x in line.strip().strip('|').split('|')]
    if len(c) != 3 or not re.fullmatch(r'E\d\d', c[1]): continue
    nrev += 1; paid = int(c[1][1:]); items = [x.strip() for x in c[2].split(';') if x.strip()]
    for it in items:
        m = re.fullmatch(r'E(\d\d): (.+)', it)
        if not m: lbad.append((c[0], it, 'unreadable')); continue
        ep, phrase = int(m.group(1)), m.group(2)
        nplant += 1
        if ep >= paid: lbad.append((c[0], it, 'planted too late'))
        elif phrase.lower() not in ep_text[ep].lower(): lbad.append((c[0], it, 'phrase not in that plan'))
    if len({int(re.match(r'E(\d\d)', it).group(1)) for it in items if re.match(r'E\d\d', it)}) < 1: lbad.append((c[0], '', 'no plant'))
print('reveals', nrev, 'plants', nplant, 'ledger problems', lbad)
fails += bool(lbad) + (nrev < 10)

# the new flags: declared in the court file and in the pull file, and used in an episode
court = open(os.path.join(plan, '03_court_calendar.md'), encoding='utf-8').read()
fbad = [f for f in new_flags if f not in court or f not in pull_file or not any(re.search(r'\b' + f + r'\b', ep_text[n]) for n in ep_text)]
print('new flags', len(new_flags), 'problems', fbad)
fails += bool(fbad)

# the people file
people = open(os.path.join(plan, '05_people.md'), encoding='utf-8').read()
core = ['Adv. Mysa Sahay', 'Abhishek', 'Insp. Vikrant Kadam', 'Ira Deshmukh', 'Maa']
labels = ['Wants', 'Wound', 'Voice', 'The habit', 'It hurts when']
pbad = []
for name in core:
    m = re.search(r'^### ' + re.escape(name) + r'.*?(?=^### )', people, re.M | re.S)
    if not m: pbad.append((name, 'no card')); continue
    for lab in labels:
        if not re.search(r'^- ' + lab + r': \S', m.group(0), re.M): pbad.append((name, lab))
    if len(re.findall(r'^- ["\u201c\[]|^- \d\d\.\d\d|^- (?:To|On|From|When|The first|Episode) ', m.group(0), re.M)) < 3: pbad.append((name, 'fewer than 3 sample lines'))
print('people cards', len(core), 'problems', pbad)
fails += bool(pbad)

allt = ''.join(open(f, encoding='utf-8').read() for f in sorted(glob.glob(os.path.join(plan, '*.md'))))
print('  old names still in the plan:', {w: len(re.findall(re.escape(w), allt)) for w in ['Samar', 'Kamat', 'Meera', 'Daruwala', 'Rhea', 'Maya', 'Lakshya', 'Disha']})
print('FAILS:', fails)
