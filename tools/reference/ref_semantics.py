"""Reference semantics for the Studio script DSL, run on the real Tareekh scripts.
Usage: python3 -I ref_semantics.py <script dir> <out dir>
Writes goldens + prints measured stats. The rules here are the spec the Kotlin compiler must match."""
import sys, re, json, os, collections
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import ref_parse as rp
src, out = sys.argv[1], sys.argv[2]
rp.SCRIPT = src
os.makedirs(out, exist_ok=True)
eps, bad = rp.load()
assert not bad, bad[:3]

# ---------- 1. authoritative parse goldens (owner's own parser) ----------
for e in eps:
    json.dump(e, open(f"{out}/e{e['n']}.items.json", 'w', encoding='utf-8'), ensure_ascii=False, indent=0, sort_keys=True)

# ---------- 2. event grammar ----------
TIME = re.compile(r'^(\d{1,2}:\d{2}) · (.*)$')
LEDGER, RECORDER = 'Khata', 'Recorder'           # title vocabulary (title.toml)
EXT_APPS = ['Office IT', 'Instagram']            # title vocabulary
CARD = re.compile(r'^Jay ka niyam (\d+) · "(.+)"$')   # title vocabulary
G = [
 ('typing.start',  r'^(?P<who>.+) is typing…$|^(?P<me>You) are typing…$'),
 ('typing.stop',   r'^typing stopped$'),
 ('presence.seen', r'^(?P<who>.+) · last seen (?P<when>.+)$'),
 ('presence.online', r'^(?P<who>.+) · online$'),
 ('group.created', r'^(?P<who>.+) created this group · (?P<members>.+)$'),
 ('group.joined',  r"^(?P<who>.+) joined using this group's invite link$"),
 ('group.added',   r'^(?P<actor>[^.,!?:"]+?) added (?P<target>[^.,!?:"]+)$'),
 ('group.removed', r'^(?P<actor>[^.,!?:"]+?) removed (?P<target>[^.,!?:"]+)$'),
 ('group.left',    r'^(?P<who>[^·]+) left$'),
 ('msg.deleted',   r'^This message was deleted$'),
 ('msg.private',   r'^(?P<who>.+) sent you a private message$'),
 ('msg.media',     r'^(?:(?P<thread>[^·]+) · )?(?P<who>[^·]+) sent a (?P<kind>photo|document)(?: · (?P<desc>.+))?$'),
 ('msg.delayed',   r'^(?P<n>\d+) message · typed (?P<typed>[\d.]+) · sent now, (?P<why>.+)$'),
 ('call.missed',   r'^Missed voice call · (?P<who>.+) · (?P<at>[\d.]+)$|^(?P<n>\d+) missed voice calls · (?P<who2>.+)$'),
 ('call.dialing',  r'^Calling · (?P<who>.+) · ringing$'),
 ('call.ended',    r'^(?P<label>[\w ]*call) ended · (?P<who>[^·]+) · (?P<dur>\d+ min \d+ sec)(?: · (?P<note>.+))?$'),
 ('reminder',      r'^Reminder · "(?P<label>.+)"$'),
 ('draft.deleted', r'^Draft, deleted at (?P<at>[\d.]+) · "(?P<text>.+)"$'),
 ('ride.shared',   r'^(?P<who>[^.,!?:"]+) shared a ride with you: "(?P<status>.+)"\.?$'),
 ('ride.update',   r'^Ride shared by (?P<who>.+) · "(?P<status>.+)"$'),
 ('ledger.open',   r'^%s · your day page$' % LEDGER),
 ('ledger.synced', r'^%s synced · (?P<acct>.+)$' % LEDGER),
 ('perm.request',  r'^(?P<app>.+) wants permission · (?P<perms>.+)$'),
 ('recorder.on',   r'^%s · on(?: · (?P<note>.+))?$' % RECORDER),
 ('recorder.off',  r'^%s · stopped · (?P<dur>.+)$' % RECORDER),
 ('app.notice',    r'^(?P<app>%s) · (?P<text>.+)$' % '|'.join(map(re.escape, EXT_APPS))),
 ('banners',       r'^Banners over whatever you have open: (?P<list>.+)$'),
 ('email',         r'^From (?P<from>\S+@\S+), (?P<date>[^·]+) · "(?P<body>.+)"$'),
 ('location',      r'^You are at (?P<place>[^·]+)(?: · (?P<rest>.+))?$'),
]
G = [(k, re.compile(p)) for k, p in G]

