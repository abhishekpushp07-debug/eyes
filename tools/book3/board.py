#!/usr/bin/env python3
"""The state of all Book 3 crews from their pushed branches.  board.py [--ask]   (run git fetch first)"""
import csv, io, re, subprocess, sys, time
from collections import Counter

CREWS = {"s01": (51, 55), "s02": (52,), "s03": (53, 61), "s04": (54, 56), "s05": (57, 60), "s06": (58, 66), "s07": (59,),
         "s08": (62,), "s09": (63,), "s10": (64,), "s11": (65, 75), "s12": (67, 74), "s13": (68, 69), "s14": (70, 71), "s15": (72, 73)}


def git(*a):
    r = subprocess.run(["git", *a], capture_output=True, text=True)
    return r.stdout if r.returncode == 0 else ""


total = Counter()
for crew, phases in CREWS.items():
    ref = f"origin/book3/{crew}"
    head = git("log", "-1", "--format=%h %ct", ref).split()
    if not head:
        print(f"{crew} {phases}: no branch yet"); continue
    age = int((time.time() - int(head[1])) / 60)
    subjects = git("log", "--format=%s", "origin/studio/e-23-24.." + ref).splitlines()
    built = {m.group(1) for s in subjects if (m := re.match(r"(P\d\d\.\d\d):", s)) and int(m.group(1)[1:3]) in phases}
    rows = [r for r in csv.DictReader(io.StringIO(git("show", f"{ref}:docs/book3/ledger/{crew}.csv"))) if r.get("id")]
    marks = Counter(r["status"] for r in rows); total.update(marks)
    orders = {p: len(re.findall(r"^## P", git("show", f"{ref}:docs/book3/phase-{p}.md"), re.M)) for p in phases}
    print(f"{crew} {head[0]} {age:>4} min ago | orders {orders} | committed {len(built)} | {dict(marks)}")
    if "--ask" in sys.argv:
        hand = git("show", f"{ref}:docs/book3/hand/{crew}.md")
        print("\n".join("      " + line[:300] for line in hand.splitlines()[:45] if line.strip()))
print("ALL", dict(total), "of 625")
