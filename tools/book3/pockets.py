#!/usr/bin/env python3
"""The index of Book 3: reads docs/book3/phase-NN.md, checks the orders, writes docs/book3/pockets.json.
What was promised to a phase after its 25 is numbered on, P63.26, on a page of its own: phase-63-forms.md.

    pockets.py           the keeper of the join, on book3/joined: check, and write the phases without an error
    pockets.py --check   everybody: write nothing, exit 1 when an order is wrong or the index is stale
"""
import json
import re
import subprocess
import sys
from collections import Counter
from graphlib import CycleError, TopologicalSorter
from itertools import combinations
from pathlib import Path

BASE = "ebf49261a"  # Book 3 opened here. A path that this commit does not hold is a new file.
WHOLE, MOST_FILES = 25, 6
CLOSING = (24, 25)  # the player's walk and the gate
KOTLIN, PYTHON = ("a `Test.kt`", r".+/.*Test\.kt"), ("a `test_*.py`", r".+/test_\w+\.py")
TESTED = {"JVM": KOTLIN, "SIM": KOTLIN, "TOOL": PYTHON}  # tools/book3/tooltests.sh runs the last kind
KINDS = ("JVM", "SHOT", "SIM", "BUILD", "TOOL", "DOC", "DEV", "LIVE", "STORY")
ID = r"P\d\d\.\d\d"
# Orders are written by people: the module may be missing, and words may stand beside the numbers.
KIND = rf"\[(?:{'|'.join(KINDS)})\] "
HEAD = re.compile(rf"## ({ID}) (?:\[([A-Z]+)\] )?(?:([:a-z][\w:/.,-]*(?: [:a-z][\w:/.,-]*)*): )?(\S.*)")


def part_of(key):
    """The phase, and whether this stands above its 25. A fault in one of the two leaves the other in the index."""
    return int(key[1:3]), int(key[4:]) > WHOLE


def called(part):
    return f"{part[0]} above {WHOLE}" if part[1] else str(part[0])


def written(text):
    """(number, line). What some crews write on one line comes out as the lines that the others write."""
    for number, line in enumerate(text.splitlines(), 1):
        if re.match(r"Builder |Depends on", line):
            line = re.sub(r" (?=Depends on\b|Files:)", "\n", line)
        line = re.sub(rf"\bDone when: (?={KIND})", "\nDone when:\n- ", line)
        for part in re.sub(rf" · (?={KIND})", "\n- ", line).split("\n"):
            yield number, part.rstrip()


def parse(path, name):
    """The pockets of one phase file, and what is malformed in it as `file:line: message`."""
    pockets, wrong, seen = [], [], set()
    phase, pocket, part, code, before = int(path.stem[6:8]), None, None, False, ""
    for number, line in written(path.read_text(encoding="utf-8")):
        def bad(text):
            wrong.append(f"{name}:{number}: {text}")

        if line.startswith("```"):
            code = not code
        elif code:
            continue
        elif line.startswith("## "):
            pocket = part = None
            head = HEAD.fullmatch(line)
            if head:
                key, tier, module, title = head.groups()
                pocket = {"id": key, "phase": phase, "title": title, "tier": tier or "S", "module": module or "",
                          "deps": [], "files": [], "tests": [], "checks": []}
                if int(key[1:3]) != phase or key.endswith("00") or key in seen:
                    bad(f"{key} is here twice, or is no number of phase {phase}")
                    continue
                seen.add(key)
                pockets.append(pocket)
            elif re.match(r"## P?\d", line):
                bad("a pocket begins `## P52.07 [U] :module: Title`")
        elif pocket is None:
            continue
        elif line.startswith("Depends on"):
            earlier = [p["id"] for p in pockets[:-1]] if re.search(r"\ball (before|above|earlier)\b", line) else []
            pocket["deps"] = [d for d in dict.fromkeys(re.findall(ID, line) + earlier) if d != pocket["id"]]
        elif re.match(rf"- {KIND}\S", line):
            part = "Done when:"
            pocket["checks"].append({"kind": line[3 : line.index("]")], "text": line.split("] ", 1)[1]})
        elif line.startswith("Files:") or (part == "Files:" and line.startswith("- ")):
            part = "Files:"
            # Words without a path are a note to the builder. A bare name after a path lies in the same folder.
            files = re.findall(r"`([^`\s]+\.\w+|[^`\s]+/\S*)`", line)
            folder = files[0].rpartition("/")[0] if files else ""
            files = [f if "/" in f or not folder else f"{folder}/{f}" for f in files]
            pocket["files"] += [f for f in files if "..." not in f]
        elif line == "Done when:":
            part = line
        elif part == "Done when:" and line.startswith("- "):
            bad(f"a check is `- [KIND] text`, KIND one of {' '.join(KINDS)}")
        elif part == "Done when:" and line and before and pocket["checks"]:
            pocket["checks"][-1]["text"] += " " + line.strip()
        elif line:
            part = None
        before = line
    for pocket in pockets:
        named = re.findall(r"[\w./-]+/\w+Test\.kt", " ".join(check["text"] for check in pocket["checks"]))
        pocket["files"] += [f for f in dict.fromkeys(named) if "..." not in f and f not in pocket["files"]]
        pocket["tests"] = sorted(set(re.findall(r"(\w+Test)\.kt", " ".join(pocket["files"]))))
    return pockets, wrong


def needs_file(pocket):
    kinds = {check["kind"] for check in pocket["checks"]} | {pocket["tier"]}
    return not kinds & {"STORY", "LIVE"} and int(pocket["id"][-2:]) not in CLOSING


