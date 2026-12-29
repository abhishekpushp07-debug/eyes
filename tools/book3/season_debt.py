#!/usr/bin/env python3
"""The debt list, dated. What missing.json names is a debt until a report of the current build no longer names it.

python3 tools/book3/season_debt.py <compiled title> --out <folder>

debt.csv names every line with the day it was first seen and the day it was paid. It stays with the owner. debt.json counts by kind,
and is the only part that may enter the repository.
"""
import csv
import datetime
import json
import sys
from collections import Counter
from pathlib import Path

import season_reports as reports

COLUMNS = ("kind", "id", "episode", "what", "since", "paid")
KEY = COLUMNS[:4]


def key(row):
    return tuple(str(row[name]) for name in KEY)


def settle(rows, faults, day):
    """The list of [day]. A debt that comes back is a new line, so the old one keeps its history."""
    owed = {key(fault): fault for fault in faults}
    still = [row for row in rows if not row["paid"]]
    open_rows = [row for row in still if key(row) in owed]
    paid = [{**row, "paid": day} for row in still if key(row) not in owed]
    known = {key(row) for row in open_rows}
    fresh = [dict(zip(COLUMNS, (*name, day, ""))) for name in owed if name not in known]
    return open_rows + fresh + [row for row in rows if row["paid"]] + paid


def counts(rows):
    owed = Counter(row["kind"] for row in rows if not row["paid"])
    return {"owed": dict(sorted(owed.items())), "paid": sum(1 for row in rows if row["paid"])}


def read(file):
    if not file.is_file():
        return []
    with file.open(newline="") as lines:
        return list(csv.DictReader(lines))


def write(out, rows):
    out.mkdir(parents=True, exist_ok=True)
    with (out / "debt.csv").open("w", newline="") as lines:
        table = csv.DictWriter(lines, COLUMNS, lineterminator="\n")
        table.writeheader()
        table.writerows(rows)
    (out / "debt.json").write_text(json.dumps(counts(rows), indent=2) + "\n")


def run(claim, out, day):
    """Without a report of this build nothing is paid and nothing is written."""
    if claim.report is None:
        return claim.reasons[0]
    rows = settle(read(out / "debt.csv"), claim.report["faults"], day)
    write(out, rows)
    return f"{sum(not row['paid'] for row in rows)} owed, {sum(row['paid'] == day for row in rows)} paid today"


def main(argv):
    if len(argv) != 3 or argv[1] != "--out":
        print(__doc__, file=sys.stderr)
        return 2
    claim = reports.claims(reports.FOLDER, *reports.build_of(argv[0]))["missing"]
    print(run(claim, Path(argv[2]), datetime.date.today().isoformat()))
    return 0 if claim.report else 2


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
