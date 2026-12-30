#!/usr/bin/env python3
"""Every number of the season's gate, from docs/book3/season.toml. A number that another file owns is followed there and not copied.

python3 tools/book3/season_limits.py                      prints the limits, exit 1 when a place no longer holds its number
python3 tools/book3/season_limits.py <compiled title>     holds the weights of media.json against them
"""
import re
import sys
import tomllib
from pathlib import Path

import season_reports as reports

ROOT = Path(__file__).resolve().parents[2]
SEASON = "docs/book3/season.toml"
# docs/budgets.md counts in thousands: its 15 MB are the 15000000 bytes of docs/book1/slice.toml.
UNITS = {"KB": 1000, "MB": 1_000_000, "ms": 1, "percent": 1, "": 1}
EPISODE = re.compile(r"episode_bytes_([1-9]\d*)")


def value(cell):
    """`8 MB` in bytes, `700 ms` as 700. None when the cell does not begin with a number and a unit we know."""
    found = re.match(r"([\d,]+(?:\.\d+)?) ?([A-Za-z]*)", cell)
    if not found or found[2] not in UNITS:
        return None
    return float(found[1].replace(",", "")) * UNITS[found[2]]


def follow(place, read):
    """`docs/budgets.md | Cold start to first hub frame | 1` is the first number column of that row."""
    file, row, column = (part.strip() for part in place.split("|"))
    for line in read(file).splitlines():
        cells = [cell.strip() for cell in line.strip().strip("|").split("|")]
        if cells[0] == row and len(cells) > int(column):
            return value(cells[int(column)])
    return None


def limits(data, read):
    """({name: number}, faults). A place without its number is a fault and never a zero."""
    found, faults = {}, []
    for name, entry in data.items():
        own, place = entry.get("value"), entry.get("from")
        if (own is None) == (place is None):
            faults.append(f"{name}: needs either `value` or `from`")
            continue
        if not entry.get("why") and place is None:
            faults.append(f"{name}: a number of our own needs its reason in `why`")
        number = own if place is None else follow(place, read)
        if number is None:
            faults.append(f"{name}: nothing at '{place}'")
        elif not reports.is_number(number):
            faults.append(f"{name}: {number!r} is no limit")
        else:
            found[name] = number
    return found, faults


def weigh(claim, found, episodes):
    """The claim about the weights of all [episodes]. [claim] is what season_reports says of media.json."""
    if claim.report is None:
        return claim
    weights = {int(match[1]): size for name, size in claim.report["numbers"].items() if (match := EPISODE.fullmatch(name))}
    if not weights or sorted(weights) != list(range(1, episodes + 1)):
        word = reports.FAILED if claim.word == reports.FAILED else reports.WAITING
        weighed = ", ".join(map(str, sorted(weights))) or "none"
        return reports.Claim(word, (*claim.reasons, f"media: of {episodes} episodes these have a weight: {weighed}"), claim.report)
    whole = sum(weights.values())
    measured = [(f"episode {number}", size, "episode_bytes") for number, size in sorted(weights.items())]
    measured += [(f"the mean of {len(weights)} episodes", whole / len(weights), "episode_mean_bytes"), ("the season", whole, "season_bytes")]
    heavy = tuple(f"media: {name} has {size:.0f} bytes, at most {found[key]:.0f}" for name, size, key in measured if size > found[key])
    return reports.Claim(reports.FAILED if heavy else claim.word, claim.reasons + heavy, claim.report)


def load():
    return limits(tomllib.loads((ROOT / SEASON).read_text()), lambda file: (ROOT / file).read_text())


def main(argv):
    found, faults = load()
    print("\n".join(faults or (f"{name}: {number:g}" for name, number in found.items())))
    if faults or not argv:
        return 1 if faults else 0
    build = reports.build_of(argv[0])
    claim = weigh(reports.claims(build)["media"], found, build.episodes)
    print("\n  ".join((claim.word, *claim.reasons)))
    return {reports.PASSED: 0, reports.FAILED: 1}.get(claim.word, 2)


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
