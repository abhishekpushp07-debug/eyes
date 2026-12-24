"""Checks the plan of Chapter 1 (third form with the owner's final list: 100 numbered lines, twelve scenes) against the book's fixed facts.
usage: python3 chapters/e01/plan_check.py chapters/e01/plan.md
"""
import re
import sys

text = open(sys.argv[1], encoding="utf-8").read()
plain = text.translate(str.maketrans({"“": '"', "”": '"', "‘": "'", "’": "'"})).replace("\\[", "[").replace("\\]", "]").replace("\\~", "~")
plain = plain.split("\n## For the writer")[0]  # the English appendix is not part of the 100 lines
faults = []

LINE = re.compile(r"^- \*\*(\d+)\*\* · (?:\*\*([^*]+)\.\*\* )?(.*)$")
lines, labels, scene_of, scenes = {}, {}, {}, []
for raw in plain.splitlines():
    h = re.match(r"^## Drishya (\d+) · ([^·]+) · ", raw)
    if h:
        scenes.append({"n": int(h.group(1)), "at": h.group(2).strip(), "lines": []})
        continue
    if raw.startswith("## "):
        scenes.append(None)  # a section that is not a scene
        continue
    m = LINE.match(raw)
    if m:
        n = int(m.group(1))
        lines[n], labels[n] = m.group(3), m.group(2)
        if scenes and scenes[-1]:
            scenes[-1]["lines"].append(n)
            scene_of[n] = scenes[-1]["n"]
scenes = [s for s in scenes if s]

# clue -> the numbered lines that plant it, and words that must stand in one of them
CLUES = {
    "C01": ([18], "keyboard draft save"), "C02": ([21], "admin ka naam bhi Khata"), "C03": ([74], "20.41 par likha"),
    "C04": ([25], "usi minute hataye"), "C05": ([43], "Batti main khud jalata hoon"), "C06": ([63], "jhola"),
    "C07": ([63], "baayen haath me aadha peda"), "C08": ([66], "dhakkan khud ghumata"), "C09": ([62, 64], "20.39 ka voice note"),
    "C10": ([33], "sandwich aapki mez"), "C11": ([14, 16, 61], "grey tick"), "C12": ([14], "tablet nahi li. — P"),
    "C13": ([49], "Tambe khaali"), "C95": ([54], "chautha khaali, barahvi"),
}
FLAGS = {"RIG": (55, "Sahi jawab: console"), "BLESSED": (64, "Theek kar do, Daksh"), "WENT": (66, "Khud uske paas jaye")}
FIXED = [  # letter for letter from the story book, its Sawaal and the people pages
    "Teen phone, ek tareekh.", "Tablet · 21.00", "Drafts (16)", "Sai: BABA TV PAR AAP HAIN",
    "Suprabhat. Har subah ek nayi tareekh le kar aati hai.",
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
    "Ab main so jaaun?", "Pahuncha koi?",
    "Ek peda. Paanch daavedaar.", "Mysa-ji, daantna mat.",
    "If he signs anything tonight, I read it before the ink is dry.",
    "Jo bhi ho, aaj raat akeli ghar mat jaana. Gate 2 par hoon. Chai thandi ho rahi hai.",
    "'Noted' matlab aa rahi ho, ya 'Noted' matlab bura laga?", "Likh lo. Ek chai: das rupaye. Intezaar: muft.",
    "Aajkal dhakkan bade aaram se khul jaate hain.",
    "Daksh sir gir gaye", "wings mein. dono constable ke saamne",
    "Daksh, tum yeh nahi karoge. Tumhe andaza hai mera kya hoga",
    "Unknown number · 1 forwarded message · 'Mera kya hoga.'",
]
# this plan's own lines, or lines kept from the older draft, that later lines of the plan lean on
OWN = [
    "Naam mein kya rakha hai, ma'am. Fort ki har doosri dukaan mein ek khata hota hai. — P",
    "Ritual ho gaya. Crate mein gyarah. Ginti wahi.", "Gyarah seal-band, saheb. Chautha khaali. Likh liya.",
    "Bachav paksh ka swagat hai, Ms. Sahay. Aapki kursi aath saal se khaali thi.",
    "Is adalat se koi uth kar nahi jaata. Aur tareekh badalti nahi.",
    "Yeh pehla sawaal hai jiska jawab aapko pehle se nahi pata. Darj.",
    "Papa ko mat batana, hansenge.", "Phone par jaldi hota hai, saheb.", "Number sahi hai, Ms. Sahay. Kursi bhi.",
    "1. Daksh Raizada — 22 February. Taameel. Darj.", "20.40. Sahay. Phone kaan par. Chehra badal gaya.",
    "suna ja chuka, 20.40", "Tent par Gawde hai.",
]
# what later chapters pay for: none of it may be spent in Chapter 1 (book: truths T19, T13, T14; clues C21, C32, C33)
NOT_YET = ["Teeno bari", "echarge", "API Kadam", "Bandra", "Godavari", "Karjat", "Wadhwa", "Anjali", "Yeh ma'am ko bhi bhejiye",
           "chaar shabd", "nau din", "mohabbat", "pasand karte", "Ashok", "9 August ko mara", "ghatna ki tareekh",
           # moved to Chapter 2 by the owner's final list of 25 December
           "akeli nahi thi", "akela main nahi doobunga", "jitna poochha jaye"]
