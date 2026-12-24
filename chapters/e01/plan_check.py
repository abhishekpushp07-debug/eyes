"""Checks the Chapter 1 plan (the owner's doc, exported as markdown) against the book's fixed facts.
usage: python3 chapters/e01/plan_check.py chapters/e01/plan.md
"""
import re
import sys

text = open(sys.argv[1], encoding="utf-8").read()
plain = text.translate(str.maketrans({"“": '"', "”": '"', "‘": "'", "’": "'"})).replace("\\[", "[").replace("\\]", "]")
faults = []

CLUES = [f"C{n:02d}" for n in range(1, 14)] + ["C95"]
FLAGS = ["RIG", "WENT", "BLESSED"]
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
]
STRETCH = {"Mysa, subah": (4, 26), "Abhishek": (27, 36), "Inspector": (37, 48), "Mysa, raat": (49, 68), "Inspector, taala": (69, 69)}
OLD_NAMES = ["Samar", "Rhea", "Jay", "Kamat", "Meera", "Maya", "D'Mello", "Kapoor"]
BAD_IN_QUOTES = [r"\bnahin\b", r"\bhun\b", r"\bkyon\b", r"\bkyu\b", r"\bme\b", r"\bwo\b", r"\bye\b", r"\bto\b"]
TO_ALLOWED = ["Aunty ka phone aayega to mujhe sach bolna hai."]

faults += [f"clue missing: {c}" for c in CLUES if f"{c}" not in plain]
faults += [f"flag missing: {f}" for f in FLAGS if f not in plain]
faults += [f"fixed line missing or changed: {s}" for s in FIXED if s not in plain]

beats = [(int(n), t) for n, t in re.findall(r"\*\*B(\d\d) · (?:9 March, )?(\d\d\.\d\d)?", plain)]
nums = [n for n, _ in beats]
if nums != list(range(1, len(nums) + 1)):
    faults.append(f"beat numbers not 1..n in order: {nums}")
for name, (lo, hi) in STRETCH.items():
    times = [(n, t) for n, t in beats if lo <= n <= hi and t]
    for (n1, t1), (n2, t2) in zip(times, times[1:]):
        if t2 < t1:
            faults.append(f"time goes back in {name}: B{n1:02d} {t1} -> B{n2:02d} {t2}")

changed = plain.split("Purane ek-phone wale Chapter 1 se kya badla")[0]
faults += [f"old name outside the 'what changed' list: {n}" for n in OLD_NAMES if re.search(rf"\b{re.escape(n)}\b", changed)]

for q in re.findall(r'"([^"]+)"', plain):
    for pat in BAD_IN_QUOTES:
        if re.search(pat, q) and not any(q in ok or ok in q for ok in TO_ALLOWED):
            faults.append(f"spelling in a game line ({pat}): {q}")

lines = [ln for ln in plain.splitlines() if ln.strip()]
print(f"lines with text: {len(lines)} · beats: {len(nums)} · words: {len(plain.split())}")
print(f"clues {len(CLUES)} · flags {len(FLAGS)} · fixed lines {len(FIXED)} · stretches {len(STRETCH)}")
print("FAULTS:", len(faults))
print("\n".join(" - " + f for f in faults))
sys.exit(1 if faults else 0)