def classify_event(text):
    t, body = None, text
    m = TIME.match(text)
    if m: t, body = m.group(1), m.group(2)
    if CARD.match(body): return t, 'card', body
    for k, rx in G:
        if rx.match(body): return t, k, body
    return t, 'narration', body

# ---------- 3. beats: split on ' · ' outside double quotes ----------
def split_beats(s):
    outb, cur, q, i = [], '', False, 0
    while i < len(s):
        if s[i] == '"': q = not q
        if not q and s.startswith(' · ', i):
            outb.append(cur); cur = ''; i += 3; continue
        cur += s[i]; i += 1
    outb.append(cur)
    return [b.strip() for b in outb if b.strip()]

# Beat grammar (DSL 7.6). ALIAS = any speaker alias of the cast, or "You". In order:
#  1. ALIAS: "text" [tail]   -> say / say.me (+ narration tail)   tail must not contain a quote
#  2. "text" [tail]          -> say.cont (same speaker as the previous say of this outcome) (+ narration tail)
#  3. lead ALIAS: "text"     -> narration(lead) + say            lead ends a sentence, has no quote
#  4. <...later...>: "text"  -> say.led (delayed message from the previous speaker)
#  5. beat-level system line -> sys      (typing, presence, ride.shared only)
#  6. anything else          -> narration (inline quotes stay inside)
# If the ALIAS of form 1 or 3 may not speak in the current context -> narration.foreign (whole beat).
BEAT_SYS = ('typing.start', 'typing.stop', 'presence.seen', 'presence.online', 'ride.shared', 'ride.update', 'msg.deleted')
def make_beats(known):
    alias = '|'.join(sorted(map(re.escape, known | {'You'}), key=len, reverse=True))
    F1 = re.compile(r'^(?P<who>%s): "(?P<text>[^"]*)"(?P<tail> [^"]+)?$' % alias)
    F2 = re.compile(r'^"(?P<text>[^"]*)"(?P<tail> [^"]+)?$')
    F3 = re.compile(r'^(?P<lead>[^"]+[.!?…]) (?P<who>%s): "(?P<text>[^"]*)"$' % alias)
    F4 = re.compile(r'^(?P<lead>[^":]*\blater\b[^":]*): "(?P<text>[^"]*)"$')
    def classify(b, can_speak):
        m = F1.match(b)
        if m:
            who = m.group('who')
            if who != 'You' and who not in can_speak: return [('narration.foreign', b)]
            out = [('say.me' if who == 'You' else 'say', '%s: "%s"' % (who, m.group('text')))]
            return out + ([('narration', m.group('tail').strip())] if m.group('tail') else [])
        m = F2.match(b)
        if m: return [('say.cont', '"%s"' % m.group('text'))] + ([('narration', m.group('tail').strip())] if m.group('tail') else [])
        m = F3.match(b)
        if m:
            who = m.group('who')
            if who != 'You' and who not in can_speak: return [('narration.foreign', b)]
            return [('narration', m.group('lead')), ('say.me' if who == 'You' else 'say', '%s: "%s"' % (who, m.group('text')))]
        if F4.match(b): return [('say.led', b)]
        if classify_event(b)[1] in BEAT_SYS: return [('sys', b)]
        return [('narration', b)]
    return classify