def ancestors(pockets):
    """Everything each pocket stands on, directly or not. Raises CycleError."""
    deps = {p["id"]: p["deps"] for p in pockets}
    under = {}
    for key in TopologicalSorter(deps).static_order():
        direct = deps.get(key, ())
        under[key] = set(direct).union(*(under[d] for d in direct))
    return under


def review(pockets, older, base):
    """({error: its parts}, warnings) between pockets. A phase only warns until it has 25 pockets."""
    errors, warnings = {}, []
    count = Counter(p["phase"] for p in pockets if not part_of(p["id"])[1])
    ids = {p["id"] for p in pockets} | set(older)

    def say(text, *parts):
        if all(later or count[phase] == WHOLE for phase, later in parts):
            errors[text] = parts
        else:
            warnings.append(text)

    for phase, size in sorted(count.items()):
        if size != WHOLE:
            warnings.append(f"phase {phase} has {size} of {WHOLE} pockets")
    for p in pockets:
        key, phase = p["id"], part_of(p["id"])
        before = f"{key[:4]}{int(key[4:]) - 1:02d}"
        if phase[1] and int(key[4:]) > WHOLE + 1 and before not in ids:
            say(f"phase {phase[0]} goes on after {WHOLE} with {key}, but {before} is missing", phase)
        for dep in p["deps"]:
            target, part = int(dep[1:3]), int(dep[4:])
            if dep in ids:
                continue
            if 26 <= target <= 50 and 1 <= part <= WHOLE:
                warnings.append(f"{key} needs {dep} of Book 2, which is not in this tree: it cannot be done before that"
                                " joins. Runs it without? Then name it under Stands on")
            elif 51 <= target <= 75 and 1 <= part <= WHOLE and count[target] != WHOLE:
                warnings.append(f"{key} needs {dep}, which phase {target} has not written yet")
            else:
                say(f"{key} needs {dep}, which does not exist", phase)
        if len(p["files"]) > MOST_FILES:
            say(f"{key} has {len(p['files'])} files, at most {MOST_FILES}", phase)
        if not p["files"] and needs_file(p):
            say(f"{key} has no file: name whole paths, one with `...` does not count", phase)
        for number, check in enumerate(p["checks"], 1):
            name, path = TESTED.get(check["kind"], ("", ""))
            if name and not any(re.fullmatch(path, file) for file in p["files"]):
                say(f"{key} check {number} [{check['kind']}] names no test file, the whole path of {name}", phase)
        if not p["checks"]:
            say(f"{key} has no check", phase)
    under = None
    while under is None:
        try:
            under = ancestors(pockets)
        except CycleError as cycle:
            ring = {part_of(key) for key in cycle.args[1]}
            errors["a circle of pockets: " + " -> ".join(cycle.args[1])] = ring
            pockets = [p for p in pockets if part_of(p["id"]) not in ring]
    makers = {}
    for p in pockets:
        for file in dict.fromkeys(p["files"]):
            if base is not None and file not in base:
                makers.setdefault(file, []).append(p)
    for file, claims in sorted(makers.items()):
        for a, b in combinations(claims, 2):
            if a["id"] not in under[b["id"]] and b["id"] not in under[a["id"]]:
                say(f"{a['id']} and {b['id']} both make {file}: let one depend on the other, or cut the file",
                    part_of(a["id"]), part_of(b["id"]))
    return errors, warnings


def base_files(root):
    listing = subprocess.run(["git", "ls-tree", "-rz", "--name-only", BASE], cwd=root, capture_output=True, text=True)
    return set(listing.stdout.split("\0")) if listing.returncode == 0 else None


def run(root, check):
    folder = root / "docs/book3"
    pockets, errors = [], {}
    for path in sorted(folder.glob("phase-[0-9][0-9]*.md"), key=lambda path: path.stem):
        found, wrong = parse(path, path.relative_to(root).as_posix())
        later = len(path.stem) > len("phase-NN")
        if later and not found:
            continue  # a report or a walk, no page of orders
        known = {p["id"] for p in pockets}
        wrong += [f"{path.name}: {p['id']} stands on an earlier page too" for p in found if p["id"] in known]
        pockets += [p for p in found if p["id"] not in known]
        errors.update(dict.fromkeys(wrong, ((int(path.stem[6:8]), later),)))
    pockets.sort(key=lambda p: p["id"])
    older = [p["id"] for index in sorted(root.glob("docs/book[12]/pockets.json"))
             for p in json.loads(index.read_text(encoding="utf-8"))]
    base = base_files(root)
    more, warnings = review(pockets, older, base)
    errors.update(more)
    left = {part for parts in errors.values() for part in parts}
    clean = [p for p in pockets if not left & {part_of(p["id"]), (p["phase"], False)}]
    if base is None:
        warnings.append(f"commit {BASE} is not in this clone: files made twice were not looked for")
    index = folder / "pockets.json"
    text = json.dumps(clean, ensure_ascii=False, indent=1) + "\n"
    if not check and (clean or index.is_file()):  # an old index may not keep a phase that is wrong now
        index.write_text(text, encoding="utf-8")
    elif check and (not index.is_file() or index.read_text(encoding="utf-8") != text):
        errors["docs/book3/pockets.json is stale. On a crew branch that is right: only the keeper writes it"] = ()
    for level, lines in (("warning", warnings), ("ERROR", errors)):
        for line in lines:
            print(f"{level}: {line}")
    if left:
        print("not in the index until their orders are right: phase " + ", ".join(map(called, sorted(left))))
    print(f"{len(pockets)} pockets, {len(warnings)} warnings, {len(errors)} errors")
    return int(bool(errors))


if __name__ == "__main__":
    if sys.argv[1:] not in ([], ["--check"]):
        sys.exit(__doc__)
    sys.exit(run(Path(__file__).resolve().parents[2], bool(sys.argv[1:])))
