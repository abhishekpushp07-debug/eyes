#!/usr/bin/env python3
"""Where the whole season stands, in three words: passed, failed, waiting.

python3 tools/book3/season_gate.py <compiled title>

Opens no app and runs no test. Each claim points at the report that proves it, in build/reports/season/, and the numbers it is held against stand in
docs/book3/season.toml. A claim without its report waits. Exit code 0 only when every claim has passed, 1 when one failed, 2 when one waits.
"""
import sys
from pathlib import Path
from typing import NamedTuple

import endings
import season_limits
import season_reports as reports
from season_reports import FAILED, PASSED, WAITING, Claim

# What each phone has to say after a whole season on it: the number, and the limit of season.toml it is held against.
PHONE = {"cold_start_ms": "cold_start_ms", "open_title_ms": "open_title_ms", "thermal_status": "thermal_status"}
# These two are held against their limits where they are measured, in tools/device. Here they must be there.
TAKEN = {"memory_mb": 0, "battery": 0}

PHONES = {
    "phone-floor": "a whole season on a weak phone",
    "phone-middle": "a whole season on a phone in between",
    "phone-reference": "a whole season on a strong phone",
}
NAMES = ("missing", "media", "endings", "campaign", *PHONES, "phone-plain", "readers", "strangers", "panel")


class Result(NamedTuple):
    name: str
    """What is claimed, in our own words."""
    text: str
    """Who can act when it waits."""
    who: str
    claim: Claim


def worst(*words):
    return next((word for word in (FAILED, WAITING) if word in words), PASSED if words else WAITING)


def hold(claim, name, most=None, least=None):
    """[claim] with its numbers held against limits. A number that is not there is not measured, and that waits."""
    if claim.report is None:
        return claim
    word, reasons = claim.word, list(claim.reasons)
    bounds = [(key, limit, True) for key, limit in (most or {}).items()] + [(key, limit, False) for key, limit in (least or {}).items()]
    for key, limit, ceiling in bounds:
        number = claim.report["numbers"].get(key)
        if number is None:
            word = worst(word, WAITING)
            reasons.append(f"{name}: {key} is not measured")
        elif (number > limit) if ceiling else (number < limit):
            word = FAILED
            reasons.append(f"{name}: {key} is {number:g}, {'at most' if ceiling else 'at least'} {limit:g}")
    return Claim(word, tuple(reasons), claim.report)


def whole(claim, name, number, things):
    """Clean is not enough: a phone that has played one episode of twelve has nothing to complain about either."""
    if claim.report is None or claim.report["seen"] >= number:
        return claim
    reason = f"{name}: has seen {claim.report['seen']} of {number:g} {things}"
    return Claim(worst(claim.word, WAITING), (*claim.reasons, reason), claim.report)


def walked(claim, found):
    """Enough seasons, nobody stuck, and robots came to every ending."""
    claim = hold(claim, "campaign", most={"stuck": found["stuck"]}, least={"seasons": found["seasons"]})
    if claim.report is None:
        return claim
    runs = {ending: claim.report["numbers"][endings.RUNS + ending] for ending in endings.ids(claim.report)}
    if not runs:
        return Claim(worst(claim.word, WAITING), (*claim.reasons, "campaign: names no ending"), claim.report)
    lost = tuple(f"campaign: no robot reached {ending}" for ending, times in runs.items() if times < 1)
    came, seasons = sum(runs.values()), claim.report["numbers"].get("seasons")
    if seasons not in (None, came) and not claim.report["faults"]:
        lost += (f"campaign: {came:g} of {seasons:g} seasons came to an ending that has a name here",)
    return Claim(FAILED if lost else claim.word, claim.reasons + lost, claim.report)


def reached(claim, found):
    """Twenty of thirty. It has failed only when those who still play and those who are not here yet could no longer change it."""
    claim = hold(claim, "panel", least={"players": 0, "ended": 0, "playing": 0})
    if claim.report is None or claim.word != PASSED:
        return claim
    numbers = claim.report["numbers"]
    ended, wanted = numbers["ended"], found["panel_ended"]
    if ended + numbers["playing"] > numbers["players"]:
        return Claim(FAILED, ("panel: counts more people than it has",), claim.report)
    if ended >= wanted:
        return claim
    hope = ended + numbers["playing"] + max(0, found["panel_people"] - numbers["players"])
    text = f"panel: {ended:g} of {numbers['players']:g} reached an ending, {wanted:g} are wanted"
    return Claim(WAITING if hope >= wanted else FAILED, (text,), claim.report)


def results(files, sheet, build, found):
    """Every claim of the gate. [files] is what the reports hold, by name, and None where there is none."""
    read = {name: reports.judge(name, files.get(name), *build[:3]) for name in NAMES}
    known = endings.ids(read["campaign"].report) if read["campaign"].report else []
    limits, hand = {key: found[limit] for key, limit in PHONE.items()}, "a person with a phone"
    season = {name: whole(read[name], name, build.episodes, "episodes") for name in (*PHONES, "phone-plain")}
    missing, media = (whole(read[name], name, build.files, "files") for name in ("missing", "media"))
    readers = whole(read["readers"], "readers", found["languages"], "languages")
    strangers = whole(read["strangers"], "strangers", found["strangers"], "people")
    return [
        Result("missing", "nothing stands for something that is still to come", "S04, and whoever makes the pictures", missing),
        Result("media", "light enough, and a plain form for everything", "S13", season_limits.weigh(media, found, build.episodes)),
        Result("endings", "every ending has a road", "S15", whole(read["endings"], "endings", len(known), "endings")),
        Result("campaign", "robots walk every road and are never stuck", "this computer: :sim:seasonCampaign", walked(read["campaign"], found)),
        Result("by-hand", "a person has reached every ending", f"{hand}, see docs/book3/endings.md", endings.judge(sheet, known, *build[:3])),
        *(Result(name, text, hand, hold(season[name], name, limits, TAKEN)) for name, text in PHONES.items()),
        Result("phone-plain", "a whole season without 3D and video", hand, season["phone-plain"]),
        Result("readers", "somebody has read all of it in each language", "a reader for each language", readers),
        Result("strangers", "strangers play it to the end, each on another phone", "the owner", strangers),
        Result("panel", "twenty of thirty strangers reach an ending", "the panel", reached(read["panel"], found)),
    ]


def load(compiled):
    """The results for a compiled title, or the faults of season.toml, which make every claim worthless."""
    found, faults = season_limits.load()
    if faults:
        return [], faults
    files = {name: reports.text_of(name) for name in NAMES}
    return results(files, endings.sheet_text(), reports.build_of(compiled), found), []


def code(found):
    return {FAILED: 1, WAITING: 2, PASSED: 0}[worst(*(result.claim.word for result in found))]


def main(argv):
    if len(argv) != 1 or not Path(argv[0]).is_dir():
        print(__doc__, file=sys.stderr)
        return 2
    found, faults = load(argv[0])
    if faults:
        print("\n".join(faults))
        return 1
    for result in found:
        print("\n  ".join((f"{result.claim.word:8}{result.name:17}{result.text}", *result.claim.reasons)))
    return code(found)


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