OLD_NAMES = ["Samar", "Rhea", "Jay", "Kamat", "Meera", "Maya", "D'Mello", "Kapoor", "Mehra"]
BAD_IN_QUOTES = [r"\bnahin\b", r"\bhun\b", r"\bkyon\b", r"\bkyu\b", r"\bme\b", r"\bwo\b", r"\bye\b", r"\bto\b", r"\bmai\b"]
BOOK_SPELLS_IT_SO = ["Aunty ka phone aayega to mujhe sach bolna hai."]
SIX = ["Parda", "Khel", "Dil", "Gehrai", "Jhatka", "Khula sawaal"]

if sorted(lines) != list(range(1, 101)):
    faults.append(f"numbered lines are not exactly 1..100: {len(lines)} found")
for clue, (where, word) in CLUES.items():
    if not any(word in lines.get(n, "") for n in where):
        faults.append(f"clue {clue}: '{word}' is not in line {where}")
for flag, (n, word) in FLAGS.items():
    if word not in lines.get(n, ""):
        faults.append(f"flag {flag}: '{word}' is not in line {n}")
faults += [f"fixed line missing or changed: {s}" for s in FIXED + OWN if s not in plain]
faults += [f"spent too early (a later chapter pays for it): {s}" for s in NOT_YET if s in plain]
if plain.count("Ira ji") > 1:
    faults.append("'Ira ji' stands more than once: Chapter 1 must not dwell on it (clue C48 is Chapter 6)")

# scenes: twelve, in order, the clock never goes back, and every scene opens and closes the same way
if [s["n"] for s in scenes] != list(range(1, 13)):
    faults.append(f"scenes are not 1..12: {[s['n'] for s in scenes]}")
last_start = "00.00"
for s in scenes:
    got = [labels[n] for n in s["lines"]]
    if got[:1] != ["Parda"] or got[-1:] != ["Khula sawaal"]:
        faults.append(f"scene {s['n']} does not open on Parda and close on Khula sawaal: {got}")
    need = ["Parda", "Jhatka", "Gehrai", "Khula sawaal"] if s["n"] == 1 else SIX
    faults += [f"scene {s['n']} has no line '{lab}'" for lab in need if lab not in got]
    faults += [f"scene {s['n']}: unknown label '{lab}'" for lab in got if lab not in SIX]
    if not lines[s["lines"][-1]].rstrip().endswith("?"):
        faults.append(f"scene {s['n']}: the open question (line {s['lines'][-1]}) does not end on a question")
    start = s["at"] if re.fullmatch(r"\d\d\.\d\d", s["at"]) else None
    if start:
        if start < last_start:
            faults.append(f"scene {s['n']} starts at {start}, before the scene before it ({last_start})")
        last_start = start
    clock = (start or "00.00", "heading")
    for n in s["lines"]:
        for t in re.findall(r"(?:^|[.?\"] )(\d\d\.\d\d) · ", lines[n]):
            if t < clock[0]:
                faults.append(f"time goes back in scene {s['n']}: {clock[1]} {clock[0]} -> line {n} {t}")
            clock = (t, f"line {n}")

faults += [f"old name in the plan: {n}" for n in OLD_NAMES if re.search(rf"\b{re.escape(n)}\b", plain)]
if re.search(r"Abhishek: \"[^\"]*\bMysa\b", plain):
    faults.append("the detective says her name: that is spent once, in Chapter 14")
if re.search(r"Khata (?:[a-z]+ ){0,4}(?:deta|deti|karta|karti|kehta|kehti|jodta|jodti|hatata|hatati|likhta|likhti) hai", plain):
    faults.append("a verb gives Khata a gender: the plan must not")

for n, t in lines.items():
    if t.count('"') % 2:
        faults.append(f"line {n}: odd number of quotation marks")
    for q in re.findall(r'"([^"]+)"', t):
        for pat in BAD_IN_QUOTES:
            if re.search(pat, q) and not any(ok in q or q in ok for ok in BOOK_SPELLS_IT_SO):
                faults.append(f"spelling in a game line, line {n} ({pat}): {q}")

open_q = sum(lines[s["lines"][-1]].count("?") for s in scenes)
words = sum(len(t.split()) for t in lines.values())
print(f"numbered lines: {len(lines)} · words in them: {words} · longest: {max(len(t.split()) for t in lines.values())} words")
print(f"scenes {len(scenes)} · open questions at scene ends {open_q} · clues {len(CLUES)} · flags {len(FLAGS)} · fixed lines {len(FIXED)} · own lines {len(OWN)}")
print("FAULTS:", len(faults))
print("\n".join(" - " + f for f in faults))
sys.exit(1 if faults else 0)
