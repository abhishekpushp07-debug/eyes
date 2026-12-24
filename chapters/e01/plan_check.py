"""Checks the plan of Chapter 1 (second form: 100 numbered lines) against the book's fixed facts.
usage: python3 chapters/e01/plan_check.py chapters/e01/plan.md
"""
import re
import sys

text = open(sys.argv[1], encoding="utf-8").read()
plain = text.translate(str.maketrans({"“": '"', "”": '"', "‘": "'", "’": "'"})).replace("\\[", "[").replace("\\]", "]")
lines = {int(n): t for n, t in re.findall(r"^- \*\*(\d+)\*\* · (.*)$", plain, flags=re.M)}
faults = []

# clue -> the numbered lines that plant it, and one word that must stand in at least one of them
CLUES = {
    "C01": ([34], "keyboard"), "C02": ([37], "Khata"), "C03": ([90], "20.41"), "C04": ([41], "usi minute"),
    "C05": ([55], "Batti main khud jalata hoon"), "C06": ([77], "jhola"), "C07": ([77], "baayen haath"),
    "C08": ([83, 84], "dhakkan"), "C09": ([76, 79], "20.39"), "C10": ([46], "sandwich"),
    "C11": ([31, 32, 75], "grey tick"), "C12": ([33], "— P"), "C13": ([63], "Tambe khaali"), "C95": ([65], "chautha khaali"),
}
FLAGS = {"RIG": (66, "console"), "BLESSED": (78, "Theek kar do, Daksh"), "WENT": (82, "Khud uske paas")}
FIXED = [
    "Teen phone, ek tareekh.",
    "Bachav paksh ka swagat hai, Ms. Sahay. Aapki kursi aath saal se khaali thi.",
    "Is adalat se koi uth kar nahi jaata. Aur tareekh badalti nahi.",
    "BP ko umar nahi pata hoti, ma'am. — P",
    "Papa ko mat batana, hansenge.",
    "Aunty ka phone aayega to mujhe sach bolna hai.",
    "Batti main khud jalata hoon.",
    "Jo bhi ho, aaj raat akeli ghar mat jaana. Gate 2 par hoon. Chai thandi ho rahi hai.",
    "'Noted' matlab aa rahi ho, ya 'Noted' matlab bura laga?",
    "Likh lo. Ek chai: das rupaye. Intezaar: muft.",
    "Aaj raat tumhe akela nahi chhod sakta.",
    "Toh ab main so jaaun? Kal subah uska dabba dena hai.",
    "Yeh apne hi hain na, beta?",
    "Aajkal dhakkan bade aaram se khul jaate hain.",
    "1. Daksh Raizada — 22 February. Taameel. Darj.",
    "Daksh, tum yeh nahi karoge. Tumhe andaza hai mera kya hoga",
    "Unknown number · 1 forwarded message · 'Mera kya hoga.'",
    "Ek peda. Paanch daavedaar.",
    "Jo cheez pichhle shot mein thi aur is shot mein nahi hai, wahi kahani hai.",
    "Main sach nahi poochhti. Main saboot poochhti hoon.",
    "Main hamesha galat theory pehle bolta hoon. Jo use kaat de, woh sach ke paas hota hai.",
    "Kaagaz jo kehta hai, wahi hua hai.",
    "Teen line. Dhai star. Climax phir kamzor.",
    "Review nahi. Report.",
    "Sai. Homework.",
    "Pen bhar diya. Cap baayin taraf hai.",
    "Teen star. Namak kam.",
    "If he signs anything tonight, I read it before the ink is dry.",
]
STRETCH = {"Mysa, subah": (29, 47), "Abhishek": (48, 59), "Inspector": (60, 72), "Mysa, raat": (73, 90), "Inspector, taala": (91, 92)}
OLD_NAMES = ["Samar", "Rhea", "Jay", "Kamat", "Meera", "Maya", "D'Mello", "Kapoor"]
BAD_IN_QUOTES = [r"\bnahin\b", r"\bhun\b", r"\bkyon\b", r"\bkyu\b", r"\bme\b", r"\bwo\b", r"\bye\b", r"\bto\b"]
BOOK_SPELLS_IT_SO = ["Aunty ka phone aayega to mujhe sach bolna hai."]
ONCE_ONLY = {"Mysa\"": "the detective says her name once in the season, in Chapter 14"}

if sorted(lines) != list(range(1, 101)):
    faults.append(f"numbered lines are not exactly 1..100: {len(lines)} found")
for clue, (where, word) in CLUES.items():
    if not any(word in lines.get(n, "") for n in where):
        faults.append(f"clue {clue}: '{word}' is not in line {where}")
for flag, (n, word) in FLAGS.items():
    if word not in lines.get(n, ""):
        faults.append(f"flag {flag}: '{word}' is not in line {n}")
faults += [f"fixed line missing or changed: {s}" for s in FIXED if s not in plain]

for name, (lo, hi) in STRETCH.items():
    last = ("00.00", lo)
    for n in range(lo, hi + 1):
        for t in re.findall(r"(?:^|\. )(\d\d\.\d\d) · ", lines.get(n, "")):
            if t < last[0]:
                faults.append(f"time goes back in {name}: line {last[1]} {last[0]} -> line {n} {t}")
            last = (t, n)

body = plain.split("## Kitaab se alag")[0]
faults += [f"old name in the plan: {n}" for n in OLD_NAMES if re.search(rf"\b{re.escape(n)}\b", body)]
if re.search(r"Abhishek: \"[^\"]*\bMysa\b", plain):
    faults.append("the detective says her name: that is spent once, in Chapter 14")

for n, t in lines.items():
    for q in re.findall(r'"([^"]+)"', t):
        for pat in BAD_IN_QUOTES:
            if re.search(pat, q) and not any(ok in q or q in ok for ok in BOOK_SPELLS_IT_SO):
                faults.append(f"spelling in a game line, line {n} ({pat}): {q}")

words = sum(len(t.split()) for t in lines.values())
print(f"numbered lines: {len(lines)} · words in them: {words} · longest: {max(len(t.split()) for t in lines.values())} words")
print(f"clues {len(CLUES)} · flags {len(FLAGS)} · fixed lines {len(FIXED)} · stretches {len(STRETCH)}")
print("FAULTS:", len(faults))
print("\n".join(" - " + f for f in faults))
sys.exit(1 if faults else 0)
