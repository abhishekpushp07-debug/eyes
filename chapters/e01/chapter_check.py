"""Checks chapters/e01/e01.txt: the app's own reader, the planner's rules of form (WRITER.md, edition 6),
the book's fixed lines, what must wait for later chapters, and a rough length of one road.
usage: python3 chapters/e01/chapter_check.py chapters/e01/e01.txt [/tmp/ref_parse.py]
"""
import importlib.util
import re
import sys

path = sys.argv[1]
ref = sys.argv[2] if len(sys.argv) > 2 else "/tmp/ref_parse.py"
raw = open(path, encoding="utf-8").read().splitlines()
faults, notes = [], []

# 1. the app's own reader
spec = importlib.util.spec_from_file_location("ref_parse", ref)
rp = importlib.util.module_from_spec(spec)
spec.loader.exec_module(rp)
ep, bad = rp.parse_file(path)
faults += [f"line {ln}: the app's reader does not understand: {s[:60]}" for _, ln, s in bad]
items = ep["items"]

MSG = re.compile(r"^(\d{1,2}:\d{2}) (.+?): (.*)$")
OLD = re.compile(r"^\d{1,2} [A-Z][a-z]{2} \d{4} (.+?): (.*)$")
EVT = re.compile(r"^\* (\d{1,2}:\d{2}) · ")


def mins(t):
    h, m = t.split(":")
    return int(h) * 60 + int(m)


# 2. phones, the clock, AWAY blocks
phone, last, away, away_last, in_branch = None, -1, None, -1, False
stretches = []
for n, s in enumerate(raw, 1):
    s = s.strip()
    if s.startswith("# PHONE:"):
        m = re.match(r"# PHONE: (\w+), from (\d\d:\d\d)", s)
        if not m:
            faults.append(f"line {n}: # PHONE: line not in the planner's form")
            continue
        phone, last = m.group(1), mins(m.group(2)) - 1
        stretches.append((phone, m.group(2), n))
        continue
    if s.startswith("# AWAY:"):
        m = re.match(r"# AWAY: (\d\d:\d\d) to (\d\d:\d\d)$", s)
        if not m:
            faults.append(f"line {n}: # AWAY: line not in the planner's form")
            continue
        away, away_last = (mins(m.group(1)), mins(m.group(2))), -1
        continue
    if s == "# AWAY END":
        if away is None:
            faults.append(f"line {n}: # AWAY END without # AWAY:")
        away = None
        continue
    if s.startswith("% IF"):
        in_branch = True
    if s.startswith("% END"):
        in_branch = False
    m = MSG.match(s) or EVT.match(s)
    if not m or s.startswith("#"):
        continue
    t = mins(m.group(1))
    if away:
        if not (away[0] <= t <= away[1]):
            faults.append(f"line {n}: {m.group(1)} is outside its AWAY window")
        if t < away_last:
            faults.append(f"line {n}: time goes back inside an AWAY block")
        away_last = t
    else:
        if t < last:
            faults.append(f"line {n}: time goes back on {phone}'s phone ({m.group(1)})")
        if not in_branch:
            last = max(last, t)
if [p for p, _, _ in stretches] != ["Mysa", "Abhishek", "Vikrant", "Mysa", "Vikrant"]:
    faults.append(f"phones are not in the book's order: {[p for p, _, _ in stretches]}")

# 3. rules of form
for n, s in enumerate(raw, 1):
    s = s.strip()
    if s.startswith("#") and not s.startswith("# "):
        faults.append(f"line {n}: a note must begin with '# '")
    if "[voice note" in s and MSG.match(s):
        who, t = MSG.match(s).group(2), MSG.match(s).group(1)
        nxt = raw[n].strip() if n < len(raw) else ""
        mm = MSG.match(nxt)
        if not (mm and mm.group(2) == who and mm.group(1) == t and re.fullmatch(r'"[^"]+"', mm.group(3))):
            faults.append(f"line {n}: a voice note needs its words on the next line, same speaker, same time, all in quotes")
    if s.startswith("? "):
        j = n  # options must follow directly
        if j >= len(raw) or not raw[j].strip().startswith("- ["):
            faults.append(f"line {n}: something stands between a question and its answers")
    if s.startswith("- [") and " => " in s:
        out = s.split(" => ", 1)[1].strip()
        if out.startswith('"'):
            faults.append(f"line {n}: an answer begins with a quoted line and no speaker (the planner's rule 1)")
