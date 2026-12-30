#!/usr/bin/env python3
"""What only people can find out, from the two sheets in which somebody writes it down. How to fill them in: docs/book3/endings.md

python3 tools/book3/people.py <compiled title>      prints what is open, with the line to copy for each

docs/book3/readers.csv      who has read every word in one language, and how many places in it are wrong
docs/book3/strangers.csv    who has never seen the game and has played it: 0 when he reached an ending, or the episode in which he stopped
"""
import datetime
import json
import re
import sys

import endings
import season_reports as reports
from endings import FORMS, PHONES, SHEET, SIGNS, text_of

BOOK = SHEET.parent
LANGUAGES = ("hinglish", "hindi", "english")
COUNT = re.compile("[0-9]{1,3}").fullmatch
MADE_OF = {name: FORMS[name] for name in ("title", "build", "engine", "day")}
SHEETS = {
    "readers": {**MADE_OF, "language": LANGUAGES.__contains__, "wrong": COUNT},
    "strangers": {**MADE_OF, "phone": PHONES.__contains__, "stopped": COUNT},
}


def fault(kind, name, episode, what):
    return {"kind": kind, "id": name, "episode": episode, "what": what}


def report(name, sheet, title, build, engine):
    """The report `name` of what [sheet] says of this build, or None as long as it says nothing of it. A line that nobody can read is a fault."""
    rows, wrong = endings.rows(sheet, SHEETS[name]) or ({}, {1: ["first line"]})
    faults = [fault("line", f"{name}.csv:{number}", 0, f"has_a_wrong_{fields[0].replace(' ', '_')}") for number, fields in wrong.items()]
    ours = [row for row in rows.values() if (row["title"], row["build"], row["engine"]) == (title, build[:SIGNS], engine[:SIGNS])]
    if name == "readers":
        # Whoever reads it once more has the last word on his language.
        last = {row["language"]: int(row["wrong"]) for row in ours}
        faults += [fault("language", language, 0, f"{places}_places_are_wrong") for language, places in last.items() if places]
        seen = len(last)
    else:
        faults += [fault("stranger", row["phone"], int(row["stopped"]), "has_stopped") for row in ours if int(row["stopped"])]
        # Each on another phone: three who hold the same kind show no more than one.
        seen = len({row["phone"] for row in ours if not int(row["stopped"])})
    if not ours and not faults:
        return None
    # A sheet with faults and nothing else has been looked at all the same.
    return {"report": name, "title": title, "hash": build, "engine": engine, "seen": seen or len(faults), "faults": faults, "numbers": {}}


def texts(title, build, engine):
    """What the gate reads of both sheets."""
    found = {name: report(name, text_of(BOOK / f"{name}.csv"), title, build, engine) for name in SHEETS}
    return {name: said and json.dumps(said) for name, said in found.items()}


def main(argv):
    if len(argv) != 1:
        print(__doc__, file=sys.stderr)
        return 2
    title, build, engine, *_ = reports.build_of(argv[0])
    today = datetime.date.today().isoformat()
    made_of = f"{title},{build[:SIGNS]},{engine[:SIGNS]},{today}"
    for name, text in texts(title, build, engine).items():
        claim = reports.judge(name, text, title, build, engine)
        print("\n  ".join((f"{name}: {claim.report['seen'] if claim.report else 0} for this build", *claim.reasons)))
        print(f"\nTo copy into docs/book3/{name}.csv, one line for each that is true:")
        print("\n".join(f"{made_of},{kind},0" for kind in (LANGUAGES if name == "readers" else PHONES)) + "\n")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
