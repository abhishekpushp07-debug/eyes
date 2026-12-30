#!/usr/bin/env python3
"""Which endings has a person reached with this build? How to fill in the sheet: docs/book3/endings.md

python3 tools/book3/endings.py <compiled title>      prints what is open, with the line to copy for each ending

The endings themselves come from campaign.json, where the robots name every one of them, also one that nobody reached.
"""
import csv
import datetime
import re
import sys
from pathlib import Path

import season_reports as reports

SHEET = Path(__file__).resolve().parents[2] / "docs/book3/endings.csv"
RUNS = "ending:"
SIGNS = 12  # so many of a build and of an engine stand in the sheet
SHORT = re.compile(f"[0-9a-f]{{{SIGNS}}}").fullmatch
PHONES = ("floor", "middle", "reference")


def is_day(text):
    """A day that has been. One more is free: the phone may lie east of this computer."""
    try:
        day = datetime.date.fromisoformat(text)
    except ValueError:
        return False
    return day.isoformat() == text and day <= datetime.date.today() + datetime.timedelta(days=1)


# The fields of the sheet in their order. A sentence fits into none of them, so what a person thought can never reach this public place.
FORMS = {
    "title": reports.NAME.fullmatch,
    "ending": reports.NAME.fullmatch,
    "build": SHORT,
    "engine": SHORT,
    "day": is_day,
    "phone": PHONES.__contains__,
    "note": re.compile("[0-9]{1,4}").fullmatch,
}
HEAD = list(FORMS)


def ids(campaign):
    """The endings of the title, in the order of the robots' report."""
    return [name.removeprefix(RUNS) for name in campaign["numbers"] if name.startswith(RUNS)]


def text_of(sheet):
    """What is no UTF-8 fits into no field, so the line is named and not the file dropped. A sheet that is gone has no first line."""
    return sheet.read_text(encoding="utf-8", errors="replace") if sheet.is_file() else ""


def rows(sheet, forms):
    """({number of a line: row}, {number of a wrong line: its fields that do not fit into [forms]}), or None for a sheet with another first line.
    A field that is wrong is named and never quoted: it may hold what must not be printed."""
    lines, good, wrong = list(csv.reader(sheet.splitlines())), {}, {}
    if lines[:1] != [list(forms)]:
        return None
    for number, line in enumerate(lines[1:], 2):
        row = dict(zip(forms, line))
        bad = [name for name, fits in forms.items() if not fits(row.get(name, ""))]
        if bad or len(line) != len(forms):
            wrong[number] = bad or ["too many fields"]
        else:
            good[number] = row
    return good, wrong


def judge(sheet, known, title, build, engine):
    """The claim that somebody has reached each of the [known] endings. [sheet] is the text of endings.csv."""
    read = rows(sheet, FORMS)
    if read is None:
        return reports.Claim(reports.FAILED, (f"endings.csv: its first line must be {','.join(FORMS)}",))
    good, bad = read
    wrong = {number: ", ".join(fields) for number, fields in bad.items()}
    ours = [(number, row) for number, row in good.items() if row["title"] == title]
    wrong |= {number: f"{title} has no ending {row['ending']}" for number, row in ours if known and row["ending"] not in known}
    reached = {row["ending"] for _, row in ours if (row["build"], row["engine"]) == (build[:SIGNS], engine[:SIGNS])}
    wrong = [f"endings.csv, line {number}: {wrong[number]}" for number in sorted(wrong)]
    if wrong:
        return reports.Claim(reports.FAILED, tuple(wrong))
    open_ones = tuple(f"endings: nobody has reached {ending} with this build" for ending in known if ending not in reached)
    if not known:
        open_ones = ("endings: the robots have named none yet",)
    return reports.Claim(reports.WAITING if open_ones else reports.PASSED, open_ones)


def main(argv):
    if len(argv) != 1:
        print(__doc__, file=sys.stderr)
        return 2
    title, build, engine, *_ = reports.build_of(argv[0])
    campaign = reports.judge("campaign", reports.text_of("campaign"), title, build, engine)
    known = ids(campaign.report) if campaign.report else []
    claim = judge(text_of(SHEET), known, title, build, engine)
    print("\n  ".join((claim.word, *claim.reasons)))
    today = datetime.date.today().isoformat()
    if claim.word == reports.WAITING and known:
        print("\nTo copy into docs/book3/endings.csv, one line for each ending you have reached:")
        print("\n".join(f"{title},{ending},{build[:SIGNS]},{engine[:SIGNS]},{today},floor,0" for ending in known))
    return {reports.PASSED: 0, reports.FAILED: 1}.get(claim.word, 2)


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
