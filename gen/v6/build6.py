"""Sixth pass: v5.md + additions -> v6.md. Usage: build6.py v5.md add6.md part11.md census.json out.md"""
import collections, json, re, sys
sys.path.insert(0, __file__.rsplit("/", 1)[0])
import figs6

v5, add, part11, census, out = sys.argv[1:6]
t = open(v5, encoding="utf-8").read()
A = dict(re.findall(r"<<<(\w+)>>>\n(.*?)(?=\n<<<|\Z)", open(add, encoding="utf-8").read(), flags=re.S))
C = json.load(open(census))
done = []


def sub(old, new, count=1):
    global t
    n = t.count(old)
    assert n == count, f"{n} x {old[:60]!r}"
    t = t.replace(old, new)
    done.append(old[:40])


def after(anchor, text):
    sub(anchor, anchor + "\n" + text.rstrip() + "\n")


def before(anchor, text):
    sub(anchor, text.rstrip() + "\n\n" + anchor)


def fig(name):
    fn, cap = figs6.FIGS[name]
    return f'\n<figure class="plan">{fn()}<figcaption>{cap} <em>New in the sixth pass.</em></figcaption></figure>\n'


def rows(block):
    return [[c.strip().replace("**", "") for c in re.split(r"(?<!\\)\|", r)[1:-1]] for r in block.split("\n") if r.startswith("| ") and not re.match(r"\|\s*-", r)]


# ---- 0. spelling, before any new text arrives
SP = {"nahin": "nahi", "Nahin": "Nahi", "kahaan": "kahan", "Kahaan": "Kahan", "yahaan": "yahan"}
spell = collections.Counter()
for a, b in SP.items():
    spell[a.lower()] += len(re.findall(rf"\b{a}\b", t))
    t = re.sub(rf"\b{a}\b", b, t)

# ---- 1. front
sub("Story book, fifth pass · 24 December 2026 · Contains the solution", "Story book, sixth pass · 24 December 2026 · Contains the solution")
# the old index of episodes was page furniture; a plain list replaces it
idx = re.search(r"\n::: card\n\n\|  \|  \|\n\|---\|---\|\n\|  \| 01 \*\*Tareekh\*\*.*?\n\n:::\n", t, flags=re.S)
assert idx
eps = re.findall(r"\n## Episode (\d+) · ([^\n]+)\n\n::: card\n\n\|  \|  \|\n\|---\|---\|\n\| When \| ([^|]+) \|", t)
assert len(eps) == 15
table = "\n| No | Episode | When |\n|---|---|---|\n" + "\n".join(f"| **{int(n):02d}** | {name} | {when.strip()} |" for n, name, when in eps) + "\n"
t = t.replace(idx.group(0), table)

# ---- 1b. the constable's rise: clues, truths and episode plans (before anything is counted)
def cell(ep, label, extra):
    """append a sentence to one row of one episode plan"""
    global t
    m = re.search(rf"(\n## Episode {ep} · [^\n]+\n.*?\n\| (?:\[{label}\]\{{\.r\}}|{label}) \| [^\n]*?)( \|\n)", t, flags=re.S)
    assert m and "\n## " not in m.group(1)[5:], (ep, label)
    t = t[:m.end(1)] + extra + t[m.start(2):]


