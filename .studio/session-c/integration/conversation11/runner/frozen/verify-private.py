"""Reject incomplete receipts without echoing private story values."""
from pathlib import Path
import sys
import xml.etree.ElementTree as et

evidence = Path(sys.argv[1]).resolve(strict=True)


def require(ok, failure):
    if not ok:
        raise SystemExit(failure)


def fields(line):
    return dict(pair.split("=", 1) for pair in line.split())


def check_report(name, tests):
    reports = list(evidence.glob(f"TEST-*{name}.xml"))
    require(len(reports) == 1, "Missing test receipt")
    root = et.parse(reports[0]).getroot()
    require(int(root.get("tests")) == tests, "Unexpected test count")
    require(all(int(root.get(k, 0)) == 0 for k in ("skipped", "errors", "failures")), "Test did not pass")


def check_walk(prefix, key, exchange_input, size):
    checkpoints = [fields(s) for s in (evidence/f"{prefix}checkpoints.txt").read_text().splitlines()]
    require([int(f["q"]) for f in checkpoints] == [5, 9, 17, 25, 40, 42, 44, 49, 61, 62], "Wrong checkpoints")
    for frame in checkpoints:
        require(frame["time"] == frame["badges"] == "verified" and frame["rows"] == "3", "Missing UI assertion")
    require(checkpoints[-1]["component"] == "COMPOSER" and checkpoints[5]["component"] == "OPTIONS", "Wrong bottom")
    totals = fields((evidence/f"{prefix}session-components.txt").read_text())
    rows = [s.split("\t") for s in (evidence/f"{key}.tsv").read_text().splitlines()]
    def count(name):
        return int(totals[name])
    require(totals["verified_instruction"] == "true" and count("checkpoints") == 10, "Missing exchange comparison")
    require(count("verified_prefixes") == size and count("public_frames_compared") == size + 1, "Incomplete prefix")
    require(count("semantic_sends") + count("semantic_replies") + count("semantic_sheet_choices") +
            count("direct_policy_inputs") == size, "Action total")
    require(count("notice_taps") + count("semantic_home") + count("direct_routes") ==
            count("focus_changes") + count("unlock_requests"), "Route total")
    require(count("semantic_actions") == size - count("direct_policy_inputs") +
            count("notice_taps") + count("semantic_home"), "Semantic total")
    endpoint, exact, after, address = (evidence/f"{key}.exchange").read_text().strip().split("\t")
    require(int(endpoint) == exchange_input and int(address) > 0, "Missing instruction")
    require(exact != after and rows[exchange_input-1][1] == after, "Mislabelled hash")
    require(rows[exchange_input-1][2:] == ["98", "62"], "Unmatched source or reveal")
    require(count("tapped_visible_checkpoint") > 0, "Displayed chip not exercised")
    if prefix:
        require(count("direct_policy_inputs") == count("direct_routes") == 0, "Opening used a direct input")
    else:
        require(totals["verified_40"] == "true" and len(rows) >= 40, "Unverified fortieth input")
    print(f"{key} exchange checkpoints=10 inputs={size} semantic_actions={count('semantic_actions')}")
    print(f"direct_inputs={count('direct_policy_inputs')} direct_routes={count('direct_routes')}")


check_report("B11EngineSessionTest", 1)
check_report("B11ChatSessionTest", 2)
check_report("E1ChatFlowTest", 5)
check_walk("opening-", "first-right", 12, 12)
check_walk("", "random-4", 13, 41)
