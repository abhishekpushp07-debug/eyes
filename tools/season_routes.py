"""Supplementary P25.03 evidence. Does not replace the first-right slice criterion."""
import hashlib
import re
import sys
from pathlib import Path
from runpy import run_path
from xml.etree import ElementTree as ET

slice_reader = run_path(str(Path(__file__).with_name("slice_check.py")))
DEFINITIONS = tuple(range(n) for n in (18, 14, 16, 15, 15, 12))
# Zero-based omissions, derived independently from the episode guards.
OMITTED = {
    "FIRST_RIGHT": {1: {15}, 3: {7}, 5: set(range(9, 15))},
    "SEEDED": {1: {15}, 3: {7}, 5: {5, 6, 8, 9, 12, 14}, 6: {11}},
    "CUE": {3: {8}, 5: {8, 10, 11, 12, 13, 14}},
    "UNSIGNED": {1: {15}, 3: {7}, 5: {9, 10, 11, 13, 14}},
    "SWITCH_MISSED": {1: {15}, 3: {7}, 5: {9, 11, 12, 13}},
}
SUITES = {
    "SeasonUiSmokeTest": {"FIRST_RIGHT": "firstRight", "SEEDED": "seeded"},
    "SeasonBranchesTest": {"CUE": "cue", "UNSIGNED": "unsigned", "SWITCH_MISSED": "switchMissed"},
}


def require(valid):
    if not valid:
        raise ValueError("Invalid carried route evidence")


def route(lines, revision, packs):
    match = re.fullmatch(r"settlements=([A-Z_]+) revision=([0-9a-f]{40}) packs=([0-9a-f,]+) ids=([0-9,/]+)", lines[0])
    require(match and match[1] in OMITTED and match[2] == revision and match[3] == packs)
    path = match[1]
    usage = slice_reader["fallback_usage"](lines[1])
    require(usage is not None)
    answered = set()
    groups = match[4].split("/")
    for episode, (indices, group, detail) in enumerate(zip(DEFINITIONS, groups, lines[2:8], strict=True), 1):
        omitted = OMITTED[path].get(episode, set())
        expected = [i for i in indices if i not in omitted]
        require(group == ",".join(map(str, expected)))
        require(detail == f"episode={episode} unseen={len(omitted)} recordedUnsettled=0")
        answered.update((episode, int(i)) for i in group.split(","))
    count = len(answered)
    seeded = path == "SEEDED"
    require(lines[8] == f"seeded={str(seeded).lower()} choices={count} submissions={108 if seeded else count} "
            f"definitions=90 skipped={90 - count} pages=5 endings=6")
    return path, answered, usage


def read_suite(xml, suite, revision, packs):
    methods = SUITES[suite]
    name = "studio.app." + suite
    require(slice_reader["local_file"](xml))
    raw = xml.read_bytes()
    require(b"\0" not in raw and b"<!DOCTYPE" not in raw and b"<!ENTITY" not in raw)
    root = ET.fromstring(raw)
    require(root.tag == "testsuite" and root.get("name") == name and root.get("tests") == str(len(methods)))
    require(all(root.get(key) == "0" for key in ("failures", "errors", "skipped")))
    cases = root.findall("testcase")
    require(len(cases) == len(methods) and all(c.get("classname") == name and not len(c) for c in cases))
    require({c.get("name") for c in cases} == set(methods.values()))
    require(not any(n.tag.split("}")[-1] in ("error", "failure", "skipped") for n in root.iter()))
    require(len(root.findall(".//{*}testcase")) == len(cases))
    require(len(root.findall(".//{*}system-out")) == 1)
    output, = root.iter("system-out")
    require(output in root and not len(output) and not output.attrib)
    for node in root.iter():
        if node.tag.split("}")[-1] in ("system-out", "system-err"):
            require(not re.search(r'(?m)^\s*Exception in thread "', "".join(node.itertext())))
    claim = re.compile(r"\b(?:settlements|revision|packs|ids|" + "|".join(slice_reader["SEASON_KEYS"]) + r")\s*=")
    require(not slice_reader["has_claim_metadata"](root, ("settlements", "revision", "packs", "ids") + slice_reader["SEASON_KEYS"], claim))
    text = output.text or ""
    output.text = ""
    fields = list(root.itertext())
    outside = "".join(fields)
    require(not claim.search(outside))
    offset = 0
    for field in fields:
        require(not claim.match(outside[offset:]))
        offset += len(field)
    lines = [line for line in text.splitlines() if claim.search(line)]
    require(len(lines) == 9 * len(methods) and len(claim.findall(text)) == sum(len(claim.findall(s)) for s in lines))
    results = {}
    for start in range(0, len(lines), 9):
        key, ids, usage = route(lines[start:start + 9], revision, packs)
        require(key in methods and key not in results)
        results[key] = ids, usage
    return results


def verify(folder, revision, hashes):
    require(len(hashes) == 7 and all(re.fullmatch("[0-9a-f]{64}", h) for h in hashes))
    results = {}
    for suite in SUITES:
        xml = folder / f"TEST-studio.app.{suite}.xml"
        results.update(read_suite(xml, suite, revision, ",".join(hashes)))
    universe = {(e, i) for e, indices in enumerate(DEFINITIONS, 1) for i in indices}
    require(set.union(*(ids for ids, _ in results.values())) == universe)
    return results


def mounted_packs(root):
    # These are the debug inputs decoded by EpisodeOne and SeasonPlans. The release
    # campaign has its own inventory and must never consume this proof.
    catalog = root / "script/model/src/test/fixtures/catalog-ids.txt"
    require(slice_reader["local_file"](catalog))
    with catalog.open(encoding="ascii") as stream:
        title = stream.readline(51).rstrip("\r\n")
    require(len(title) <= 48 and re.fullmatch("[a-z0-9]+(?:-[a-z0-9]+)*", title))
    folder = root / "build/titles" / title
    files = ["title.pack", *(f"s1/e{episode:02}.pack" for episode in range(1, 7))]
    hashes = []
    for name in files:
        path = folder / name
        require(slice_reader["local_file"](path) and 0 < path.stat().st_size <= 4 * 1024 * 1024)
        hashes.append(hashlib.sha256(path.read_bytes()).hexdigest())
    return hashes


if __name__ == "__main__":
    root = Path.cwd()
    try:
        reports = root / "app/build/test-results/testDebugUnitTest"
        checks = verify(reports, slice_reader["current_revision"](root), mounted_packs(root))
    except (OSError, ValueError, LookupError, ET.ParseError, RuntimeError):
        sys.exit("Missing or invalid P25.03 evidence")
    for key, (ids, (total, kinds)) in checks.items():
        print(f"{key} settled={len(ids)} fallbacks={total} kinds={kinds}")
    print("Union 90/90. First-right remains 82/90.")