m = re.search(r"\n\| \*\*C99\*\* \|[^\n]*\n", t)
t = t[:m.end()] + A["gawde_clues"].strip() + "\n" + t[m.end():]
sub("| E08 | C13, C18, C55 |", "| E08 | C13, C18, C55, C100, C101 |")
m = re.search(r"\| \*\*T09\*\* \|[^\n]*C99 \|", t)
t = t[:m.end() - 2] + ", C102 |" + t[m.end():]
sub("twenty-three truths and ninety-nine clues", "twenty-three truths and a hundred and two clues")
cell(6, "In the frame", " And, in one remark of her mother's, a policewoman who brings tea.")
cell(6, "Danger", " A constable has learnt the hours of her mother's house.")
cell(6, "Clues", " · C100 a policewoman with tea asks when the junior comes")
cell(7, "In the frame", " And one of six in Unit 9: the one who never types.")
cell(7, "The player knows", " The constable who never types a posting is in his house tonight, with Sai.")
cell(7, "Danger", ' At 01.44 his daughter asks him what a mother asked the player on the first night: "AB MAIN SO JAAUN?"')
cell(7, "Clues", " · C101 five type, one rings; she is with Sai tonight")
cell(8, "Danger", " Of the three doors in those pictures, the constable can stand at two.")
cell(9, "Danger", " The heroine sleeps in the one house the court's ear can open, and Sai asks whether she may tell her.")
cell(9, "Clues", ' · C102 "SUNITA MAUSHI KO BATAUN?"')
g = re.search(r"\n\*\*PC Sunita Gawde\*\*\n.*?\n:::", t, flags=re.S)
card = g.group(0)
assert card.count("| Looks worst in | Ep 9 and 10 |") == 1 and card.count("| What points at them | ") == 1
card2 = card.replace("| Looks worst in | Ep 9 and 10 |", "| Looks worst in | She climbs from Ep 6. Worst in Ep 9 and 10 |").replace(
    "| What points at them | ", "| What points at them | From Episode 6: tea under a window, and a question about the junior's hours. She never types a posting, and she sits with the Inspector's daughter. ")
t = t.replace(card, card2)
sub("| **6** | Abhishek's mother, and Mini | An operation he forgot. A white car behind his assistant. |", "| **6** | Abhishek's mother, and Mini | An operation he forgot. A white car behind his assistant. And a policewoman who now knows when the junior comes to Maa. |")
sub("| **7** | The love story | The court asks about him. |", "| **7** | The love story, and Sai | The court asks about him. The constable who never types is in the Inspector's house. |")
sub("| **9** | Mysa | The Inspector must build a case against her himself. |", "| **9** | Mysa, Revaa and Sai | The Inspector must build a case against her himself. The heroine is in the one house the ear can open. |")
before("#### The frame, person by person", A["gawde"])

# ---- 2. far clues (needs the tables as they stand)
held = {}
for m in re.finditer(r"\n## Episode (\d+) · [^\n]+\n(.*?)(?=\n## |\n# )", t, flags=re.S):
    ph = next(r[1] for r in rows(m.group(2)) if r[0] == "Phones")
    held[int(m.group(1))] = {p for p in ("Mysa", "Abhishek", "Vikrant", "Ira") if p in ph}
clues = {r[0]: (int(r[1][1:]), r[2]) for r in rows(t) if re.fullmatch(r"C\d{2,3}", r[0]) and len(r) >= 4}
paid = collections.defaultdict(list)
for r in rows(t):
    if re.fullmatch(r"T\d\d", r[0]) and len(r) >= 4:
        for c in re.findall(r"C\d{2,3}", r[3]):
            paid[c].append(int(re.search(r"E(\d\d)", r[2]).group(1)))
far, back, at = [], collections.defaultdict(list), {}
for c, (e, who) in sorted(clues.items()):
    p = min(paid[c])
    if p - e >= 4:
        far.append(c)
        phones = re.findall(r"Mysa|Abhishek|Vikrant|Ira", who)
        spot = next((x for x in range(p - 1, max(p - 4, e), -1) if any(ph in held[x] for ph in phones)), None)
        at[c] = spot
        back[spot or p].append(f"{c}{'' if spot else '*'} (E{e:02d}, E{p:02d})")
if not any(v is None for v in at.values()):
    A["far"] = A["far"].replace(" A clue marked with a star has no such episode and must be carried by the wall.", " Every far clue has such an episode.")
far_rows = "\n".join(f"| **{e:02d}** | {' · '.join(v)} |" for e, v in sorted(back.items()))
A["far"] = (A["far"].replace("{FAR_N}", str(len(far))).replace("{CLUE_N}", str(len(clues)))
            .replace("{FAR_MAX}", str(max(min(paid[c]) - clues[c][0] for c in clues))).replace("{FAR_ROWS}", far_rows))
A["note"] = (A["note"].replace("Episode 10 or 11 has to show it again before Episode 12 pays it", f"Episode {at['C97']} has to show it again before Episode 12 pays it")
             .replace("Episode 12, 13 or 14 has to show it again", f"Episode {at['C96']} has to show it again"))
assert f"Episode {at['C97']} has" in A["note"] and f"Episode {at['C96']} has" in A["note"]

