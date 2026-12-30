#!/usr/bin/env python3
"""Reads the reports of the owners (decision 35) and says of each in one word: passed, failed or waiting.

python3 tools/book3/season_reports.py <compiled title>      reads build/reports/season/, exit 0 only when all have passed
python3 tools/book3/season_reports.py --engine              prints what every writer of a report puts under `engine`

A report says ids and numbers and never a sentence, because this page is public and the story is not.
"""
import hashlib
import json
import re
import sys
from pathlib import Path
from typing import NamedTuple

ROOT = Path(__file__).resolve().parents[2]
FOLDER = ROOT / "build/reports/season"
OWNERS = {"missing": "S04", "media": "S13", "endings": "S15"}
PASSED, FAILED, WAITING = "passed", "failed", "waiting"
NAME = re.compile(r"[A-Za-z0-9][A-Za-z0-9_.:/#-]*")
PACK = re.compile(r"s\d+/e\d+\.pack")
FAULT = {"kind": str, "id": str, "episode": int, "what": str}
FIELDS = {"title": str, "hash": str, "engine": str, "seen": int, "faults": list, "numbers": dict}
# What plays a title. A phone run of an older one proves nothing about this one (decision 75).
ENGINE = ("engine/src/main", "kernel/src/main", "script/model/src/main")


class Claim(NamedTuple):
    word: str
    reasons: tuple = ()
    report: dict | None = None


class Build(NamedTuple):
    """What a report has to belong to, and how much there is to look at."""
    title: str
    hash: str
    engine: str
    episodes: int
    files: int


def is_number(value):
    """Nothing here is counted or measured below zero, and a number without an end was not measured."""
    return type(value) in (int, float) and 0 <= value <= sys.float_info.max


def once(pairs):
    """An object in which a name stands twice says two things, and only the second would be heard."""
    if len(dict(pairs)) != len(pairs):
        raise ValueError
    return dict(pairs)


def form(report):
    """What is wrong with the form of a report. A field nobody knows is wrong too: a sentence could hide in it."""
    if type(report) is not dict or set(report) != set(FIELDS):
        return f"its fields must be {', '.join(FIELDS)}"
    for key, kind in FIELDS.items():
        if type(report[key]) is not kind:
            return f"{key} is not of the right kind"
    for fault in report["faults"]:
        if type(fault) is not dict or {key: type(value) for key, value in fault.items()} != FAULT:
            return f"a fault must have {', '.join(FAULT)}"
        for key in ("kind", "id", "what"):
            if not NAME.fullmatch(fault[key]):
                return f"{key} of a fault is no plain name"
    for name, value in report["numbers"].items():
        if not NAME.fullmatch(name) or not is_number(value):
            return "numbers must be plain names with a number each"
    plain = all(NAME.fullmatch(report[key]) for key in ("title", "hash", "engine"))
    return None if plain else "title, hash and engine must be plain names"


def judge(name, text, title, build, engine):
    """[text] is what lies in the file, as bytes or decoded, or None when there is none. [build] is the hash of the title as it is now."""
    if text is None:
        return Claim(WAITING, (f"{name}: not written yet, {OWNERS.get(name, 'its owner')} writes it",))
    try:
        report = json.loads(text, object_pairs_hook=once)
    except ValueError:
        return Claim(FAILED, (f"{name}: is no JSON",))
    if wrong := form(report):
        return Claim(FAILED, (f"{name}: {wrong}",))
    if (report["title"], report["hash"]) != (title, build):
        return Claim(WAITING, (f"{name}: belongs to another build",))
    if report["engine"] != engine:
        return Claim(WAITING, (f"{name}: was made with another engine",))
    if report["seen"] < 1:
        return Claim(WAITING, (f"{name}: has looked at nothing",))
    reasons = tuple(f"{name}: episode {f['episode']}, {f['kind']} {f['id']}: {f['what']}" for f in report["faults"])
    return Claim(FAILED if reasons else PASSED, reasons, report)


def engine_of():
    """The digest of every file of the engine. A commit would not do: a new file is in none yet, and a merge changes its name and nothing else."""
    whole = hashlib.sha256()
    for place in ENGINE:
        files = sorted(file for file in (ROOT / place).rglob("*") if file.is_file())
        if not files:
            sys.exit(f"{place}: no engine here")
        for file in files:
            whole.update(f"{file.relative_to(ROOT).as_posix()} {hashlib.sha256(file.read_bytes()).hexdigest()}\n".encode())
    return whole.hexdigest()


def build_of(title):
    """index.json names every file with its digest, so its own digest stands for all."""
    text = (Path(title) / "index.json").read_bytes()
    index = json.loads(text)
    episodes = sum(PACK.fullmatch(file["path"]) is not None for file in index["files"])
    return Build(index["title"], hashlib.sha256(text).hexdigest(), engine_of(), episodes, len(index["files"]))


def text_of(name):
    file = FOLDER / f"{name}.json"
    return file.read_bytes() if file.is_file() else None


def claims(build):
    return {name: judge(name, text_of(name), *build[:3]) for name in OWNERS}


def main(argv):
    if len(argv) != 1:
        print(__doc__, file=sys.stderr)
        return 2
    if argv == ["--engine"]:
        print(engine_of())
        return 0
    found = claims(build_of(argv[0]))
    for name, claim in found.items():
        print("\n  ".join((f"{claim.word:8}{name}", *claim.reasons)))
    words = {claim.word for claim in found.values()}
    return 1 if FAILED in words else 2 if WAITING in words else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
