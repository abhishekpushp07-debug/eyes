#!/usr/bin/env python3
"""Read the Book 1 facts from compiled data and JUnit. Never print game text or XML diagnostics."""
import csv
import hashlib
import json
import math
import operator
import os
import re
import subprocess
import sys
import tomllib
import xml.etree.ElementTree as ET
from pathlib import Path
from runpy import run_path

# Gradle runs with -I. Load only the adjacent verifier, without adding a search path.
selected_packs = run_path(str(Path(__file__).with_name("campaign_packs.py")))["selected_packs"]
CAMPAIGN = "studio.sim.FinalCampaignTest"

OPS = {"maximum": ("<=", operator.le), "minimum": (">=", operator.ge),
       "exact": ("=", operator.eq), "below": ("<", operator.lt)}


def number(value):
    return ((type(value) is int or type(value) is float and math.isfinite(value)) and value >= 0)


def local_file(path):
    # Reports must belong to the selected build, including their parent folders.
    return path.is_file() and path.resolve(strict=True) == path.absolute()


def unique_object(pairs):
    # Preserve failures even when a later JSON member repeats the same field.
    fields = dict(pairs)
    if len(fields) != len(pairs):
        raise ValueError("duplicate report field")
    return fields


def snapshot(path):
    try:
        return path.read_bytes() if local_file(path) else b""
    except (OSError, RuntimeError):
        return b""


def report(path, raw=None):
    try:
        data = json.loads(snapshot(path) if raw is None else raw, object_pairs_hook=unique_object)
        return data if isinstance(data, dict) else {}
    except (OSError, ValueError, RuntimeError):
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


def suite_check(module, cls, required=(), *, campaign=None, receipt=None):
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
    elif module.name == "sim" and cls == CAMPAIGN:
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
    if cls == CAMPAIGN:
        try:
            marker, identity = campaign_marker(module.parent, campaign)
        except (OSError, RuntimeError, ValueError):
            return False, "missing or invalid campaign inputs"
        result = junit(xml, cls, (*required, "shippingSeason"), marker)
        if result[0] and receipt is not None:
            receipt.update(identity)
        return result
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
            marker = f"secondTitleProof={mode} revision={revision}"
            if not junit(path, cls, (*required, "shippedCatalogAndSaves"), marker)[0]:
                return invalid
    except (OSError, RuntimeError):
        return invalid
    return True, "2 title modes"


def campaign_marker(root, raw):
    revision = current_revision(root)
    reports = root / "build/reports"
    metrics = snapshot(reports / "campaign-final.json") if raw is None else raw
    table = snapshot(reports / "campaign-final.md")
    if not revision or not metrics or not table:
        raise ValueError
    inventory = selected_packs(root)
    packs = ",".join(inventory.values())
    marker = (f"campaignProof={revision} packs={packs} metrics={hashlib.sha256(metrics).hexdigest()} "
              f"table={hashlib.sha256(table).hexdigest()}")
    return marker, dict(revision=revision, packs=inventory)


def unique_marker(suite, marker):
    output = suite.findall("system-out")
    if len(output) != 1 or len(output[0]) or marker not in (output[0].text or "").splitlines():
        return False
    # Count additional claims even in properties, diagnostics or a different mode.
    key = marker.partition("=")[0]
    claim = re.compile(re.escape(key) + r"\s*=")
    return not has_claim_metadata(suite, (key,), claim) and len(claim.findall("".join(suite.itertext()))) == 1


def local_name(name):
    return name.rpartition("}")[2]


def has_claim_metadata(suite, keys, claim):
    for element in suite.iter():
        tag = local_name(element.tag)
        if tag in keys:
            return True
        if tag == "property":
            for field in element:
                if local_name(field.tag) in ("name", "key") and "".join(field.itertext()).strip() in keys:
                    return True
        for attr, value in element.attrib.items():
            # The suite's own skipped count is required and checked by junit().
            if element is suite and attr == "skipped" and re.fullmatch(r"0+", value):
                continue
            name = local_name(attr)
            named_claim = tag == "property" and name in ("name", "key") and value.strip() in keys
            if name in keys or named_claim or claim.search(value):
                return True
    return False