# ---------- 4. choice inference ----------
TOOLS = ('GHADI', 'COMPARE', 'TALAASH', 'JIRAH')
HIN = set('hai hain ka ki ke ko se mein main nahi kya aur tum aap yeh woh mat hoon tha thi the karo hi bhi par ek kuch ho to na jo kal aaj abhi mujhe maine tumhe usne apna meri mera kaun kahan kab kyun bas wahi wahin theek haan ji'.split())
ENG = set('the is it to of and a his her you with not no at in on for that this was who whose what open ask say leave nothing she he they them their your i my an as by or from one own out'.split())
def looks_said(label):
    w = re.findall(r"[a-z']+", label.lower())
    return sum(x in HIN for x in w) > sum(x in ENG for x in w)

REPLY_PROMPTS = {'Reply', 'Answer.'}            # title vocabulary
QSEG = re.compile(r': "([^"]+)"')
def say_mode(label, present):
    """none | label | quoted  (DSL 7.7c)"""
    if QSEG.search(label): return 'quoted'
    if present == 'reply' or (present == 'card:thread' and looks_said(label)): return 'label'
    return 'none'
def infer(choice, thread, used_flags):
    p = choice['prompt']; opts = choice['options']
    tool = next((t for t in TOOLS if p.startswith(t + ' · ')), None)
    kinds = {o['kind'] for o in opts}
    in_thread = not (thread is None or thread in ('Files', LEDGER))
    if 'pin' in kinds: present = 'proof'
    elif tool: present = 'tool:' + tool
    elif not in_thread: present = 'card'
    elif p in REPLY_PROMPTS or all(looks_said(o['label']) or QSEG.search(o['label']) for o in opts): present = 'reply'
    else: present = 'card:thread'
    nonwrong_flag = any(o['result'] != 'wrong' and [f for f in o['flags'] if f not in ('M+', 'M-')] for o in opts)
    all_ok = all(o['result'] != 'wrong' for o in opts)
    if present == 'proof':
        resolve = 'commit' if any(o['result'] != 'right' and [f for f in o['flags'] if f not in ('M+', 'M-')] for o in opts) else 'patience'
    else: resolve = 'commit' if (all_ok or nonwrong_flag) else 'retry'
    says = [say_mode(o['label'], present) if present in ('reply', 'card:thread') else 'none' for o in opts]
    return present.split(':thread')[0] if present == 'card:thread' else present, resolve, says

speakers = set()
for e in eps:
    for it in e['items']:
        if it['t'] == 'msg': speakers.add(it['who'])
speakers |= {'Meera', 'Jay', 'Ira', 'Advait', 'Zarine', 'Tanvi', 'Rhea', 'Datta', 'Anaya', 'Hotel Events', 'Philomena', 'Office IT'}

known = set(speakers) - {'ME'}
members = collections.defaultdict(set)
for e in eps:
    for it in e['items']:
        if it['t'] == 'msg' and it['who'] != 'ME' and it['thread']: members[it['thread']].add(it['who'])
foreign_rows = []
classify_beat = make_beats(known)
ev = collections.Counter(); beatk = collections.Counter(); pres = collections.Counter(); reso = collections.Counter()
ev_rows, beat_rows, ch_rows, led = [], [], [], []
sayc = collections.Counter()
n_out = n_quoted_sep = 0
used = set()
for e in eps:
    for it in e['items']:
        if it['t'] == 'branch': used.update(re.split(r'[+\-]', it['name']))
