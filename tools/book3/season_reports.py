#!/usr/bin/env python3
"""Reads the reports of the owners (decision 35) and says of each in one word: passed, failed or waiting.

python3 tools/book3/season_reports.py <compiled title>      reads build/reports/season/, exit 0 only when all have passed
python3 tools/book3/season_reports.py --engine              prints what every writer of a report puts under `engine`

A report says ids and numbers and never a sentence, because this page is public and the story is not.
"""
import gzip
import hashlib
import json
import re
import sys
from pathlib import Path
from typing import NamedTuple

ROOT = Path(__file__).resolve().parents[2]
FOLDER = ROOT / "build/reports/season"
OWNERS = {"missing": "S04", "media": "S13", "endings": "S15"}
# Who reads that a report is not there wants to know what brings it.
RUN = "tools/device/season-run.sh"
WRITERS = {**dict.fromkeys(OWNERS, "./gradlew :script:cli:seasonReports -Pstudio.title={title}"),
           "campaign": "./gradlew :sim:seasonCampaign -Pstudio.title={title}",
           **{f"phone-{tier}": f"{RUN} {tier} {{title}}" for tier in ("floor", "middle", "reference")}, "phone-plain": f"{RUN} floor {{title}} --plain",
           "readers": "a line in docs/book3/readers.csv", "strangers": "a line in docs/book3/strangers.csv"}
OF_FILES = ("missing", "media")
NOTHING = {"endings": ", the title has no book/endings.toml that can be read"}
PASSED, FAILED, WAITING = "passed", "failed", "waiting"
NAME = re.compile(r"[A-Za-z0-9][A-Za-z0-9_.:/#-]*")
PACK = re.compile(r"s\d+/e\d+\.pack")
FAULT = {"kind": str, "id": str, "episode": int, "what": str}
LONG = 40  # A plain name can still be a sentence with its words tied together. Longer than this it is not printed.
# `report` is the name of the claim it proves: a file is copied or saved under another name in a moment.
FIELDS = {"report": str, "title": str, "hash": str, "engine": str, "seen": int, "faults": list, "numbers": dict}
# What plays a title. A phone run of an older one proves nothing about this one (decision 75).
ENGINE = ("engine/src/main", "kernel/src/main", "script/model/src/main")


# STPK and the number of the format stand before the packed JSON (PackHeader.kt).
HEAD = 5
RELEASE_MARKS = ("release", "contentHash")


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
            if not NAME.fullmatch(fault[key]) or key != "id" and len(fault[key]) > LONG:
                return f"{key} of a fault is no plain name"
    for name, value in report["numbers"].items():
        if not NAME.fullmatch(name) or not is_number(value):
            return "numbers must be plain names with a number each"
    plain = all(NAME.fullmatch(report[key]) for key in ("title", "hash", "engine"))
    return None if plain else "title, hash and engine must be plain names"


def judge(name, text, title, build, engine):
    """[text] is what lies in the file, as bytes or decoded, or None when there is none. [build] is the hash of the title as it is now."""
    if text is None:
        return Claim(WAITING, (f"{name}: not written yet, {WRITERS.get(name, 'its owner').format(title=title)} writes it",))
    try:
        report = json.loads(text, object_pairs_hook=once)
    except ValueError:
        return Claim(FAILED, (f"{name}: is no JSON",))
    if wrong := form(report):
        return Claim(FAILED, (f"{name}: {wrong}",))
    if report["report"] != name:
        return Claim(FAILED, (f"{name}: does not say that it is the report `{name}`",))
    if (report["title"], report["hash"]) != (title, build):
        return Claim(WAITING, (f"{name}: belongs to another build",))
    if report["engine"] != engine:
        return Claim(WAITING, (f"{name}: was made with another engine",))
    if report["seen"] < 1:
        return Claim(WAITING, (f"{name}: has looked at nothing{NOTHING.get(name, '')}",))
    reasons = tuple(f"{name}: {where(f['episode'])}, {f['kind']} {shown(f['id'])}: {f['what'].replace('_', ' ')}" for f in report["faults"])
    return Claim(FAILED if reasons else PASSED, reasons, report)


def where(episode):
    """What belongs to no episode is said to belong to episode 0."""
    return f"episode {episode}" if episode else "the whole title"


def shown(name):
    return name if len(name) <= LONG else "with a long name"


def whole(claim, name, number, things, more=False):
    """Clean is not enough: a phone that has played one episode of twelve has nothing to complain about either. And whoever has
    seen what is not there has looked at something else. Only of people there may be [more]."""
    if claim.report is None or claim.report["seen"] == number or more and claim.report["seen"] > number:
        return claim
    reason = f"{name}: has seen {claim.report['seen']} of {number:g} {things}"
    return Claim(FAILED if claim.word == FAILED else WAITING, (*claim.reasons, reason), claim.report)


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


def index_of(title):
    """(text of index.json, title, {path: bytes}). Whatever is not as the index says ends here: nothing can be said of such a folder."""
    place = Path(title)
    try:
        text = (place / "index.json").read_bytes()
        index = json.loads(text)
        name, listed = index["title"], {file["path"]: (file["size"], file["sha256"]) for file in index["files"]}
    except (OSError, ValueError, KeyError, TypeError):
        sys.exit(f"{place.name}: its index.json is not there or damaged. Compile the title again")
    files = {path: (place / path).read_bytes() if (place / path).is_file() else b"" for path in listed}
    for path, data in files.items():
        if (len(data), hashlib.sha256(data).hexdigest()) != listed[path]:
            sys.exit(f"{place.name}: {path} is not the file that index.json names. Compile the title again")
    return text, name, files


def build_of(title):
    """index.json names every file with its digest, so its own digest stands for all, as long as each file is the one it names."""
    text, name, files = index_of(title)
    return Build(name, hashlib.sha256(text).hexdigest(), engine_of(), sum(map(bool, map(PACK.fullmatch, files))), len(files))


def story_of(title):
    """What each file tells. A pack for the players says of itself that it is a release, so its bytes are others, and all the rest of it has to be the same."""
    told = index_of(title)[2]
    for path, data in told.items():
        if path.endswith(".pack"):
            pack = json.loads(gzip.decompress(data[HEAD:]))
            for part in (pack, pack.get("header", {})):
                for mark in RELEASE_MARKS:
                    part.pop(mark, None)
            told[path] = pack
    return told


def text_of(name):
    file = FOLDER / f"{name}.json"
    return file.read_bytes() if file.is_file() else None


def claims(build):
    """Who asks for these must not take a part for the whole: what is not looked at is neither in order nor paid."""
    found = {name: judge(name, text_of(name), *build[:3]) for name in OWNERS}
    return {**found, **{name: whole(found[name], name, build.files, "files") for name in OF_FILES}}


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