# hints: every question that has a wrong answer or a pin brings two hints
for i, it in enumerate(items):
    if it["t"] != "choice":
        continue
    hard = any(o["result"] != "right" or o["kind"] == "pin" for o in it["options"])
    before, j = [], i - 1
    while j >= 0 and items[j]["t"] == "note":
        before.append(items[j]["text"])
        j -= 1
    h = [b for b in before if b.startswith("HINT ")]
    if hard and len(h) != 2:
        faults.append(f"line {it['line']}: a question with a wrong answer or a pin needs HINT 1 and HINT 2 before it")
# the planner's rule 2: after a call, or a line spoken face to face, the chat is named again
ENDED = re.compile(r"^(?:\d{1,2}:\d{2} · )?Voice call ended · (.+?) · \d+ min \d\d sec(?: · .+)?$")
OPENED = re.compile(r"^(?:\d{1,2}:\d{2} · )?(?:Calling · (.+?) · ringing|Incoming voice call · (.+))$")
FACE = re.compile(r"^(?:\d{1,2}:\d{2} · )?[A-Z][A-Za-z .]{1,24}: \"")
left_chat = False
for it in items:
    if it["t"] == "event" and (ENDED.match(it["text"]) or FACE.match(it["text"])):
        left_chat = True
    elif it["t"] == "thread":
        left_chat = False
    elif it["t"] == "msg" and left_chat and not re.match(r"^\d{1,2} [A-Z]", it["time"]):
        faults.append(f"line {it['line']}: a message after a call or a face-to-face line, and the chat is not named again")
        left_chat = False

# edition 6: how a call is written
for n, s in enumerate(raw, 1):
    s = s.strip()
    if re.match(r"^\* (?:\d{1,2}:\d{2} · )?Call · ", s):
        faults.append(f"line {n}: the old line for the end of a call; the app's own is '* Voice call ended · Name · N min N sec'")
    if "call ended" in s and s.startswith("* ") and not ENDED.match(s[2:]):
        faults.append(f"line {n}: the end of a call is not in the app's form (N min NN sec)")
    if s == "# HOW: place a call":
        nxt = raw[n].strip() if n < len(raw) else ""
        if not re.match(r"^\* \d{1,2}:\d{2} · Calling · .+ · ringing$", nxt):
            faults.append(f"line {n}: '# HOW: place a call' must stand directly before its '* HH:MM · Calling · Name · ringing' line")
    if s.startswith("# FUSE:"):
        nxt = raw[n].strip() if n < len(raw) else ""
        if not nxt.startswith("# IF NO ANSWER:"):
            faults.append(f"line {n}: # FUSE: without # IF NO ANSWER:")
# every picture, film and voice note carries its id on a # MEDIA: line directly above (other notes may stand between)
MEDIA_TAG = re.compile(r"\[(?:photo|\d+ photos|screenshot|scan|video, [\d.]+|voice note, [\d.]+)\]")
for n, s in enumerate(raw, 1):
    s = s.strip()
    if not (MSG.match(s) or OLD.match(s)) or not MEDIA_TAG.search(s):
        continue
    k, above = n - 2, []
    while k >= 0 and raw[k].strip().startswith("#"):
        above.append(raw[k].strip())
        k -= 1
    if not any(re.match(r"# MEDIA: [A-Z]\d{4}$", x) for x in above):
        faults.append(f"line {n}: a picture, film or voice note without its # MEDIA: id")
call, opened_by = None, None
for it in items:
    if it["t"] == "event":
        m = OPENED.match(it["text"])
        if m:
            opened_by = m.group(1) or m.group(2)
        m = ENDED.match(it["text"])
        if m and call is not None:
            if m.group(1) != call:
                faults.append(f"line {it['line']}: the call with {call} is ended under another name ({m.group(1)})")
            call = None
    elif it["t"] == "thread":
        if call is not None:
            faults.append(f"line {it['line']}: the call with {call} never ends (no '* Voice call ended · ...' before the next chat)")
            call = None
        if it["name"].startswith("CALL · "):
            call = it["name"][7:]
            if opened_by != call:
                faults.append(f"line {it['line']}: the call chat with {call} is not opened by a Calling or Incoming voice call line of the same name")
            opened_by = None
    elif it["t"] == "branch_end" and call is not None:
        faults.append(f"line {it['line']}: the call with {call} is still open where its branch ends")
        call = None

