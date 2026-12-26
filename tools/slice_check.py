#!/usr/bin/env python3
"""Read the Book 1 facts from compiled data and JUnit. Never print game text or XML diagnostics."""
import csv
import json
import math
import operator
import re
import subprocess
import sys
import tomllib
import xml.etree.ElementTree as ET
from pathlib import Path

OPS = {"maximum": ("<=", operator.le), "minimum": (">=", operator.ge),
       "exact": ("=", operator.eq), "below": ("<", operator.lt)}


def number(value):
    return type(value) in (int, float) and math.isfinite(value) and value >= 0


def report(path):
    try:
        data = json.loads(path.read_bytes())
        return data if isinstance(data, dict) else {}
    except (OSError, ValueError):
        return {}


def story_checks(root, spec):
    data = report(root / spec["report"])
    for name in ("errors", "bindingErrors"):
        yield metric("compile." + name, data.get(name), "exact", spec["errors"])
    for field in spec["fields"]:
        yield metric("e01." + field + "Percent", data.get(field), "exact", spec["coverage"])
    rows = data.get("episodes")
    if not isinstance(rows, list):
        rows = []
    yield metric("packs", len(rows), "exact", len(spec["episodes"]))
    for episode in spec["episodes"]:
        matches = [row for row in rows if isinstance(row, dict)
                   and type(row.get("episode")) is int and row["episode"] == episode]
        name = f"e{episode:02}.packBytes"
        if len(matches) != 1:
            yield name, False, f"compiled packs={len(matches)} expected=1"
            continue
        size = matches[0].get("bytes")
        yield name, type(size) is int and 0 < size <= spec["packBytes"], (
            f"{size if number(size) else 'invalid'} in 1..{spec['packBytes']}")


def suite_check(module, cls, required=()):
    # Refuse orphaned green XML after a test has been removed or renamed.
    package, short = cls.rsplit(".", 1)
    # The internal playtest suite lives with the debug variant. Never accept a release-only
    # test as evidence for the debug runner, or an ambiguous pair of source files.
    sets = ("test", "testDebug") if module.name == "app" else ("test",)
    relative = cls.replace(".", "/") + ".kt"
    paths = (module / "src" / name / "kotlin" / relative for name in sets)
    sources = [path for path in paths if path.is_file()]
    if len(sources) != 1:
        return False, "duplicate source" if sources else "source missing"
    source = sources[0]
    folder = "testDebugUnitTest" if module.name == "app" else "test"
    if module.name == "app" and cls == "studio.app.ReleaseAuditTest":
        # Only this task sets audit.output and inspects the packaged release.
        folder = "releaseAudit"
    elif module.name == "sim" and cls == "studio.sim.FinalCampaignTest":
        folder = "finalCampaign"
    xml = module / "build/test-results" / folder / f"TEST-{cls}.xml"
    try:
        text = source.read_text(encoding="utf-8")
        if not re.search(r"(?m)^package\s+" + re.escape(package) + r"\s*$", text) or not re.search(
                r"(?m)^(?:(?:public|internal|open|final)\s+)*class\s+" + re.escape(short) + r"\b", text):
            return False, "class missing"
    except (OSError, UnicodeError):
        return False, "source missing"
    if module.name == "app" and cls == "studio.app.SecondTitleTest":
        return title_pair(module.parent, xml, cls, required)
    return junit(xml, cls, required)


def current_revision(root):
    try:
        result = subprocess.run(["git", "rev-parse", "--verify", "HEAD"], cwd=root,
                                stdout=subprocess.PIPE, stderr=subprocess.DEVNULL, check=True)
        revision = result.stdout.strip()
        return revision.decode("ascii") if re.fullmatch(rb"[a-f0-9]{40}", revision) else None
    except (subprocess.CalledProcessError, OSError):
        return None


def title_pair(root, hub, cls, required):
    solo = root / "app/build/reports/slice/soloDebugUnitTest" / hub.name
    revision = current_revision(root)
    invalid = False, "missing or invalid title mode evidence"
    try:
        if not revision or hub.samefile(solo):
            return invalid
        for path, mode in ((hub, "hub"), (solo, "soloReference")):
            if not path.is_file() or path.resolve(strict=True) != path.absolute():
                return invalid
            marker = f"secondTitleProof={mode} revision={revision}"
            if not junit(path, cls, (*required, "shippedCatalogAndSaves"), marker)[0]:
                return invalid
    except (OSError, RuntimeError):
        return invalid
    return True, "2 title modes"


