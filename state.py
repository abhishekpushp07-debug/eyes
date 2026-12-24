"""Where everything stands. Run it inside a copy of the repository, after
git fetch origin '+refs/heads/*:refs/remotes/origin/*'
It only reads: marks and code files, phase by phase, on every branch."""
import collections
import csv
import io
import json
import re
import subprocess


def git(*a):
    return subprocess.run(["git", *a], capture_output=True, text=True, errors="replace").stdout


P = {p["id"]: p for p in json.loads(git("show", "origin/main:docs/book1/pockets.json"))}
OK = ("done", "pending-device", "pending-live")
code = lambda n: [f for p in P.values() if p["phase"] == n for f in p["files"] if not f.startswith("docs/") and not f.endswith(".md")]
best = collections.Counter()
for b in git("for-each-ref", "--format=%(refname:lstrip=3)", "refs/remotes/origin").split():
    if b in ("HEAD", "orders") or b.startswith("story/"):
        continue
    last = git("log", "-1", "--date=format-local:%d %H:%M", "--format=%cd | %s", f"origin/{b}").strip()[:110]
    rows = {r[0]: r[1].strip().lower() for r in csv.reader(io.StringIO(git("show", f"origin/{b}:docs/ledger.csv"))) if len(r) > 1 and re.match(r"P\d\d\.\d\d$", r[0])}
    if not rows:
        print(f"\n{b}: {last}")
        continue
    marks = collections.Counter(int(i[1:3]) for i, s in rows.items() if s in OK)
    tree = {f for f in git("ls-tree", "-r", "--name-only", f"origin/{b}").split("\n") if not f.startswith(".studio/")}
    names = {f.split("/")[-1] for f in tree}
    have = {n: sum(f in tree or f.split("/")[-1] in names for f in code(n)) for n in range(1, 26)}
    print(f"\n{b}: {last}\n  marked {sum(marks.values())} of 625, blocked {sum(s == 'blocked' for s in rows.values())}, code files {sum(have.values())} of {sum(len(code(n)) for n in range(1, 26))}")
    print("  marks  " + " ".join(f"{n}:{marks[n]}" for n in range(1, 26)))
    print("  files  " + " ".join(f"{n}:{have[n]}/{len(code(n))}" for n in range(8, 26)))
    for n, k in marks.items():
        best[n] = max(best[n], k)
print(f"\nBest of all branches: {sum(best.values())} of 625 marked. Phases complete: {' '.join(str(n) for n in range(1, 26) if best[n] == 25) or 'none'}")
for b in git("for-each-ref", "--format=%(refname:lstrip=3)", "refs/remotes/origin").split():
    for f in git("ls-tree", "-r", "--name-only", f"origin/{b}", "--", "docs/questions", "docs/checks", "docs/hand").split():
        if b != "orders":
            print("read:", b, f, git("log", "-1", "--date=format-local:%d %H:%M", "--format=%cd", f"origin/{b}", "--", f).strip())
    if b.startswith("studio/") and not git("ls-tree", f"origin/{b}", ".agents/skills/studio-lean").strip():
        print("no skills yet:", b)
