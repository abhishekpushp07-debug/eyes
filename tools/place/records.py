#!/usr/bin/env python3
"""python3 tools/place/records.py <folder> <place> <tool> [licence]: where the files of a place come from, one record beside each.

A release refuses a file without a record or without a licence. Nobody can know the licence of a room that was made by hand, so without
one the record says nothing about it and the compiler goes on asking. No record enters a pack.
"""
import json
import sys
from pathlib import Path


def write(folder, name, tool, licence=""):
    place = json.loads((folder / f"{name}.json").read_text())
    shown = [picture["asset"] for stand in place["stands"] for picture in stand.get("pictures", {}).values()]
    for file in (name, *shown):
        told = {"source": "composed", "tool": tool, "licence": licence, "part_of": "" if file == name else f"assets/place/{name}.glb"}
        lines = [f"{key} = {json.dumps(value, ensure_ascii=False)}\n" for key, value in told.items() if value]
        (folder / f"{file}.asset.toml").write_text("".join(lines), "utf-8")


if __name__ == "__main__":
    if len(sys.argv) not in (4, 5):
        sys.exit(__doc__.splitlines()[0])
    write(Path(sys.argv[1]), *sys.argv[2:])
