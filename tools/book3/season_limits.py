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
# The three weights of an episode in media.json, `films_small_bytes_3`. Beside them stands `limit_films_small_bytes`.
SHARES = {"episode_bytes": "without its films", "films_small_bytes": "in small films", "films_large_bytes": "in large films"}
WEIGHT = re.compile(rf"({'|'.join(SHARES)})_([1-9]\d*)")
# From four fifths of a limit on it is said aloud, and it still passes (decision 74).
YELLOW = 80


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


def weights_of(numbers):
    """{share: {episode: bytes}} of what media.json counts."""
    weights = {share: {} for share in SHARES}
    for name, size in numbers.items():
        if match := WEIGHT.fullmatch(name):
            weights[match[1]][int(match[2])] = size
    return weights


def unweighed(numbers, weights, episodes):
    """What is missing before anything can be weighed."""
    for share, sizes in weights.items():
        # Only films may weigh nothing. An episode of 0 bytes is one that nobody has weighed.
        sizes = sizes if share != "episode_bytes" else {number: size for number, size in sizes.items() if size}
        if not sizes or sorted(sizes) != list(range(1, episodes + 1)):
            yield f"media: of {episodes} episodes these have a weight {SHARES[share]}: {', '.join(map(str, sorted(sizes))) or 'none'}"
        if f"limit_{share}" not in numbers:
            yield f"media: does not say what an episode may weigh {SHARES[share]}"


def weigh(claim, found, episodes):
    """The claim about the weights of all [episodes]. [claim] is what season_reports says of media.json. A weight near its limit is yellow and passes."""
    if claim.report is None:
        return claim
    numbers = claim.report["numbers"]
    weights = weights_of(numbers)
    if missing := tuple(unweighed(numbers, weights, episodes)):
        return reports.Claim(reports.FAILED if claim.word == reports.FAILED else reports.WAITING, claim.reasons + missing, claim.report)
    limit = {share: numbers[f"limit_{share}"] for share in SHARES}
    red = [f"media: allows {limit[share]:.0f} bytes {words}, season.toml {found[share]:.0f}" for share, words in SHARES.items() if limit[share] != found[share]]
    measured = [(f"episode {number}", size, SHARES[share], limit[share]) for share, sizes in weights.items() for number, size in sorted(sizes.items())]
    own = weights["episode_bytes"].values()
    measured.append((f"the mean of {episodes} episodes", sum(own) / episodes, SHARES["episode_bytes"], found["episode_mean_bytes"]))
    red += [f"media: {name} has {size:.0f} bytes {words}, at most {most:.0f}" for name, size, words, most in measured if size > most]
    yellow = [f"media: yellow, {name} has {size:.0f} of {most:.0f} bytes {words}" for name, size, words, most in measured if YELLOW * most <= 100 * size <= 100 * most]
    return reports.Claim(reports.FAILED if red else claim.word, (*claim.reasons, *red, *yellow), claim.report)


def load():
    return limits(tomllib.loads((ROOT / SEASON).read_text()), lambda file: (ROOT / file).read_text())


def main(argv):
    found, faults = load()
    print("\n".join(faults or (f"{name}: {number:.12g}" for name, number in found.items())))
    if faults or not argv:
        return 1 if faults else 0
    build = reports.build_of(argv[0])
    claim = weigh(reports.claims(build)["media"], found, build.episodes)
    print("\n  ".join((claim.word, *claim.reasons)))
    return {reports.PASSED: 0, reports.FAILED: 1}.get(claim.word, 2)


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
