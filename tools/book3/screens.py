#!/usr/bin/env python3
"""Checks docs/book3/screens.toml: every tool has a line or is plain, and no line goes over docs/budgets.md.

python3 tools/book3/screens.py            says what is wrong, exit 1 if something is
python3 tools/book3/screens.py film       prints the limits of one screen
"""
import re
import sys
import tomllib
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SCREENS = "docs/book3/screens.toml"
BUDGETS = "docs/budgets.md"
KINDS = "engine/src/main/kotlin/studio/engine/vm/ToolKinds.kt"
FIELDS = {"id": str, "phase": int, "crew": str, "memory_mb": int, "decoders": int, "frame_ms": float, "battery": float, "why": str}


def megabytes(budgets, name):
    """The value for the floor device in the row called [name], or None."""
    for line in budgets.splitlines():
        cells = [cell.strip() for cell in line.strip().strip("|").split("|")]
        if cells[0] == name and len(cells) > 1 and (found := re.fullmatch(r"(\d+) MB", cells[1])):
            return int(found[1])
    return None


def kinds(source):
    """The kinds of the engine's table, with the line each stands on."""
    return re.findall(r'^\s*"([a-z_]+)" to Kind\(', source, re.M)


def faults(data, budgets, source):
    lines, plain = data.get("screen", []), data.get("plain", [])
    found = []
    ceiling = megabytes(budgets, data.get("ceiling", ""))
    floor = megabytes(budgets, data.get("plain_memory", ""))
    for key, value in (("ceiling", ceiling), ("plain_memory", floor)):
        if value is None:
            found.append(f"{key}: {BUDGETS} has no row '{data.get(key, '')}' in MB")
    for line in lines:
        name = line.get("id", "a line without an id")
        found += [f"{name}: {key} is missing or of the wrong kind" for key, kind in FIELDS.items() if type(line.get(key)) is not kind]
        memory = line.get("memory_mb", 0)
        if ceiling and memory > ceiling:
            found.append(f"{name}: {memory} MB is over the {ceiling} MB of '{data['ceiling']}'")
        if floor and memory < floor:
            found.append(f"{name}: {memory} MB is less than the chat that stays under it, {floor} MB")
    names = [line.get("id") for line in lines]
    found += [f"{name}: has two lines" for name in sorted({n for n in names + plain if n and (names + plain).count(n) > 1})]
    found += [f"{kind}: a tool without a line and not in 'plain'. Its crew says what it may take" for kind in kinds(source) if kind not in names + plain]
    return found


def main(argv):
    data = tomllib.loads((ROOT / SCREENS).read_text())
    if argv:
        for line in data["screen"]:
            if line["id"] in argv:
                print("\n".join(f"{key}: {value}" for key, value in line.items()))
        return 0
    found = faults(data, (ROOT / BUDGETS).read_text(), (ROOT / KINDS).read_text())
    print("\n".join(found) or f"{len(data['screen'])} screens and {len(data['plain'])} plain ones are in order")
    return 1 if found else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
