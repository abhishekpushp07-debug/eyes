#!/usr/bin/env python3
"""The debt list, dated. What missing.json names is a debt until a report of the current build no longer names it.

python3 tools/book3/season_debt.py <compiled title> --out <folder>

debt.csv names every line with the day it was first seen and the day it was paid. It stays with the owner. debt.json counts by kind in the
form of a report, and is the only part that may enter the repository. Each title has a folder of its own.
"""
import csv
import datetime
import json
import subprocess
import sys
from collections import Counter
from pathlib import Path

import season_reports as reports

COLUMNS = ("kind", "id", "episode", "what", "since", "paid", "title")
KEY = COLUMNS[:4]
OWED = "owed:"


def key(row):
    return tuple(str(row[name]) for name in KEY)


def settle(rows, faults, day, title):
    """The list of [day]. A debt that comes back is a new line, so the old one keeps its history."""
    owed = {key(fault): fault for fault in faults}
    still = [row for row in rows if not row["paid"]]
    open_rows = [row for row in still if key(row) in owed]
    paid = [{**row, "paid": day} for row in still if key(row) not in owed]
    known = {key(row) for row in open_rows}
    fresh = [dict(zip(COLUMNS, (*name, day, "", title))) for name in owed if name not in known]
    return open_rows + fresh + [row for row in rows if row["paid"]] + paid


def counts(rows):
    owed = Counter(row["kind"] for row in rows if not row["paid"])
    return {**{f"{OWED}{kind}": count for kind, count in sorted(owed.items())}, "paid": sum(1 for row in rows if row["paid"])}


def read(file, title):
    """The list as it stands. A damaged one is no empty one, and the debts of another title are not paid because this one has none."""
    if not file.is_file():
        return []
    with file.open(newline="") as lines:
        table = csv.DictReader(lines)
        names, rows = table.fieldnames, list(table)
    if names != list(COLUMNS) or any(row["title"] != title for row in rows):
        sys.exit(f"{file.name}: is damaged or belongs to another title. Nothing is written")
    return rows


def write(out, rows, report):
    out.mkdir(parents=True, exist_ok=True)
    fresh = out / "debt.csv.new"
    with fresh.open("w", newline="") as lines:
        table = csv.DictWriter(lines, COLUMNS, lineterminator="\n")
        table.writeheader()
        table.writerows(rows)
    fresh.replace(out / "debt.csv")
    counted = {**report, "report": "debt", "faults": [], "numbers": counts(rows)}
    (out / "debt.json").write_text(json.dumps(counted, indent=2) + "\n")


def public(out):
    """Whether Git would take a list in [out] into its repository. 0 says that it is ignored, as build/ is, 128 that no repository is here."""
    place = next(folder for folder in (out, *out.parents) if folder.is_dir())
    return subprocess.run(["git", "check-ignore", "-q", str(out / "debt.csv")], cwd=place, capture_output=True).returncode == 1


def run(claim, out, day):
    """Without a report of this build that has looked at everything nothing is paid and nothing is written."""
    if claim.word == reports.WAITING or claim.report is None:
        return claim.reasons[-1]
    title = claim.report["title"]
    rows = settle(read(out / "debt.csv", title), claim.report["faults"], day, title)
    write(out, rows, claim.report)
    return f"{sum(not row['paid'] for row in rows)} owed, {sum(row['paid'] == day for row in rows)} paid today"


def main(argv):
    if len(argv) != 3 or argv[1] != "--out":
        print(__doc__, file=sys.stderr)
        return 2
    out = Path(argv[2]).resolve()
    if public(out):
        sys.exit(f"{out}: lies in the repository, and debt.csv names every open thing. Take a folder outside or one that Git ignores, as build/")
    claim = reports.claims(reports.build_of(argv[0]))["missing"]
    print(run(claim, out, datetime.date.today().isoformat()))
    return 0 if claim.report and claim.word != reports.WAITING else 2


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
