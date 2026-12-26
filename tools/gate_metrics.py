#!/usr/bin/env python3
"""Summarize StudioClocks measurements. The gate owns the budget verdict."""
import os
import re
import stat
import sys
from contextlib import ExitStack
from decimal import Decimal
from xml.etree import ElementTree

MAX_BYTES = 1024 * 1024
NUMBER = r"(?:0|[1-9][0-9]{0,11})(?:\.[0-9]{1,18})?(?:E-?[0-9]{1,2})?"
PACK_HEADER = "| Episode | Ops | Interactions | JSON bytes | Pack bytes | Cold ms | Warmups | Median ms |"
PACK_REPORT = "build/reports/titles/tareekh/pack-budget.md"


def require(condition):
    if not condition:
        raise ValueError


def read_report(path):
    # Anchor each component to its open parent, including the module's build directory.
    *folders, name = path.split("/")
    with ExitStack() as stack:
        parent = None
        for folder in folders:
            parent = os.open(folder, os.O_RDONLY | os.O_DIRECTORY | os.O_NOFOLLOW, dir_fd=parent)
            stack.callback(os.close, parent)
        fd = os.open(name, os.O_RDONLY | os.O_NOFOLLOW | os.O_NONBLOCK, dir_fd=parent)
        stack.callback(os.close, fd)
        info = os.fstat(fd)
        require(stat.S_ISREG(info.st_mode) and 0 < info.st_size <= MAX_BYTES)
        data = os.read(fd, MAX_BYTES + 1)
        require(len(data) == info.st_size)
        return data.decode("utf-8")


def clock(module, suite_name, method):
    path = f"{module}/build/test-results/clockTest/TEST-{suite_name}.xml"
    text = read_report(path)
    require("\0" not in text and "<!DOCTYPE" not in text and "<!ENTITY" not in text)
    suite = ElementTree.fromstring(text)
    require(suite.tag == "testsuite" and suite.get("name") == suite_name and suite.get("tests") == "1")
    require(suite.get("errors") == suite.get("skipped") == "0" and not suite.findall(".//skipped"))
    case, = suite.iter("testcase")
    # Exact JUnit 4 or no-argument platform names. Only the Robolectric class may use the configured SDK suffix.
    names = {method, method + "()"}
    if suite_name == "studio.apps.evidence.PickerFrameTest":
        names.add(method + "[37]")
    require(case in suite and case.get("classname") == suite_name and case.get("name") in names)
    # A budget assertion can fail after the measurement has been printed.
    require(len(case) <= 1 and all(child.tag == "failure" for child in case))
    require(list(suite.iter("failure")) == list(case))
    require(suite.get("failures") == str(len(case)) and suite.find(".//error") is None)
    outputs = list(suite.iter("system-out"))
    if not outputs:
        return []
    output, = outputs
    require(output in suite and not len(output))
    return (output.text or "").splitlines()


def measurement(lines, prefix, pattern):
    line, = (line for line in lines if line.lstrip().startswith(prefix))
    match = re.fullmatch(pattern, line.removeprefix(prefix))
    require(line.startswith(prefix) and match)
    return match.groups()


def packs():
    clock("script/compiler", "studio.script.compiler.PackBudgetTest", "everyEpisodeFitsBothBudgets")
    table = [line for line in read_report(PACK_REPORT).splitlines() if "|" in line]
    require(len(table) == 8 and table[:2] == [PACK_HEADER, "| ---: " * 8 + "|"])
    values = {}
    for episode, row in enumerate(table[2:], 1):
        cells = row.split(" | ")
        require(len(cells) == 8 and cells[0] == f"| {episode}" and cells[-1].endswith(" |"))
        require(all(re.fullmatch(r"[1-9][0-9]{0,9}", cells[i]) for i in (1, 3, 4)))
        require(re.fullmatch(r"0|[1-9][0-9]{0,9}", cells[2]))
        require(re.fullmatch(r"[1-9][0-9]{1,2}", cells[6]) and int(cells[6]) in range(50, 501, 25))
        for label, raw in (("cold", cells[5]), ("median", cells[7][:-2])):
            require(re.fullmatch(r"[0-9]{1,9}\.[0-9]{3}", raw))
            values[f"pack_{episode}_{label}_ms"] = Decimal(raw)
    return values


