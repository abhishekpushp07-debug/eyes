#!/usr/bin/env python3
"""What a whole season takes from one phone: start-up, memory, heat, battery.

tools/device/season-run.sh plays the season through this file, with the words that stand in season_run.py. Before and after each episode the phone is asked.
The highest value of the season is held against its limit, and the episode in which it stood is named. A field that a phone does not report is "not
measured", never a zero. A cable charges the phone, so the battery needs adb over Wi-Fi. When everything is measured or something has failed,
build/reports/season/phone-<tier>.json is written for tools/book3/season_gate.py, and phone-plain.json by a run with --plain. Exit code as in season_run.py.
"""
import json
import re
import sys
import time
import tomllib
from contextlib import contextmanager

import screen_health
import season_run
from season_limits import ROOT, SEASON, UNITS, limits
from season_reports import FAILED, FOLDER, PASSED

UNKNOWN = "not measured"
STARTUP = ("cold_start_ms", "open_title_ms")
# The columns of docs/budgets.md. Nobody has set a number for a phone in between, so it has to keep the one of the weak phone.
COLUMN = {"floor": 1, "middle": 1, "reference": 2}
REPORTS = {**{name: screen_health.REPORTS[name] for name in ("memory", "battery")}, "heat": ("dumpsys", "thermalservice")}
HEAT = re.compile(r"^\s*Thermal Status: (\d+)\s*$", re.M)
TOTAL = re.compile(r"^TotalTime: (\d+)\s*$", re.M)
SINCE = re.compile(r"^\d+\.\d+$", re.M)
READY = re.compile(r"^\s*(\d+\.\d+) .*\bStudio\s*: title ready\s*$", re.M)
READY_SECONDS, PAUSE, TEN_MINUTES = 20, 0.5, 600


def bounds(tier):
    """The limit of each number on this phone. Each has its owner: budgets.md, season.toml or screens.toml."""
    read = lambda file: (ROOT / file).read_text(encoding="utf-8")
    season, screens = tomllib.loads(read(SEASON)), tomllib.loads(read("docs/book3/screens.toml"))
    places = {name: season[name]["from"].rpartition("|")[0] for name in STARTUP} | {"memory_mb": f"docs/budgets.md | {screens['ceiling']} "}
    owned = {name: {"from": f"{place}| {COLUMN[tier]}"} for name, place in places.items()}
    found, faults = limits({**owned, "thermal_status": season["thermal_status"]}, read)
    if faults:
        raise RuntimeError("\n".join(faults))
    # No episode may draw more in ten minutes than the hungriest screen.
    battery = max(line["battery"] for line in screens["screen"])
    return {**found, "memory_mb": found["memory_mb"] / UNITS["MB"], "battery": battery}


def heat(text):
    """0 is cool, 3 is when the phone slows down. A status that somebody has set by hand says nothing."""
    return None if "IsStatusOverride: true" in text else screen_health.only(HEAT, text)


def startup(adb, wait=time.sleep, clock=time.monotonic):
    """(first frame of a cold start, title open) in milliseconds."""
    package = season_run.PACKAGE
    said = adb("shell", f"am force-stop {package}; date +%s.%N; am start -W -n {package}/studio.app.StudioActivity")
    since, cold = SINCE.search(said), screen_health.only(TOTAL, said)
    if not since or not cold or "Status: ok" not in said or re.search(r"^LaunchState: (?!COLD)", said, re.M):
        return None, None
    end = clock() + READY_SECONDS
    while not (ready := READY.search(adb("logcat", "-d", "-T", since[0], "-v", "epoch", "-s", "Studio:I"))):
        if clock() >= end:
            return cold, None
        wait(PAUSE)
    return cold, round((float(ready[1]) - float(since[0])) * 1000)


def look(adb):
    pid = season_run.process(adb)
    return {name: adb("shell", *(part.format(pid=pid) for part in command)) if pid else "" for name, command in REPORTS.items()}


def highest(*values):
    return None if None in values else max(values)


@contextmanager
def around(run, episode):
    """Measures one episode and writes one line of numbers beside the line of season_run.py. A lost phone leaves none."""
    file = beside(run)
    if episode == 1:
        file.write_text("")
    cold, ready = startup(run.adb)
    before, begun = look(run.adb), time.monotonic()
    yield
    after, seconds = look(run.adb), time.monotonic() - begun
    drawn = screen_health.battery(before["battery"], after["battery"])
    numbers = {
        "cold_start_ms": cold,
        "open_title_ms": ready,
        "memory_mb": highest(screen_health.memory(before["memory"]), screen_health.memory(after["memory"])),
        "thermal_status": highest(heat(before["heat"]), heat(after["heat"])),
        "battery": None if drawn is None else drawn * TEN_MINUTES / seconds,
    }
    season_run.add(file, {**season_run.made_of(run), "tier": run.tier, "episode": episode, **numbers})


def beside(run):
    return run.file.with_name(f"{run.file.stem}-health.jsonl")


def judge(lines, count, found):
    """[(name, highest number or None, its episode, limit, word)]. One episode without a number leaves the whole line open, unless another is over."""
    result = []
    for name, limit in found.items():
        known = [(line[name], line["episode"]) for line in lines if line[name] is not None]
        number, episode = max(known, key=lambda one: one[0], default=(None, None))
        over = number is not None and number > limit
        result.append((name, number, episode, limit, FAILED if over else PASSED if known and len(known) == count else UNKNOWN))
    return result


def name_of(run):
    """The claim that this run proves. In plain mode it says nothing about the season as this phone shows it by itself."""
    return "phone-plain" if run.plain else f"phone-{run.tier}"


def report(run, lines, result):
    """The report of a phone in the form of season_reports.py."""
    faults = [{"kind": "season", "id": run.tier, "episode": line["episode"], "what": line["failed"]} for line in lines if "failed" in line]
    faults += [{"kind": "phone", "id": name, "episode": episode, "what": "over_limit"} for name, _, episode, _, word in result if word == FAILED]
    numbers = {name: round(number, 1) for name, number, *_ in result if number is not None}
    return {"report": name_of(run), "title": run.title, "hash": run.build, "engine": run.engine, "seen": len(lines), "faults": faults, "numbers": numbers}


def main(argv, adb=None):
    run, lines = season_run.walk(argv, around, adb)
    word, reason = season_run.judge(lines, run.count)
    print(f"{word:8}{run.title} on {run.tier}: {reason}")
    result = judge(season_run.load(beside(run), run), run.count, bounds(run.tier))
    for name, number, episode, limit, said in result:
        print(f"{said:13}{name:16}" + ("-" if number is None else f"{number:.1f} of at most {limit:g}, episode {episode}"))
    words = {word, *(said for *_, said in result)}
    if FAILED not in words and words != {PASSED}:
        return 2
    FOLDER.mkdir(parents=True, exist_ok=True)
    (FOLDER / f"{name_of(run)}.json").write_text(json.dumps(report(run, lines, result)) + "\n")
    return 1 if FAILED in words else 0


if __name__ == "__main__":
    try:
        sys.exit(main(sys.argv[1:]))
    except RuntimeError as error:
        print(f"STOP  {error}")
        sys.exit(2)
