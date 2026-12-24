"""Sixth-pass checks: three tongues, the constable's rise, the count, and agreement between book, lab and reading copy.
Usage: v6check_more.py v6.md census.json lab.html sawaal6.txt"""
import json, re, sys, unicodedata

N = lambda s: unicodedata.normalize("NFC", s).replace("’", "'").replace("“", '"').replace("”", '"')
book = N(open(sys.argv[1], encoding="utf-8").read())
C = json.load(open(sys.argv[2]))
lab = open(sys.argv[3], encoding="utf-8").read()
saw = N(open(sys.argv[4], encoding="utf-8").read())
fails, done = [], 0


def ok(cond, msg):
    global done
    done += 1
    if not cond:
        fails.append(msg)


def rows(block):
    return [[c.strip().replace("**", "") for c in re.split(r"(?<!\\)\|", r)[1:-1]] for r in block.split("\n") if r.startswith("| ") and not re.match(r"\|\s*-", r)]


def sect(start, end="\n#### "):
    i = book.index(start)
    j = book.find(end, i + len(start))
    return book[i:j if j > 0 else len(book)]


DEVA = re.compile(r"[\u0900-\u097f]")
nums = lambda s: sorted(re.findall(r"\d+(?:\.\d+)?", s))
# 1. every episode plan has its two new rows
for m in re.finditer(r"\n## Episode (\d+) · [^\n]+\n(.*?)(?=\n## |\n# )", book, flags=re.S):
    r = {x[0]: x[1] for x in rows(m.group(2))}
    ok(len(r.get("Seams", "")) > 40, f"E{m.group(1)}: no seams")
    ok(len(r.get("Tongues", "")) > 40, f"E{m.group(1)}: no tongues row")
# 2. the lines fixed in three tongues
fixed = [r for r in rows(sect("#### Lines that carry weight")) if len(r) == 4 and r[0] != "Where"]
ok(len(fixed) >= 24, f"fixed lines: {len(fixed)}")
KEPT = ["tareekh", "taameel", "haazir", "vakeel sahab", "vakeel sahiba", "barsi", "b/o", "tu?"]
for where, hg, hi, en in fixed:
    ok(DEVA.search(hi) and not DEVA.search(hg) and not DEVA.search(en), f"scripts wrong: {hg[:30]}")
    ok(nums(hg) == nums(hi) == nums(en), f"numbers differ: {hg[:30]}")
    if where != "The title":
        for k in KEPT:
            if k in hg.lower():
                ok(k in en.lower(), f"kept word '{k}' lost in English: {hg[:30]}")
prev = next(r for r in fixed if "preview" in r[0])
ok(all(len(x.replace("…", "").split()) == 5 for x in prev[1:]), f"preview is not five words in each: {prev[1:]}")
# 3. the name sheet and the kept words
names = [r for r in rows(sect("#### The name sheet")) if r[0] != "Roman"]
ok(len(names) >= 28 and all(DEVA.search(r[1]) for r in names), "name sheet")
kept = [r for r in rows(sect("#### The kept words")) if r[0] != "Word"]
ok(len(kept) >= 12 and all(DEVA.search(r[1]) for r in kept), "kept words")
ok(len([r for r in rows(sect("#### Tu, tum, aap")) if r[0] != "Who, to whom"]) >= 10, "address table")
# 4. the constable's rise
g = sect("#### The constable's rise", "\n#### The frame, person by person")
rung = [r for r in rows(g) if len(r) == 5 and r[0] in ("6", "7", "8", "9")]
ok([r[0] for r in rung] == ["6", "7", "8", "9"], "four rungs, Episode 6 to 9")
ladder = {r[0]: r for r in rows(g) if len(r) == 4 and r[0].startswith("Ep ")}
ok("PC Gawde" in ladder.get("Ep 9, at 17.05", ["", "", "", ""])[2] and "PC Gawde" in ladder.get("Ep 9, at the lock", ["", ""])[1], "Gawde in the first two by Episode 9")
ok([ladder[k][3].split(".")[0].split(",")[0] for k in ("Ep 6", "Ep 7", "Ep 8")] == ["Fifth", "Fourth", "Third"], "she climbs one place an episode")
held = {int(m.group(1)): m.group(2) for m in re.finditer(r"\n## Episode (\d+) · [^\n]+\n.*?\n\| Phones \| ([^\n]+) \|", book, flags=re.S)}
for c, e, ph in (("C100", 6, "Mysa"), ("C101", 7, "Vikrant"), ("C102", 9, "Vikrant")):
    row = next((r for r in rows(book) if r[0] == c), None)
    ok(row and row[1] == f"E{e:02d}" and row[2] == ph and ph in held[e], f"{c} in its episode on a held phone")
    card = re.search(rf"\n## Episode {e} · .*?\n\| Clues \| ([^\n]+) \|", book, flags=re.S).group(1)
    ok(c in card, f"{c} on the episode plan")
