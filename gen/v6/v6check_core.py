"""Checks a Tareekh story book in markdown (V5 layout or later). Usage: v6check_core.py book.md"""
import re, sys, datetime, collections

t = open(sys.argv[1], encoding="utf-8").read()
fails, notes = [], []
def ok(cond, msg):
    if not cond: fails.append(msg)
def rows(block):
    out = []
    for r in block.split("\n"):
        if r.startswith("| ") and not re.match(r"\|\s*-", r):
            out.append([c.strip().replace("**", "") for c in re.split(r"(?<!\\)\|", r)[1:-1]])
    return out
def section(start, end=None):
    i = t.index(start); j = t.index(end, i + 1) if end else len(t)
    return t[i:j]

# --- episodes
eps = {}
for m in re.finditer(r"\n## Episode (\d+) · ([^\n]+)\n(.*?)(?=\n## |\n# )", t, flags=re.S):
    card = {re.sub(r"\[(.*?)\]\{\.r\}", r"\1", r[0]): r[1] for r in rows(m.group(3)) if r[0]}
    eps[int(m.group(1))] = (m.group(2), card)
ok(sorted(eps) == list(range(1, 16)), f"episodes found: {sorted(eps)}")
labels = None
for n, (name, card) in sorted(eps.items()):
    labels = labels or list(card)
    ok(list(card) == labels, f"E{n:02d} labels differ: {set(labels) ^ set(card)}")
held = {}
for n, (name, card) in eps.items():
    ph = card.get("Phones", "")
    held[n] = {p for p in ("Mysa", "Abhishek", "Vikrant", "Ira") if re.search(p, ph)}
# weekdays
year = 2028
for n, (name, card) in eps.items():
    for wd, d, mon in re.findall(r"(Monday|Tuesday|Wednesday|Thursday|Friday|Saturday|Sunday) (\d{1,2}) (February|March)", card.get("When", "")):
        real = datetime.date(year, 2 if mon == "February" else 3, int(d)).strftime("%A")
        ok(real == wd, f"E{n:02d}: {d} {mon} {year} is a {real}, book says {wd}")
allwd = re.findall(r"(Monday|Tuesday|Wednesday|Thursday|Friday|Saturday|Sunday),? (\d{1,2}) (February|March)(?! 20(?:1|2[0-7]))", t)
for wd, d, mon in allwd:
    real = datetime.date(year, 2 if mon == "February" else 3, int(d)).strftime("%A")
    ok(real == wd, f"{d} {mon} {year} is a {real}, book says {wd}")
# --- clues and truths
clues, truths = {}, {}
for r in rows(t):
    if re.fullmatch(r"C\d{2,3}", r[0]) and len(r) >= 4:
        ok(r[0] not in clues, f"{r[0]} twice"); clues[r[0]] = (int(r[1][1:]), r[2], r[3])
    if re.fullmatch(r"T\d\d", r[0]) and len(r) >= 4:
        truths[r[0]] = (r[1], int(re.search(r"E(\d\d)", r[2]).group(1)), re.findall(r"C\d{2,3}", r[3]))
nums = sorted(int(c[1:]) for c in clues)
ok(nums == list(range(1, len(nums) + 1)), f"clue numbers not continuous: missing {sorted(set(range(1, max(nums) + 1)) - set(nums))}")
for c, (e, who, txt) in sorted(clues.items()):
    for p in re.findall(r"Mysa|Abhishek|Vikrant|Ira", who):
        ok(p in held.get(e, ()), f"{c}: on {p}'s phone in E{e:02d}, but that phone is not held there")
used = collections.Counter()
for T, (txt, paid, cs) in sorted(truths.items()):
    ok(len(cs) >= 3, f"{T}: only {len(cs)} clues")
    for c in cs:
        ok(c in clues, f"{T}: unknown {c}")
        if c in clues:
            used[c] += 1
            ok(clues[c][0] <= paid, f"{T} paid in E{paid:02d} but {c} first seen in E{clues[c][0]:02d}")
    if paid >= 3:
        ok(len({clues[c][0] for c in cs if c in clues}) >= 2, f"{T}: clues from one episode only")
# clues named in the episode cards must sit in that episode
for n, (name, card) in eps.items():
    for c in re.findall(r"C\d{2,3}", card.get("Clues", "")):
        ok(c in clues and clues[c][0] == n, f"E{n:02d} card lists {c}, table puts it in E{clues.get(c, (0,))[0]:02d}")
    listed = set(re.findall(r"C\d{2,3}", card.get("Clues", "")))
    table = {c for c, v in clues.items() if v[0] == n}
    ok(listed == table, f"E{n:02d}: card and table differ: {sorted(listed ^ table)}")
load = collections.Counter(v[0] for v in clues.values())
# --- drafts, endings
drafts = [r for r in rows(section("### Sixteen chances to say it", "\n## ")) if re.match(r"\d\d (Feb|Mar)", r[0])]
ok(len(drafts) == 16, f"drafts: {len(drafts)}")
ok(len(re.findall(r"\n\*\*\d / [^\n]+\*\*\n", t)) == 8, "eight case endings")
# --- flags: set before read
for r in rows(section("#### New flags", "####")) if "#### New flags" in t else []:
    if len(r) == 3 and re.match(r"[A-Z_0-9, or]+$", r[0]):
        reads = [int(x) for x in re.findall(r"\b(\d{1,2})\b", r[2])]
        setn = re.search(r"(\d+)", r[0])
        if setn and reads:
            ok(min(reads) >= int(setn.group(1)) or int(setn.group(1)) > 15, f"flag {r[0]} read in {min(reads)} before it is set")
print(f"episodes {len(eps)} x {len(labels)} labels | clues {len(clues)} | truths {len(truths)} | clues used by a truth {len(used)} | drafts {len(drafts)}")
print("clue load per episode:", " ".join(f"E{e}:{load[e]}" for e in sorted(load)))
print("phones held:", {p: sum(p in h for h in held.values()) for p in ("Mysa", "Abhishek", "Vikrant", "Ira")})
print("FAILS:", len(fails))
for f in fails[:40]: print("  -", f)