# edition 6 and the app's rules for answers: at least two answers, each with an outcome, and no quoted piece without a speaker
def beats(out):
    res, cur, q, i = [], "", False, 0
    while i < len(out):
        if out[i] == '"':
            q = not q
        if not q and out.startswith(" · ", i):
            res.append(cur.strip())
            cur, i = "", i + 3
            continue
        cur += out[i]
        i += 1
    res.append(cur.strip())
    return [b for b in res if b]


SPEAKS = re.compile(r'^(~?[A-Z][A-Za-z .]{0,24}): "')
for it in items:
    if it["t"] != "choice":
        continue
    if len(it["options"]) < 2:
        faults.append(f"line {it['line']}: a question with fewer than two answers is no choice (edition 6, Q15)")
    for o in it["options"]:
        if not o["outcome"]:
            notes.append(f"line {it['line']}: an answer stands without an outcome (asked of the planner as Q18)")
        speaker = None
        for b in beats(o["outcome"]):
            m = SPEAKS.match(b)
            if m:
                speaker = m.group(1)
            elif b.startswith('"') and speaker is None:
                faults.append(f"line {it['line']}: in the answer '{o['label'][:30]}' a quoted piece stands with no speaker before it")
for n, s in enumerate(raw, 1):
    if s.strip().startswith("- [") and n < len(raw) and raw[n].strip().startswith("# ") and n + 1 < len(raw) and raw[n + 1].strip().startswith("- ["):
        faults.append(f"line {n + 1}: a note stands between the answers of a question")
# SAME ids stand exactly twice, with the same words and the same time
same = {}
for n, s in enumerate(raw, 1):
    m = re.match(r"# SAME: (M\d{4})$", s.strip())
    if m:
        k = n
        while raw[k].strip().startswith("#"):
            k += 1
        mm = MSG.match(raw[k].strip())
        same.setdefault(m.group(1), []).append((mm.group(1), mm.group(3)) if mm else None)
for k, v in same.items():
    if len(v) != 2 or v[0] != v[1]:
        faults.append(f"# SAME: {k} does not stand twice with the same time and words: {v}")

# 4. flags and pins
set_at, used = {}, {}
for it in items:
    if it["t"] == "choice":
        for o in it["options"]:
            for f in o["flags"]:
                set_at.setdefault(f, it["line"])
    if it["t"] == "branch":
        for f in re.findall(r"[A-Z][A-Z0-9_]*", it["name"]):
            used.setdefault(f, it["line"])
            if f not in set_at or set_at[f] > it["line"]:
                faults.append(f"line {it['line']}: flag {f} is asked for before any answer sets it")
TRAVEL = {"RIG", "WENT", "BLESSED"}
faults += [f"flag {f} is set (line {n}) and never used, and it is not one of the three that travel" for f, n in set_at.items() if f not in used and f not in TRAVEL]
faults += [f"travelling flag {f} is never set" for f in TRAVEL if f not in set_at]
pins = {}
for it in items:
    if it["t"] == "pin":
        if it["id"] in pins:
            faults.append(f"line {it['line']}: pin {it['id']} is defined twice")
        pins[it["id"]] = it["line"]
    if it["t"] == "choice":
        for o in it["options"]:
            for p in o["pins"]:
                if p not in pins:
                    faults.append(f"line {it['line']}: pin {p} is used before it exists")