ok(re.search(r"T06.*C100, C101", book) and re.search(r"T09.*C102", book), "new clues serve a truth")
ok(book.count("AB MAIN SO JAAUN?") >= 2 and "Ab main so jaaun?" in book, "the echo of Episode 1")
# 5. the count in the book is the count the model gives
for v, name in ((f"{C['routes']:,}", "routes"), (f"{C['byEnding']['5 Taameel']:,}", "Taameel"), (f"{C['states']:,}", "states")):
    ok(v in book, f"{name} {v} not in the book")
ok(C["rulesBroken"] == 0 and C["taameelWithBothSecuredByDay"] == 0 and len(C["byEnding"]) == 8, "the model's own rules")
cen = sect("#### The last hour, counted")
for k, v in C["byEnding"].items():
    ok(f"| {v:,} |" in cen, f"ending {k} count")
# 6. spelling, the lock-up clock, the markers, the twenty tests
body = book.replace(sect("#### Spelling in Hinglish"), "")
ok(not re.search(r"\b(nahin|kahaan|yahaan)\b", body, flags=re.I), "old spellings")
ok(book.count("22.14") >= 3, "the lock-up clock")
ok(book.count("New in the sixth pass") >= 9, "markers")
tests = [r for r in rows(sect("### The fifth pass named its own weak points", "\n### ")) if r[0].isdigit()]
ok([int(r[0]) for r in tests] == list(range(1, 21)), "twenty tests")
ok(len([r for r in rows(sect("#### The first five minutes")) if re.match(r"\d\.\d\d", r[0])]) == 7, "first five minutes")
ok(len(re.findall(r"^\d+\. ", sect("#### Fourteen questions for a criminal lawyer"), flags=re.M)) == 14, "fourteen questions")
ok(book.count('<figure class="plan">') == 3, "three drawings")
# 7. book, lab and reading copy agree on the fixed lines
D = {N(k): [N(v[0]), N(v[1])] for k, v in json.loads(re.search(r"var DICT = (\{.*?\});\n", lab, flags=re.S).group(1)).items()}
shared = 0
for where, hg, hi, en in fixed:
    if hg in D:
        shared += 1
        ok(D[hg] == [hi, en], f"lab and book differ: {hg[:40]} | {D[hg]} | {[hi, en]}")
ok(shared >= 8, f"lines shared by book and lab: {shared}")
S = {k: " ".join(re.findall(rf"\n@{k}\n(.*?)(?=\n@|\n===|\Z)", saw, flags=re.S)) for k in ("hg", "hi", "en")}
both = 0
for where, hg, hi, en in fixed:
    core = hg.rstrip(".")
    if core in S["hg"] and where != "The title":
        both += 1
        ok(hi.rstrip("।.") in S["hi"], f"reading copy, Hindi differs: {hg[:40]}")
        ok(en.rstrip(".") in S["en"], f"reading copy, English differs: {hg[:40]}")
ok(both >= 8, f"lines shared by book and reading copy: {both}")
ok(S["en"].count("Tu?") == 1 and S["hi"].count("तू?") == 1 and "Vakeel sahiba" in S["en"], "kept words in the reading copy")
ok(len(re.findall(r"\n=== ", saw)) == 15, "fifteen scenes")
print("checks", done, "| lines fixed in three tongues", len(fixed), "| shared with lab", shared, "| shared with reading copy", both, "| names", len(names))
print("FAILS:", len(fails))
for f in fails: print("  -", f)