def replay():
    lines = clock("engine", "studio.engine.ReplayerTest", "reproducesTwoHundredLiveJournalsAtTheReplayBudget")
    rate, = measurement(lines, "Replay:", rf" 200 journals, [1-9][0-9]{{0,9}} inputs, ({NUMBER}) inputs/s")
    return {"replay_inputs_per_second": Decimal(rate)}


def picker():
    lines = clock("apps/evidence", "studio.apps.evidence.PickerFrameTest",
                  "measureSixtyPinsFromPreparedOwnerToFirstLayout")
    samples, median = measurement(lines, "First layout samples in ms", rf" \[([^\]]{{1,360}})\], median ({NUMBER})")
    entries = samples.split(", ")
    require(len(entries) == 9 and all(re.fullmatch(NUMBER, item) for item in entries))
    readings = sorted(map(Decimal, entries))
    require(readings[0] > 0 and readings[4] == Decimal(median))
    return {"picker_60_median_ms": readings[4]}


def duration_ms(text):
    # Kotlin Duration writes sub-second values in a single unit, longer values as e.g. 1m 2.5s.
    unit_ms = {"ns": "0.000001", "us": "0.001", "ms": "1", "s": "1000",
               "m": "60000", "h": "3600000", "d": "86400000"}
    total = Decimal(0)
    previous = None
    for part in text.split(" "):
        match = re.fullmatch(r"([0-9]{1,9}(?:\.[0-9]{1,9})?)(ns|us|ms|s|m|h|d)", part)
        require(match)
        raw, unit = match.groups()
        scale = Decimal(unit_ms[unit])
        value = Decimal(raw) * scale
        require(previous is None or 1000 <= scale < previous and value < previous)
        require("." not in raw or unit in ("us", "ms", "s"))
        total += value
        previous = scale
    return total


def saved_boot():
    lines = clock("app", "studio.app.SavedBootBudgetTest", "verifiedMidpointBootFitsTheJvmBudget")
    duration, = measurement(lines, "Midpoint boot median", r" (.{1,50}) over 9 reads")
    return {"saved_boot_median_ms": duration_ms(duration)}


REQUIRED = {"pack": packs, "replay": replay, "picker": picker, "saved_boot": saved_boot}
OPTIONAL = (
    ("first_right_season_ms", "engine", "studio.engine.TareekhFirstRightTest",
     "firstRightSeasonFitsTheExecutionBudget", "Six episodes:", rf" ({NUMBER}) ms"),
    ("history_median_us", "engine", "studio.engine.HistoryTest",
     "oneFreshEpisodeOfHistoryLoadsInUnderTenMilliseconds", "Episode 1 history median", r" ([0-9]{1,12}) us"),
    ("late_load_median_us", "engine", "studio.engine.LoaderTest",
     "aLateFirstEpisodeResumesUnderTheMedianBudget", "Episode 1 late load median", r" ([0-9]{1,12}) us"),
    ("campaign_elapsed_ms", "sim", "studio.sim.CampaignBenchTest",
     "fullCarriedSeasonFitsTheFourCoreBudget", "Season runs=",
     r"24000 elapsedMs=([0-9]{1,12}) sampledPeakBytes=[0-9]{1,18}"),
)


def optional_metric(label, module, name, method, prefix, pattern):
    value, = measurement(clock(module, name, method), prefix, pattern)
    return {label: Decimal(value)}


def emit(read, *args):
    try:
        values = read(*args)
        require(all(0 < value <= 10**12 for value in values.values()))
    except (OSError, ValueError, ArithmeticError, LookupError, ElementTree.ParseError):
        return False
    for name, value in values.items():
        print(f"{name}={value:f}")
    return True


def main():
    missing = 0
    for group, read in REQUIRED.items():
        if len(sys.argv) != 1 or not emit(read):
            print(f"missing_{group}=1")
            missing += 1
    if len(sys.argv) == 1:
        for metric in OPTIONAL:
            emit(optional_metric, *metric)
    print(f"missing_required={missing}")
    return int(missing != 0)


if __name__ == "__main__":
    sys.exit(main())
