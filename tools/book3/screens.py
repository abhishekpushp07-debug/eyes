#!/usr/bin/env python3
"""Checks docs/book3/screens.toml: every tool and every new app has a line or is plain, and no line goes over docs/budgets.md.

python3 tools/book3/screens.py            says what is wrong, exit 1 if something is
python3 tools/book3/screens.py film       prints the limits of one screen
"""
import re
import sys
import tomllib
from pathlib import Path

from season_reports import is_number

ROOT = Path(__file__).resolve().parents[2]
SCREENS = "docs/book3/screens.toml"
BUDGETS = "docs/budgets.md"
KINDS = "engine/src/main/kotlin/studio/engine/vm/ToolKinds.kt"
WIRING = "app/src/main/kotlin/studio/app/book3"
CREWS = "docs/book3/CREWS.md"
IMPORT = re.compile(r"^import studio\.(apps|surfaces)\.(\w+)\.(?:\w+\.)*(\w+)$", re.M)
FIELDS = {"id": str, "phase": int, "crew": str, "memory_mb": int, "decoders": int, "frame_ms": float, "battery": float, "why": str}


def megabytes(budgets, name):
    """The value for the floor device in the row called [name], or None."""
    for line in budgets.splitlines():
        cells = [cell.strip() for cell in line.strip().strip("|").split("|")]
        if cells[0] == name and len(cells) > 1 and (found := re.fullmatch(r"(\d+) MB", cells[1])):
            return int(found[1])
    return None


def kinds(source):
    """The kinds of the engine's table."""
    return re.findall(r'^\s*"([a-z_]+)" to Kind\(', source, re.M)


def brought(wiring, page):
    """([apps that a phase brings], {app or tool: its crew}) by package, from {"58": the text of P58Wiring.kt} and the table of CREWS.md."""
    crew = {phase: who for who, phases in re.findall(r"^\| (S\d\d) \| ([^|]*)", page, re.M) for phase in re.findall(r"\d\d", phases)}
    apps, owner = [], {}
    for phase, text in wiring.items():
        for kind, name, what in IMPORT.findall(text):
            owner[name] = crew.get(phase)
            if kind == "apps" and what.endswith(("App", "Plugin")):
                apps.append(name)
    return apps, owner


def faults(data, budgets, source, wiring, page):
    lines, plain = data.get("screen", []), data.get("plain", [])
    tools, (apps, owner) = kinds(source), brought(wiring, page)
    found = [] if tools else [f"{KINDS}: holds no tool in a form that is read here"]
    ceiling = megabytes(budgets, data.get("ceiling", ""))
    floor = megabytes(budgets, data.get("plain_memory", ""))
    for key, value in (("ceiling", ceiling), ("plain_memory", floor)):
        if value is None:
            found.append(f"{key}: {BUDGETS} has no row '{data.get(key, '')}' in MB")
    for line in lines:
        name = line.get("id", "a line without an id")
        found += [f"{name}: {key} is missing or of the wrong kind" for key, kind in FIELDS.items() if type(line.get(key)) is not kind]
        found += [f"{name}: {key} is no limit" for key, value in line.items() if type(value) is float and not is_number(value)]
        memory = line.get("memory_mb", 0)
        if ceiling and memory > ceiling:
            found.append(f"{name}: {memory} MB is over the {ceiling} MB of '{data['ceiling']}'")
        if floor and memory < floor:
            found.append(f"{name}: {memory} MB is less than the chat that stays under it, {floor} MB")
    names = [line.get("id") for line in lines]
    found += [f"{name}: has two lines" for name in sorted({n for n in names + plain if n and (names + plain).count(n) > 1})]
    bare = [name for name in dict.fromkeys(tools + apps) if name not in names + plain]
    return found + [f"{name}: has no line and is not in 'plain'. {owner.get(name) or 'Its crew'} says what it may take" for name in bare]


def load(root):
    """What [faults] asks for, from the tree."""
    budgets, source, page = ((root / name).read_text(encoding="utf-8") for name in (BUDGETS, KINDS, CREWS))
    wiring = {file.name[1:3]: file.read_text(encoding="utf-8") for file in sorted((root / WIRING).glob("P??Wiring.kt"))}
    return tomllib.loads((root / SCREENS).read_text(encoding="utf-8")), budgets, source, wiring, page


def main(argv):
    data, *others = load(ROOT)
    if argv:
        lines = [line for line in data["screen"] if line["id"] in argv]
        print("\n".join(f"{key}: {value}" for line in lines for key, value in line.items()) or f"{SCREENS} has no line for it")
        return 0 if lines else 1
    found = faults(data, *others)
    print("\n".join(found) or f"{len(data['screen'])} screens and {len(data['plain'])} plain ones are in order")
    return 1 if found else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