COUNT = r"(0|[1-9][0-9]{0,9})"
SEASON_KEYS = ("renderedFallbacks", "renderedFallbacksByLaneAndKind", "unseen", "recordedUnsettled", "seeded",
               "choices", "submissions", "definitions", "skipped", "pages", "endings")
SEASON_FIELD = re.compile(r"(?:" + "|".join(SEASON_KEYS) + r")\s*=")
SEASON_CLAIM = re.compile(r"\b" + SEASON_FIELD.pattern)
FALLBACKS = re.compile(rf"renderedFallbacks={COUNT} "
                       r"renderedFallbacksByLaneAndKind=\{body=\{([^{}]*)\}, event=\{([^{}]*)\}\}")
# Seed 2503 follows SeasonUiSmokeTest.seededSkips, counted by episode.
SEEDED_SKIPS = (1, 0, 1, 0, 6, 1)
SEEDED_SUBMISSIONS = 108
OMISSIONS = re.compile(rf"episode=([1-6]) unseen={COUNT} recordedUnsettled={COUNT}")
SEASON = re.compile(rf"seeded=(false|true) choices={COUNT} submissions={COUNT} definitions=90 "
                    rf"skipped={COUNT} pages=5 endings=6")


# Only these lane/kind pairs can be emitted by the mounted debug collector.
FALLBACK_KINDS = {
    "body": {"photo", "voice"},
    "event": {
        "app.notice", "banners", "call.dialing", "call.ended", "call.missed", "card",
        "draft.deleted", "email", "group.added", "group.created", "group.joined", "group.left",
        "group.removed", "ledger.open", "ledger.synced", "msg.delayed", "msg.deleted", "msg.media",
        "msg.private", "perm.request", "presence.online", "presence.seen", "recorder.off", "recorder.on",
        "reminder", "ride.shared", "ride.update", "typing.start", "typing.stop",
    },
}


def fallback_usage(line):
    match = FALLBACKS.fullmatch(line)
    if not match:
        return None
    total, *lanes = match.groups()
    actual = 0
    usage = []
    for name, lane in zip(("body", "event"), lanes, strict=True):
        kinds = set()
        for entry in lane.split(", ") if lane else ():
            item = re.fullmatch(r"([a-zA-Z][a-zA-Z0-9._-]{0,63})=([1-9][0-9]{0,9})", entry)
            if not item or item[1] not in FALLBACK_KINDS[name] or item[1] in kinds:
                return None
            kinds.add(item[1])
            actual += int(item[2])
            usage.append(f"{name}.{item[1]}={item[2]}")
    if not actual == int(total) <= 2_147_483_647:
        return None
    return actual, ",".join(usage) or "none"