def unique_marker(suite, marker):
    output = suite.findall("system-out")
    if len(output) != 1 or len(output[0]) or marker not in (output[0].text or "").splitlines():
        return False
    # Count additional claims even in properties, diagnostics or a different mode.
    fields = (v for element in suite.iter() for v in element.attrib.values())
    return sum(text.count("secondTitleProof=") for text in suite.itertext()) + sum(
        v.count("secondTitleProof=") for v in fields) == 1


def junit(xml, cls, required, marker=None):
    try:
        suite = ET.parse(xml).getroot()
        counts = [int(suite.attrib[key]) for key in ("tests", "failures", "errors", "skipped")]
    except (ET.ParseError, OSError, ValueError, LookupError):
        return False, "missing or invalid JUnit result"
    cases = suite.findall("testcase")
    if marker and (len(cases) != 1 or not unique_marker(suite, marker)):
        return False, "invalid title mode"
    names = {case.get("name", "") for case in cases}
    if (len(names) != len(cases) or not all(name.strip() for name in names)
            or len(cases) != len(suite.findall(".//testcase")) or not names.issuperset(required)):
        return False, "missing or duplicate JUnit cases"
    valid = (suite.tag == "testsuite" and suite.get("name") == cls and len(cases) > 0
             and counts == [len(cases), 0, 0, 0] and all(case.get("classname") == cls for case in cases)
             and not any(suite.find(".//" + tag) is not None for tag in ("skipped", "failure", "error")))
    return valid, "tests={} failures={} errors={} skipped={} cases={}".format(*counts, len(cases))


def metric(name, actual, op, limit):
    symbol, test = OPS[op]
    if not number(actual):
        return name, False, "missing or invalid measurement"
    return name, test(actual, limit), f"{actual} {symbol} {limit}"


def budget_checks(root, name, spec):
    path = root / spec["report"]
    data = report(path)
    for op in OPS:
        for key, limit in spec.get(op, {}).items():
            label = f"{name}.{key}"
            # Release producers write whole bytes and whole milliseconds for 24,000 runs.
            if key in ("baseBytes", "largestEpisodeBytes", "elapsedMs") and (
                    type(data.get(key)) is not int or data[key] <= 0):
                yield label, False, "expected a positive integer"
            elif spec.get("device") and key not in data and (not path.exists() or data):
                yield label, None, f"limit {OPS[op][0]} {limit}"
            elif (spec.get("device") and op == "maximum" and key not in ("jankPercent", "returnMb")
                  and data.get(key) == 0):
                yield label, False, "expected a positive reading, got 0"
            else:
                yield metric(label, data.get(key), op, limit)


def ledger_check(path, target):
    try:
        with path.open(encoding="utf-8", newline="") as stream:
            ids = [row["id"] for row in csv.DictReader(stream, strict=True)]
    except (OSError, UnicodeError, csv.Error, KeyError):
        return False, "unreadable ledger"
    unique = set(ids)
    return len(ids) == len(unique) == target and all(unique), f"rows={len(ids)} unique={len(unique)} target={target}"


def checks(root, spec):
    yield from story_checks(root, spec["story"])
    methods = spec["requiredMethods"]
    for module, classes in spec["suites"].items():
        for cls in classes:
            yield cls, *suite_check(root / module, cls, methods.get(cls, ()))
    for name in spec["documents"]["required"]:
        file = root / name
        size = file.stat().st_size if file.is_file() and not file.is_symlink() else 0
        yield name, size > 0, f"bytes={size}"
    ledger = spec["ledger"]
    yield "ledger", *ledger_check(root / ledger["path"], ledger["count"])
    for name, spec in spec["budgets"].items():
        yield from budget_checks(root, name, spec)


def main(root):
    with (root / "docs/book1/slice.toml").open("rb") as stream:
        spec = tomllib.load(stream)
    failed = False
    for name, passed, detail in checks(root, spec):
        state = {True: "met", False: "not met", None: "pending-device"}[passed]
        print(f"{name} | {state} | {detail}")
        failed |= passed is False
    return int(failed)


if __name__ == "__main__":
    sys.exit(main(Path(__file__).resolve().parents[1]))
