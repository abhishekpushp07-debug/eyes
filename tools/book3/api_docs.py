#!/usr/bin/env python3
"""Bring docs/engine-api.md and ADR-0006 in line with engine/api/engine.api. Only the keeper of the join runs this.

A new type is described by the first sentence of its own KDoc, a nested one without KDoc by the type it belongs to.
A top-level type without a sentence is named and nothing is written.
"""
import re, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DUMP, GUIDE, ADR = ROOT / "engine/api/engine.api", ROOT / "docs/engine-api.md", ROOT / "docs/decisions/ADR-0006-engine-api-v1.md"
MADE = {"$serializer": "Encodes and decodes this type.", "Companion": "Gives access to the serializer.",
        "DefaultImpls": "Holds the default bodies of the interface."}


def sentence(name, sources):
    last = re.split(r"[.$]", name)[-1]
    if last in MADE or name.endswith("$$serializer"):
        return MADE.get(last, MADE["$serializer"])
    kind = rf"/\*\*((?:(?!\*/).)*)\*/\s*(?:@[^\n]+\n\s*)*public [\w ]*?(?:class|interface|object) {re.escape(last)}\b"
    package = "/".join(name.split(".")[:-1])
    for path, text in sources:
        if package in path and (found := re.search(kind, text, re.S)):
            words = " ".join(re.sub(r"^\s*\*", "", line).strip() for line in found[1].splitlines()).strip()
            return re.split(r"(?<=[.!?])\s", words)[0].replace("|", "\\|")
    if "$" in last or "$" in name:
        return f"Belongs to {name.rsplit('$', 1)[0].split('.')[-1].replace('$', '.')}."
    return f"Holds the public functions of {last[:-2]}.kt." if last.endswith("Kt") else None


def main():
    names = sorted({m.replace("/", ".") for m in re.findall(r"(?m)^public [^\n]*?class (studio/engine/[^ ]+) ", DUMP.read_text())})
    guide, adr = GUIDE.read_text(), ADR.read_text()
    known = dict(re.findall(r"(?m)^\| `(studio\.engine\.[^`]+)` \| (.*) \|$", guide))
    sources = [(str(p), p.read_text()) for p in (ROOT / "engine/src/main").rglob("*.kt")]
    said = {n: known.get(n) or sentence(n, sources) for n in names}
    if silent := [n for n, words in said.items() if not words]:
        sys.exit("no KDoc: " + ", ".join(silent))
    facades = [n for n in names if n.endswith("Kt") and "$" not in n]
    own = sum("$" not in n for n in names) - len(facades)
    rows = "".join(f"| `{n}` | {said[n]} |\n" for n in names)
    guide = re.sub(r"(?:\| `studio\.engine\.[^\n]*\n)+", lambda _: rows, guide, count=1)
    guide = re.sub(r"\*\*\d+ hand-written top-level types\*\*", f"**{own} hand-written top-level types**", guide)
    guide = re.sub(r"inventory has \d+ entries", f"inventory has {len(names)} entries", guide)
    groups = {}
    for n in names:
        groups.setdefault(n.split(".")[2], []).append(n)
    lists = "\n".join(f"### {g} ({len(ns)})\n\n" + "".join(f"- `{n}`\n" for n in ns) for g, ns in sorted(groups.items()))
    adr = re.sub(r"This inventory contains \d+\.", f"This inventory contains {own}.", adr)
    adr = re.sub(r"all \d+ JVM entries", f"all {len(names)} JVM entries", adr)
    head, tail = adr.split("### ", 1)
    after = re.search(r"\n## .*", tail, re.S)
    GUIDE.write_text(guide)
    ADR.write_text(head + lists + (after[0] if after else ""))
    print(f"{own} types of our own, {len(names)} entries, {len(set(names) - set(known))} new, {len(set(known) - set(names))} gone")


if __name__ == "__main__":
    main()