def season_result(suite):
    invalid = False, "missing or invalid season evidence"
    outputs = list(suite.iter("system-out"))
    if len(outputs) != 1 or outputs[0] not in suite or len(outputs[0]) or outputs[0].attrib:
        return invalid
    output = outputs[0]
    if has_claim_metadata(suite, SEASON_KEYS, SEASON_CLAIM):
        return invalid
    # XML markup can split a claim. Each field can also start one after an unrelated word.
    fields = [suite.text or ""]
    for node in suite:
        if node is not output:
            fields.extend(node.itertext())
        fields.append(node.tail or "")
    text = "".join(fields)
    if SEASON_CLAIM.search(text):
        return invalid
    offset = 0
    for field in fields:
        if SEASON_FIELD.match(text, offset):
            return invalid
        offset += len(field)
    # Ignore unrelated diagnostics such as published inventories and tool selections.
    lines = [line for line in (output.text or "").splitlines() if SEASON_CLAIM.search(line)]
    # Splitting the output first must not hide a key and its '=' on adjacent lines.
    if len(lines) != 16 or len(SEASON_CLAIM.findall(output.text)) != sum(
            len(SEASON_CLAIM.findall(line)) for line in lines):
        return invalid
    routes = {}
    for start in (0, 8):
        usage = fallback_usage(lines[start])
        summary = SEASON.fullmatch(lines[start + 7])
        if usage is None or not summary or summary[1] in routes:
            return invalid
        fallbacks, kinds = usage
        omissions = {}
        unseen = unsettled = 0
        for line in lines[start + 1:start + 7]:
            row = OMISSIONS.fullmatch(line)
            if not row or row[1] in omissions:
                return invalid
            unseen += int(row[2])
            unsettled += int(row[3])
            omissions[row[1]] = int(row[2]) + int(row[3])
        by_episode = tuple(omissions[episode] for episode in sorted(omissions))
        if summary[1] == "true" and by_episode != SEEDED_SKIPS:
            return invalid
        choices, submissions, skipped = map(int, summary.groups()[1:])
        if (choices + skipped != 90 or skipped != unseen + unsettled
                or not 0 < choices <= submissions <= 2_147_483_647
                or submissions != (choices if summary[1] == "false" else SEEDED_SUBMISSIONS)):
            return invalid
        detail = (f"{choices}/90 submissions={submissions} unseen={unseen} "
                  f"recordedUnsettled={unsettled} fallbacks={fallbacks} "
                  f"skippedByEpisode={','.join(map(str, by_episode))} fallbackKinds={kinds}")
        routes[summary[1]] = choices, detail
    # A clean Kotlin run can still fall short of the first-right coverage contract.
    first, seeded = routes["false"], routes["true"]
    return first[0] == 90, f"JUnit passed firstRight={first[1]} seeded={seeded[1]}"


def junit(xml, cls, required, marker=None):
    try:
        if not local_file(xml):
            return False, "missing or redirected JUnit result"
        suite = ET.parse(xml).getroot()
        raw_counts = [suite.attrib[key] for key in ("tests", "failures", "errors", "skipped")]
        if not all(re.fullmatch(r"[0-9]+", value) for value in raw_counts):
            raise ValueError("invalid JUnit count")
        counts = [int(value) for value in raw_counts]
    except (ET.ParseError, OSError, ValueError, LookupError, RuntimeError):
        return False, "missing or invalid JUnit result"
    cases = suite.findall("testcase")
    if marker and (len(cases) != 1 or not unique_marker(suite, marker)):
        return False, "invalid campaign identity" if cls == CAMPAIGN else "invalid title mode"
    names = {case.get("name", "") for case in cases}
    # JVM runners may append () to a zero-argument method. Check uniqueness after normalization.
    if not cls.startswith("studio.app."):
        names = {name.removesuffix("()") for name in names}
    if (len(names) != len(cases) or not all(name.strip() for name in names)
            or len(cases) != len(suite.findall(".//{*}testcase")) or not names.issuperset(required)):
        return False, "missing or duplicate JUnit cases"
    valid = (suite.tag == "testsuite" and suite.get("name") == cls and len(cases) > 0
             and counts == [len(cases), 0, 0, 0] and all(case.get("classname") == cls for case in cases)
             and not any(local_name(node.tag) in ("skipped", "failure", "error") for node in suite.iter()))
    # A failed window coroutine can leave an otherwise successful JUnit result.
    if valid and any(re.search(r'(?m)^[ \t]*Exception in thread "[^\r\n]*" \S', "".join(node.itertext()))
                     for node in suite.iter() if local_name(node.tag) in ("system-err", "system-out")):
        return False, "uncaught JVM exception"
    if valid and cls == "studio.app.SeasonUiSmokeTest":
        if names != {"firstRight", "seeded"}:
            return False, "missing or duplicate JUnit cases"
        return season_result(suite)
    return valid, "tests={} failures={} errors={} skipped={} cases={}".format(*counts, len(cases))


def metric(name, actual, op, limit, *, whole=True):
    symbol, test = OPS[op]
    if not number(actual) or (whole and type(actual) is not int):
        return name, False, "missing or invalid measurement"
    return name, test(actual, limit), f"{actual} {symbol} {limit}"