for e in eps:
    ctx = None
    for it in e['items']:
        if it['t'] == 'thread': ctx = it['name']
        if it['t'] in ('event',):
            t, k, body = classify_event(it['text'])
            if k == 'ledger.open': ctx = LEDGER
            ev[k] += 1; ev_rows.append((e['n'], it['line'], t or '', k, body))
            if k == 'narration':
                for b in split_beats(body): beatk['narr.event.beat'] += 1
        if it['t'] == 'choice':
            present, resolve, says = infer(it, ctx, used)
            pres[present] += 1; reso[resolve] += 1
            for sm in says: sayc[sm] += 1
            ch_rows.append((e['n'], it['line'], ctx or '', present, resolve, len(it['options']), '/'.join(says), it['prompt'][:70]))
            for o in it['options']:
                if not o['outcome']: continue
                n_out += 1
                naive = [x for x in o['outcome'].split(' · ') if x]
                beats = split_beats(o['outcome'])
                if len(naive) != len(beats): n_quoted_sep += 1
                thr = ctx or ''
                can = set(known) if thr.startswith('GROUP') else set(members.get(thr, ()))
                for b in beats:
                    for k, part in classify_beat(b, can):
                        beatk[k] += 1
                        beat_rows.append((e['n'], it['line'], k, part))
                        if k in ('say.led',): led.append(part[:60])
                        if k in ('narration.foreign',): foreign_rows.append((e['n'], it['line'], k, part[:110]))

def tsv(name, rows, head):
    with open(f'{out}/{name}', 'w', encoding='utf-8') as f:
        f.write('\t'.join(head) + '\n')
        for r in rows: f.write('\t'.join(str(x).replace('\t', ' ') for x in r) + '\n')
tsv('events.tsv', ev_rows, ['ep', 'line', 'time', 'kind', 'body'])
tsv('beats.tsv', beat_rows, ['ep', 'line', 'kind', 'beat'])
tsv('choices.tsv', ch_rows, ['ep', 'line', 'context', 'present', 'resolve', 'options', 'say', 'prompt'])
tot = sum(ev.values())
print('EVENTS total', tot, 'typed', tot - ev['narration'], 'narration', ev['narration'])
print(' ', sorted(ev.items(), key=lambda x: -x[1]))
print('OUTCOMES', n_out, 'with " · " inside quotes (naive split would break):', n_quoted_sep)
print('BEATS', dict(beatk))
print('say.led samples', led[:8])
tsv('beats-review.tsv', foreign_rows, ['ep','line','kind','beat'])
print('REVIEW beats (foreign/scene):', len(foreign_rows))
for r in foreign_rows[:14]: print('   ', r)
print('PRESENT', dict(pres)); print('RESOLVE', dict(reso)); print('SAY', dict(sayc))

# ---------- 5. stats table (owner's check.py numbers) ----------
rows = []
for e in eps:
    it = e['items']
    rwp = [c for c in it if c['t'] == 'choice' and (any(o['kind'] == 'pin' for o in c['options']) or c['prompt'].startswith(('JIRAH', 'TALAASH')))]
    rows.append((e['n'], e['title'], rp.words(e), sum(x['t'] == 'msg' for x in it), sum(x['t'] == 'pin' for x in it), len(rwp), sum(x['t'] == 'choice' for x in it) - len(rwp)))
tsv('stats.tsv', rows, ['ep', 'title', 'words', 'messages', 'pins', 'proof', 'other_choices'])

# ---------- 6. media tags ----------
MEDIA = re.compile(r'\[((?:\d+ )?(?:photo|photos|screenshot|screenshots|scan|scans|video loop[^\]]*|location pin)|voice note, \d+\.\d\d|forwarded(?:: [^\]]+)?)\]')
med = []
for e in eps:
    for it in e['items']:
        if it['t'] == 'msg':
            for m in MEDIA.finditer(it['text']):
                tag = m.group(1)
                kind = 'voice' if tag.startswith('voice') else 'forward.bundle' if tag.startswith('forwarded:') else 'forward.label' if tag == 'forwarded' else 'photo' if 'photo' in tag else tag.split()[-1]
                med.append((e['n'], it['line'], it['who'], kind, tag))
tsv('media.tsv', med, ['ep', 'line', 'who', 'kind', 'tag'])
print('MEDIA', collections.Counter(k for *_, k, _ in med))