# 5. words: the book's fixed lines, what waits for later chapters, old names, spelling
text = "\n".join(raw).translate(str.maketrans({"“": '"', "”": '"', "‘": "'", "’": "'"}))
shown = "\n".join(l for l in text.splitlines() if not l.strip().startswith("#"))
FIXED = [
    "Tablet", "Suprabhat. Har subah ek nayi tareekh le kar aati hai.",
    "Main sach nahi poochhti. Main saboot poochhti hoon.",
    "Judge Sahab se mera good morning achha hai. Unka phool murjhaya hua tha.",
    "Sai thi. Dhyan mat dijiye.", "Thamba.", "Pen bhar diya. Cap baayin taraf hai.",
    "Chhiyalis ka hoon aur sangeet mein nachta hoon. EMI badi cheez hai.",
    "Aunty ka phone aayega to mujhe sach bolna hai.",
    "Teen star. Namak kam.", "Sandwich aadha khaya hai. Ira se keh dena, ab sach bol sakti hai.",
    "Jo cheez pichhle shot mein thi aur is shot mein nahi hai, wahi kahani hai.", "Batti main khud jalata hoon.",
    "Main hamesha galat theory pehle bolta hoon. Jo use kaat de, woh sach ke paas hota hai.",
    "sir bolenge continuity. main bol rahi hoon metadata.", "Aaj raat tumhe akela nahi chhod sakta.",
    "Kaagaz jo kehta hai, wahi hua hai.", "Teen line. Dhai star. Climax phir kamzor.", "Review nahi. Report.",
    "Ab main so jaaun?", "Ek peda. Paanch daavedaar.", "Mysa-ji, daantna mat.",
    "If he signs anything tonight, I read it before the ink is dry.",
    "Jo bhi ho, aaj raat akeli ghar mat jaana. Gate 2 par hoon. Chai thandi ho rahi hai.",
    "'Noted' matlab aa rahi ho, ya 'Noted' matlab bura laga?", "Likh lo. Ek chai: das rupaye. Intezaar: muft.",
    "Aajkal dhakkan bade aaram se khul jaate hain.",
    "Daksh sir gir gaye", "wings mein. dono constable ke saamne",
    "Daksh, tum yeh nahi karoge. Tumhe andaza hai mera kya hoga",
    'Unknown number · 1 forwarded message · "Mera kya hoga."',
    # the plan's own lines that the owner's list says must stay
    "Galat number.", "Number sahi hai, Ms. Sahay. Kursi bhi.", "Papa ko mat batana, hansenge.",
    "Haan beta. Main jaag rahi thi.", "Koi nahi uthata.", "Aap muskura rahi hain.",
    "Phone par jaldi hota hai, saheb.", "Ritual ho gaya. Crate mein gyarah. Ginti wahi.",
    "suna ja chuka, 20.40", "20.40. Sahay. Phone kaan par. Chehra badal gaya.",
    "Bachav paksh ka swagat hai, Ms. Sahay. Aapki kursi aath saal se khaali thi.",
    "Yeh pehla sawaal hai jiska jawab aapko pehle se nahi pata. Darj.",
    "1. Daksh Raizada — 22 February. Taameel. Darj.",
]
faults += [f"a line that must stand is missing or changed: {s}" for s in FIXED if s not in shown]
NOT_YET = ["Teeno bari", "echarge", "API Kadam", "Bandra", "Godavari", "Karjat", "Wadhwa", "Anjali", "Yeh ma'am ko bhi bhejiye",
           "chaar shabd", "nau din", "mohabbat", "pasand karte", "Ashok",
           # moved to Chapter 2 by the owner's list of 25 December
           "akeli nahi thi", "Mujhe mat batao", "akela main nahi doobunga", "NICU"]
faults += [f"shown too early (a later chapter pays for it): {s}" for s in NOT_YET if s in shown]
OLD_NAMES = ["Samar", "Rhea", "Jay", "Kamat", "Meera", "Maya", "D'Mello", "Kapoor", "Mehra", "Advait"]
faults += [f"a name the chapter must not carry: {n}" for n in OLD_NAMES if re.search(rf"\b{re.escape(n)}\b", shown)]
if not raw[[i for i, l in enumerate(raw) if l.strip() and not l.strip().startswith("#")][-1]].startswith("! "):
    faults.append("the last line the player sees is not the lock-screen notification")
if not shown.rstrip().endswith('"Mera kya hoga."'):
    faults.append('the chapter does not end on the three words "Mera kya hoga."')

# the detective never says or types her name
phone = None
for n, s in enumerate(raw, 1):
    s = s.strip()
    m = re.match(r"# PHONE: (\w+)", s)
    if m:
        phone = m.group(1)
    mm = MSG.match(s)
    said = None
    if mm and (mm.group(2) == "Abhishek" or (mm.group(2) == "ME" and phone == "Abhishek")):
        said = mm.group(3)
    if s.startswith('* Abhishek: "'):
        said = s
    if said and re.search(r"\bMysa\b", said):
        faults.append(f"line {n}: the detective says her name (kept for Chapter 14)")