# ---- 3. census
R = C["routes"]
ends = sorted(C["byEnding"].items())
hearts = [("Saath", C["byHeart"]["Saath"]), ("Udhaar", C["byHeart"]["Udhaar"]), ("Akeli", C["byHeart"]["Akeli"]), ("None: Taameel has no next day", C["byHeart"]["null"])]
er = []
for i, (k, v) in enumerate(ends):
    h = hearts[i] if i < len(hearts) else ("", "")
    er.append(f"| **{k.replace(' ', ' / ', 1)}** | {v:,} | {h[0]} | {h[1]:,} |" if h[0] else f"| **{k.replace(' ', ' / ', 1)}** | {v:,} |  |  |")
ta = C["byEnding"]["5 Taameel"]
A["census"] = (A["census"].replace("{ROUTES}", f"{R:,}").replace("{STATES}", f"{C['states']:,}").replace("{BROKEN}", str(C["rulesBroken"]))
               .replace("{TAAMEEL_PCT}", str(round(100 * ta / R))).replace("{TAAMEEL_DAY}", str(C["taameelWithBothSecuredByDay"]))
               .replace("{TAAMEEL}", f"{ta:,}").replace("{ASHOK}", str(C["byQuestion"]["ashok"])).replace("{END_ROWS}", "\n".join(er)))
assert C["taameelFromOpening"]["up"] * 2 == ta and round(100 * ta / R) == 33

# ---- 4. patches
after("continuity rules. All mobile services in this story are fictional.", "\n" + A["note"])
after("- The app needs only a change of phone at marked moments. It does not need two phones alive at once.", A["phones"])
sub("### Five things only this game does", "### Six things only this game does")
after("5. The last choice of the season is to leave unread the one message the player most wants to open.", A["six"])
before("#### Why the middle does not sag: six episodes, six kinds", A["first5"])
after("one independently witnessed sample of Ira’s handwriting. None is spent anywhere else.", A["love7"])
before("#### Ten rules of fair play", A["far"])
sub("#### Ten rules of fair play", "#### Eleven rules of fair play")
after("10. The archive can show that Ashok billed for six pages. Only Philomena can tell Mysa what it cost the two of them.", A["rule11"])
sub("The result on the retained pen is still pending. |", "The result on the retained pen is still pending." + A["ep11danger"].rstrip() + " |")
m = re.search(r"- Put the evidence together in time and Vikrant can account for the decision at 21\.58\.[^\n]*\n", t)
t = t.replace(m.group(0), m.group(0) + A["clock"].rstrip() + "\n")
before("- What the police believed. “Eleven” on the duty page.", fig("crate"))
before("##### Sai’s second take", fig("room"))
after("A habit can be interrupted. Every escape needs a visible action in the room.", fig("hall"))
before("#### The three questions in the third row", A["census"])
before("#### What is ready for testing", A["lab"])

# ---- 5. two new rows in every episode plan
SEAMS = json.load(open(__file__.rsplit("/", 1)[0] + "/episode_rows.json", encoding="utf-8"))
for n in range(1, 16):
    m = re.search(rf"(\n## Episode {n} · [^\n]+\n.*?)(\n\| \[Lock\]\{{\.r\}} \|)", t, flags=re.S)
    assert m, n
    s, g = SEAMS[str(n)]
    t = t[:m.end(1)] + f"\n| Seams | {s} |\n| Tongues | {g} |" + t[m.start(2):]

# ---- 6. end matter and the new part
t = t.rstrip() + "\n\n" + A["verify"].rstrip() + "\n\n"
p11 = open(part11, encoding="utf-8").read()
p11 = p11.replace("the eight \"nahin\" of the fifth pass became \"nahi\", and \"kahaan\" and \"yahaan\" lost a letter",
                  f"the {spell['nahin']} \"nahin\" of the fifth pass became \"nahi\", and \"kahaan\" and \"yahaan\" lost a letter")
assert spell["nahin"] == 8 and spell["kahaan"] >= 1 and spell["yahaan"] >= 1, spell
t += p11
open(out, "w", encoding="utf-8").write(t)
print("patches", len(done), "| far clues", len(far), "| refresh rows", len(back), "| starred", sum('*' in x for v in back.values() for x in v), "| spelling", dict(spell), "| words", len(t.split()))
print("C97 back in", at["C97"], "| C96 back in", at["C96"])
