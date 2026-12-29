#!/usr/bin/env python3
"""The page a person reads: where the season stands and what somebody can do about it.

python3 tools/book3/season_report.py <compiled title> [debt.json]      exit code as season_gate.py

What waits comes first, because that is what somebody can act on. It holds ids, counts, a day and our own words. No line of the story.
"""
import datetime
import json
import sys
import textwrap
from pathlib import Path

import endings
import season_gate as gate
from season_limits import EPISODE
from season_reports import FAILED, PASSED, WAITING, build_of

WIDTH = 140
MOST = 12
"""So many reasons of one claim are read. The rest is a number, and the gate itself prints them all."""


def lines_of(result):
    reasons = [line for reason in result.claim.reasons[:MOST] for line in textwrap.wrap(reason, WIDTH - 4, subsequent_indent="  ")]
    more = len(result.claim.reasons) - MOST
    return [f"- {result.text} ({result.name})", *(f"  {line}" for line in reasons), *([f"  and {more} more"] if more > 0 else [])]


def numbers_of(found):
    """Endings with their runs, and the heaviest episode. Empty as long as nobody has written them down."""
    said = {result.name: result.claim.report["numbers"] for result in found if result.claim.report}
    campaign, lines = said.get("campaign", {}), []
    for ending in endings.ids({"numbers": campaign}):
        lines.append(f"- {ending}: {campaign[endings.RUNS + ending]:g} of {campaign.get('seasons', 0):g} robot seasons")
    weights = {int(match[1]): size for name, size in said.get("media", {}).items() if (match := EPISODE.fullmatch(name))}
    if weights:
        heaviest = max(weights, key=weights.get)
        lines.append(f"- the heaviest is episode {heaviest} with {weights[heaviest] / 1e6:.1f} MB, all together {sum(weights.values()) / 1e6:.1f} MB")
    return lines


def page(found, debts, title, build, day):
    by_word = {word: [result for result in found if result.claim.word == word] for word in (WAITING, FAILED, PASSED)}
    counts = ", ".join(f"{len(by_word[word])} {word}" for word in (PASSED, FAILED, WAITING))
    text = [f"# {title}, build {build[:12]}, {day}", "", f"{gate.worst(*(result.claim.word for result in found)).upper()}: {counts}.", ""]
    if by_word[WAITING]:
        text += ["## Waits, and for whom", ""]
        for who in dict.fromkeys(result.who for result in by_word[WAITING]):
            text += [f"**{who}**", ""] + [line for result in by_word[WAITING] if result.who == who for line in lines_of(result)] + [""]
    if by_word[FAILED]:
        text += ["## Failed", ""] + [line for result in by_word[FAILED] for line in lines_of(result)] + [""]
    if by_word[PASSED]:
        text += ["## Passed", ""] + [f"- {result.text}" for result in by_word[PASSED]] + [""]
    if numbers := numbers_of(found):
        text += ["## In numbers", "", *numbers, ""]
    if debts:
        owed = ", ".join(f"{count} {kind}" for kind, count in debts["owed"].items()) or "nothing"
        text += ["## Debts", "", f"- owed: {owed}", f"- paid so far: {debts['paid']}", ""]
    return "\n".join(text)


def main(argv):
    if not 1 <= len(argv) <= 2 or not Path(argv[0]).is_dir():
        print(__doc__, file=sys.stderr)
        return 2
    found, faults = gate.load(argv[0])
    if faults:
        print("\n".join(faults))
        return 1
    debts = json.loads(Path(argv[1]).read_text()) if len(argv) == 2 else None
    print(page(found, debts, *build_of(argv[0]), datetime.date.today().isoformat()), end="")
    return gate.code(found)


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