if re.search(r"Khata (?:[a-z]+ ){0,4}(?:deta|deti|karta|karti|kehta|kehti|jodta|jodti|likhta|likhti) hai", shown):
    faults.append("a verb gives Khata a gender")

# spelling of Roman Hindi (book, Part 11) in every line the player reads
ENGLISH = re.compile(r"Office IT|wants permission|restored under office policy|Zarine:|Revaa:|created this group|joined using|added |removed |is typing|^# |edited a message")
BAD = [r"\bnahin\b", r"\bhun\b", r"\bkyon\b", r"\bkyu\b", r"\bme\b", r"\bwo\b", r"\bye\b", r"\bto\b", r"\bmai\b", r"\bhu\b", r"\byaha\b", r"\bwaha\b"]
OK_AS_IS = ["Aunty ka phone aayega to mujhe sach bolna hai."]
for n, s in enumerate(raw, 1):
    if ENGLISH.search(s) or s.strip().startswith(("#", "% IF")):
        continue
    for pat in BAD:
        if re.search(pat, s) and not any(k in s for k in OK_AS_IS):
            faults.append(f"line {n}: spelling ({pat}): {s.strip()[:70]}")

# 6. a rough length of one road: the first answer that is not wrong, every time
flags, secs, shown_lines, branch_ok = set(), 0.0, 0, True
W = lambda t: len(re.sub(r"\[[^\]]*\]", " ", t).split())
READ = 3.3  # words a second
for it in items:
    if it["t"] == "branch":
        name = it["name"]
        need = re.findall(r"(?:^|\+)([A-Z][A-Z0-9_]*)", re.sub(r"-[A-Z][A-Z0-9_]*", "", name))
        deny = re.findall(r"-([A-Z][A-Z0-9_]*)", name)
        branch_ok = all(f in flags for f in need) and not any(f in flags for f in deny)
        continue
    if it["t"] == "branch_end":
        branch_ok = True
        continue
    if not branch_ok or it["t"] in ("note", "thread"):
        continue
    shown_lines += 1
    if it["t"] == "msg":
        m = re.search(r"\[(?:voice note|video), (\d+)\.(\d\d)\]", it["text"])
        if m:
            secs += int(m.group(1)) * 60 + int(m.group(2)) + 2
        elif it["text"].startswith('"') and it["text"].endswith('"'):
            secs += 0.5  # the words of a voice note: heard, not read again
        else:
            secs += 1.3 + W(it["text"]) / READ
    elif it["t"] == "event":
        secs += 1.5 + W(it["text"]) / READ
    elif it["t"] == "pin":
        secs += 3 + 0.6 * W(it["desc"]) / READ  # opened by most, read in part
    elif it["t"] == "notif":
        secs += 5
    elif it["t"] == "choice":
        opts = it["options"]
        pick = next(o for o in opts if o["result"] == "right")
        tool = it["prompt"].split(" · ")[0] in ("GHADI", "COMPARE", "TALAASH", "JIRAH") or any(o["kind"] == "pin" for o in opts)
        secs += 5 + W(it["prompt"]) / READ + sum(W(o["label"]) for o in opts) / READ + W(pick["outcome"]) / READ + (28 if tool else 4)
        flags |= set(pick["flags"])
secs += 5 + 40 + 5 * 6  # the five seconds of open.txt, the title film, five changes of phone
msgs = sum(1 for it in items if it["t"] == "msg")
qs = [it for it in items if it["t"] == "choice"]
print(f"lines {len(raw)} · items {len(items)} · messages {msgs} · questions {len(qs)} · pins {len(pins)} · flags {sorted(set_at)}")
print(f"phones {[(p, t) for p, t, _ in stretches]}")
print(f"one road (first right answer each time): {shown_lines} lines seen, about {secs / 60:.0f} minutes; flags on that road {sorted(flags)}")
print("NOTES:", len(notes))
print("\n".join(" - " + f for f in sorted(set(notes))))
print("FAULTS:", len(faults))
print("\n".join(" - " + f for f in faults))
sys.exit(1 if faults else 0)
