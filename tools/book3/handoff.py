#!/usr/bin/env python3
"""What was planned and what was built: the work orders of Book 3 held against the ledgers of all crews.

python3 tools/book3/handoff.py                  prints the page
python3 tools/book3/handoff.py --check          prints only the faults, exit 1 if there is one
python3 tools/book3/handoff.py --check --end    the same when nobody builds any more: whatever is open and waits for nothing needs a written reason
"""
import csv
import re
import sys
from collections import Counter
from pathlib import Path

import pockets as orders

ROOT = Path(__file__).resolve().parents[2]
PHASES = range(51, 76)
CREWS = range(1, 16)
HEAD = ["id", "status", "commit", "date", "checks", "notes"]
FREE = "not begun"
# The marks of decision 16, in the order in which a pocket comes nearer to done.
MARKS = ("done", "built", "pending-device", "pending-live", "pending-story", "pending-build", "blocked", "waiting", FREE)
NEEDS = {"built": "a second reader", "pending-device": "a phone", "pending-live": "an account, a server or people", "pending-story": "the story",
         "pending-build": "an Android build", "blocked": "a decision", "waiting": "a pocket before it", FREE: "somebody who builds it"}
# A row speaks of a check when it names the kind, or the test itself.
NAMED = {"JVM": r"\w+Test\b", "TOOL": r"\bunittest\b|\btest_\w+"}
DIFFERS = re.compile(r"\bDiffers: ([^\n]+)")


def silent(pocket, row):
    """The kinds of check that a done pocket orders and its row says nothing about."""
    ordered = dict.fromkeys(check["kind"] for check in pocket["checks"])
    return [kind for kind in ordered if not re.search(rf"\b{kind}\b|{NAMED.get(kind, kind)}", row["checks"] or "")]


def unrun(pocket, row):
    """The kinds of which the row of a done pocket itself says that they did not run: `[SHOT] open: ...`, `DEV not run`, `JVM: WallTest has not run`."""
    ordered = dict.fromkeys(check["kind"] for check in pocket["checks"])
    parts = (row["checks"] or "").split(";")
    return [kind for kind in ordered if any(re.search(rf"\b{kind}\b\]?:? (open|waits|waiting)\b|\b{kind}\b.*\bnot run\b", part) for part in parts)]


def compare(pockets, rows):
    """({pocket id: mark}, faults). A pocket without a row is not begun, and a row without a pocket is a fault."""
    marks, faults, known = {}, [], {pocket["id"]: pocket for pocket in pockets}
    for row in rows:
        key, mark = row["id"], row["status"]
        if key not in known:
            faults.append(f"{key}: has a row and no order")
        elif key in marks:
            faults.append(f"{key}: has two rows")
        elif mark not in MARKS or mark == FREE:
            faults.append(f"{key}: '{mark}' is no mark")
        else:
            marks[key] = mark
            if mark == "done":
                faults += [f"{key}: is done, and its row says nothing about [{kind}]" for kind in silent(known[key], row)]
                faults += [f"{key}: is done, and its row says that [{kind}] did not run" for kind in unrun(known[key], row)]
    return {key: marks.get(key, FREE) for key in known}, faults


def unexplained(rows, marks):
    """What is neither done nor waiting, and nobody has written down why."""
    told = {row["id"] for row in rows if (row["notes"] or "").strip()}
    return [f"{key}: is {mark}, and nobody has written why" for key, mark in marks.items() if mark in ("built", "blocked", FREE) and key not in told]


def page(rows, marks, faults):
    used = [mark for mark in MARKS if mark in marks.values()]
    by_phase = {phase: Counter(mark for key, mark in marks.items() if key.startswith(f"P{phase}.")) for phase in PHASES}
    whole = Counter(marks.values())
    lines = ["# Book 3: planned and built", "", "Made by `tools/book3/handoff.py` from the work orders and the ledgers. Do not edit it: run it again.", ""]
    lines += [f"{len(marks)} pockets are ordered. " + ", ".join(f"{whole[mark]} {mark}" for mark in used) + ".", ""]
    lines += ["| Phase | Ordered | " + " | ".join(used) + " |", "| ---: |" + " ---: |" * (len(used) + 1)]
    for phase, count in by_phase.items():
        lines.append(f"| {phase} | {count.total()} | " + " | ".join(str(count[mark] or "") for mark in used) + " |")
    lines += ["", "## What the open ones need", ""]
    for mark in used:
        if mark != "done":
            keys = [key for key in sorted(marks) if marks[key] == mark]
            lines.append(f"- **{NEEDS[mark]}** ({len(keys)}): " + (", ".join(keys) if mark != FREE else spans(keys)))
    other = [(row["id"], found[1]) for row in rows if (found := DIFFERS.search(row["notes"] or ""))]
    lines += ["", "## Built differently from the order", ""] + ([f"- {key}: {text}" for key, text in sorted(other)] or ["Nobody has said so."])
    lines += ["", "## Faults", ""] + ([f"- {fault}" for fault in faults] or ["None."])
    return "\n".join(lines) + "\n"


def spans(keys):
    """P53.01, P53.02, P53.03 is P53.01 to .03."""
    runs = []
    for key in keys:
        phase, number = key[:3], int(key[4:])
        if runs and runs[-1][0] == phase and runs[-1][2] == number - 1:
            runs[-1][2] = number
        else:
            runs.append([phase, number, number])
    return ", ".join(f"{phase}.{first:02d}" + (f" to .{last:02d}" if last > first else "") for phase, first, last in runs)


def load(root):
    folder, pockets, faults, rows = root / "docs/book3", [], [], []
    for phase in PHASES:
        found = [pocket for path in sorted(folder.glob(f"phase-{phase}*.md")) for pocket in orders.parse(path, path.name)[0]]
        pockets += found
        if (count := len({pocket["id"] for pocket in found})) < orders.WHOLE:
            faults.append(f"phase {phase}: has {count} of {orders.WHOLE} work orders in this tree")
    for crew in CREWS:
        path = folder / f"ledger/s{crew:02d}.csv"
        if not path.is_file():
            faults.append(f"{path.name}: is not in this tree, so nothing its crew has built is counted")
            continue
        with path.open(newline="", encoding="utf-8", errors="replace") as lines:
            table = csv.DictReader(lines)
            if table.fieldnames != HEAD:
                faults.append(f"{path.name}: its first line must be {','.join(HEAD)}")
                continue
            for row in table:
                if len(row) != len(HEAD) or None in row.values():
                    faults.append(f"{path.name}: {row['id']} needs {len(HEAD)} fields. A comma in a field needs quotes around the field")
                rows.append(row)
    return pockets, rows, faults


def main(argv):
    if argv not in ([], ["--check"], ["--check", "--end"]):
        print(__doc__, file=sys.stderr)
        return 2
    pockets, rows, faults = load(ROOT)
    marks, wrong = compare(pockets, rows)
    faults += wrong
    if argv:
        faults += unexplained(rows, marks) if "--end" in argv else []
        print("\n".join(faults) or f"{len(marks)} pockets, no fault")
        return 1 if faults else 0
    print(page(rows, marks, faults), end="")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