def absent_report(path):
    # A dangling link in the file or its parent directories is an invalid report.
    try:
        return not path.exists() and path.resolve() == path.absolute()
    except (OSError, RuntimeError):
        return False


def budget_checks(root, name, spec, *, raw=None):
    path = root / spec["report"]
    data = report(path, raw)
    device = spec.get("device", False)
    missing = device and absent_report(path)
    wrong_build = False
    if device and not missing:
        revision = current_revision(root)
        wrong_build = not revision or data.get("revision") != revision or data.get("tier") != name
    for op in OPS:
        for key, limit in spec.get(op, {}).items():
            label = f"{name}.{key}"
            # Only an absent phone report is pending. Once started, every reading is required.
            if missing:
                yield label, None, f"limit {OPS[op][0]} {limit}"
            elif wrong_build:
                yield label, False, "missing or mismatched device report identity"
            elif key in ("baseBytes", "largestEpisodeBytes", "elapsedMs") and (
                    type(data.get(key)) is not int or data[key] <= 0):
                yield label, False, "expected a positive integer"
            elif (device and op == "maximum" and key not in ("jankPercent", "returnMb")
                  and data.get(key) == 0):
                yield label, False, "expected a positive reading, got 0"
            else:
                whole = not device or key == "driverFailures"
                yield metric(label, data.get(key), op, limit, whole=whole)


def ledger_check(path, target):
    try:
        with path.open(encoding="utf-8", newline="") as stream:
            ids = [row["id"] for row in csv.DictReader(stream, strict=True)]
    except (OSError, UnicodeError, csv.Error, KeyError):
        return False, "unreadable ledger"
    unique = set(ids)
    return len(ids) == len(unique) == target and all(unique), f"rows={len(ids)} unique={len(unique)} target={target}"


def checks(root, spec, *, receipt=None):
    # The XML identity and numeric limits must refer to the same bytes.
    path = "build/reports/campaign-final.json"
    campaign = snapshot(root / path) if spec["budgets"].get("campaign", {}).get("report") == path else b""
    yield from story_checks(root, spec["story"])
    methods = spec.get("requiredMethods", {})
    for module, classes in spec["suites"].items():
        for cls in classes:
            required = methods.get(cls)
            if (not isinstance(required, list) or not required
                    or not all(isinstance(method, str) and method.strip() for method in required)
                    or len(set(required)) != len(required)):
                yield cls, False, "missing or duplicate method requirements"
                continue
            yield cls, *suite_check(root / module, cls, required, campaign=campaign, receipt=receipt)
    for name in spec["documents"]["required"]:
        file = root / name
        size = file.stat().st_size if file.is_file() and not file.is_symlink() else 0
        yield name, size > 0, f"bytes={size}"
    ledger = spec["ledger"]
    yield "ledger", *ledger_check(root / ledger["path"], ledger["count"])
    for name, spec in spec["budgets"].items():
        yield from budget_checks(root, name, spec, raw=campaign if name == "campaign" else None)


def main(root):
    with (root / "docs/book1/slice.toml").open("rb") as stream:
        spec = tomllib.load(stream)
    failed = False
    receipt = {}
    for name, passed, detail in checks(root, spec, receipt=receipt):
        state = {True: "met", False: "not met", None: "pending-device"}[passed]
        print(f"{name} | {state} | {detail}")
        failed |= passed is False
    destination = os.environ.get("STUDIO_CAMPAIGN_RECEIPT")
    if destination and not failed:
        try:
            path = Path(destination)
            if not receipt or not path.is_absolute() or path.resolve() != path:
                raise ValueError
            with path.open("x", encoding="ascii") as stream:
                json.dump(receipt, stream)
        except (OSError, ValueError, RuntimeError):
            print("Campaign receipt unavailable", file=sys.stderr)
            return 1
    return int(failed)


if __name__ == "__main__":
    sys.exit(main(Path(__file__).resolve().parents[1]))