# ---------- 7. art notes -> nearest preceding media message or pin (within 3 non-note items) ----------
art = []
for e in eps:
    items = e['items']
    for i, it in enumerate(items):
        if it['t'] == 'note' and it['text'].startswith('ART:'):
            tgt, seen = None, 0
            for j in range(i - 1, -1, -1):
                x = items[j]
                if x['t'] == 'note': continue
                seen += 1
                if x['t'] == 'pin': tgt = ('pin', x['id'], x['line']); break
                if x['t'] == 'msg' and MEDIA.search(x['text']): tgt = ('msg', x['who'], x['line']); break
                if seen >= 3: break
            art.append((e['n'], it['line'], *(tgt or ('UNBOUND', '', ''))))
tsv('art.tsv', art, ['ep', 'note_line', 'target_kind', 'target', 'target_line'])
print('ART notes', len(art), collections.Counter(a[2] for a in art))

# ---------- 8. voice notes paired with transcript (next msg, same speaker+time, fully quoted) ----------
vp = []
for e in eps:
    items = [x for x in e['items'] if x['t'] == 'msg']
    for i, it in enumerate(items):
        if '[voice note' in it['text']:
            nx = items[i + 1] if i + 1 < len(items) else None
            ok = bool(nx and nx['who'] == it['who'] and nx['time'] == it['time'] and nx['text'].startswith('"') and nx['text'].rstrip().endswith('"'))
            vp.append((e['n'], it['line'], it['who'], 'paired' if ok else 'NO TRANSCRIPT'))
print('VOICE', vp)

# ---------- 9. small fixtures ----------
ex = sorted({it['name'] for e in eps for it in e['items'] if it['t'] == 'branch'})
open(f'{out}/exprs.txt', 'w', encoding='utf-8').write('\n'.join(ex) + '\n')
real = [o['outcome'] for e in eps for it in e['items'] if it['t'] == 'choice' for o in it['options'] if o['outcome'] and len([x for x in o['outcome'].split(' · ') if x]) != len(split_beats(o['outcome']))]
cases = real + ['one', 'a · b', 'a · b · c', 'He says: "x · y" · then leaves', '"only · quoted"', 'tail · ', ' · head', 'a ·b', 'A: "one" · B: "two"', 'unbalanced "quote · here']
with open(f'{out}/split-cases.jsonl', 'w', encoding='utf-8') as f:
    for c in cases: f.write(json.dumps({'in': c, 'out': split_beats(c)}, ensure_ascii=False) + '\n')
print('exprs', len(ex), 'split cases', len(cases), 'of which real', len(real))
import hashlib, glob
with open(f'{out}/SHA256SUMS', 'w') as f:
    for p in sorted(glob.glob(src + '/e*.txt')):
        f.write(hashlib.sha256(open(p, 'rb').read()).hexdigest() + '  ' + os.path.basename(p) + '\n')

# ---------- 10. measured summary for the book ----------
summary = {'episodes': len(eps), 'messages': sum(x['t']=='msg' for e in eps for x in e['items']), 'events': tot, 'events_typed': tot-ev['narration'], 'events_narration': ev['narration'],
 'event_kinds_seen': len([k for k in ev if k!='narration']), 'pins': sum(x['t']=='pin' for e in eps for x in e['items']), 'choices': sum(x['t']=='choice' for e in eps for x in e['items']), 'options': n_out,
 'ledger_lines': sum(x['t']=='khata' for e in eps for x in e['items']), 'notifs': sum(x['t']=='notif' for e in eps for x in e['items']), 'branches': sum(x['t']=='branch' for e in eps for x in e['items']),
 'notes': sum(x['t']=='note' for e in eps for x in e['items']), 'beats': dict(beatk), 'present': dict(pres), 'resolve': dict(reso), 'say': dict(sayc), 'event_kinds': dict(ev)}
json.dump(summary, open(f'{out}/measured.json','w'), indent=1)
print('SUMMARY', json.dumps({k:v for k,v in summary.items() if k not in ('event_kinds',)}))
