"""Emit aggregate metrics only after verifying the private named-test receipts."""
from collections import Counter
import json
from pathlib import Path
import subprocess
import sys
import xml.etree.ElementTree as et

work = Path(sys.argv[1]).resolve(strict=True)
here = Path(__file__).resolve().parent
subprocess.run(["sha256sum", "--status", "-c", "manifest.sha256"], cwd=work, check=True)
subprocess.run([sys.executable, str(here / "frozen" / "verify-private.py"), "evidence"],
               cwd=work, check=True, stdout=subprocess.DEVNULL)
evidence = work / "evidence"
extras = [Path(source).resolve(strict=True) for source in sys.argv[2:]]
for directory in extras:
    subprocess.run(["sha256sum", "--status", "-c", "manifest.sha256"], cwd=directory, check=True)
sets = [evidence, *extras]


def parse(line):
    return dict(field.split("=", 1) for field in line.split())


def summarize(prefix):
    raw = parse((evidence / f"{prefix}session-components.txt").read_text())
    checkpoints = [parse(line) for line in (evidence / f"{prefix}checkpoints.txt").read_text().splitlines()]
    keys = ["semantic_actions", "semantic_sends", "semantic_replies", "semantic_forward_sends",
            "semantic_sheet_choices", "notice_taps", "semantic_home", "verified_prefixes", "public_frames_compared",
            "director_virtual_ms", "component_virtual_ms", "tapped_visible_checkpoint",
            "direct_policy_inputs", "direct_routes", "first_direct_input"]
    result = {key: int(raw[key]) for key in keys}
    result["accepted_by_controls"] = result["verified_prefixes"] - result["direct_policy_inputs"]
    result["exact_exchange_and_poststep"] = raw["verified_instruction"] == "true"
    result["fortieth_hash_matched"] = raw["verified_40"] == "true"
    result["no_direct_actions"] = result["direct_routes"] == result["direct_policy_inputs"] == 0
    result["checkpoints"] = len(checkpoints)
    result["rows_checked"] = sum(int(window["rows"]) for window in checkpoints)
    result["bottom_counts"] = dict(Counter(point["component"] for point in checkpoints))
    for key, value in (("mounted_at_40", 32), ("direct_at_40", 8)):
        if key in raw and result["fortieth_hash_matched"]:
            result[key] = int(raw[key])
            if result[key] != value:
                raise SystemExit("Supplemental control counts changed")
    return result


def guard():
    files = [folder / "tap-storm.txt" for folder in sets if (folder / "tap-storm.txt").is_file()]
    if not files:
        return None
    if len(files) != 1:
        raise SystemExit("Repeated guard receipt")
    names = ["events", "journal", "accepted", "prefixes", "stale", "resize", "competing"]
    lines = parse(files[0].read_text())
    stats = {name: int(lines[name]) for name in names}
    if stats["events"] != 500 or stats["accepted"] != stats["journal"] or stats["journal"] != stats["prefixes"]:
        raise SystemExit("Mismatched guard receipts")
    return stats


tests = [et.parse(xml).getroot() for folder in sets for xml in folder.glob("TEST-*.xml")]
if len(tests) != len({root.get("name") for root in tests}):
    raise SystemExit("Repeated test suite")
for directory in extras:
    files = list(directory.glob("TEST-*.xml"))
    if not files:
        raise SystemExit("Missing additional test report")
if any(int(r.get(name, 0)) for r in tests for name in ["skipped", "failures", "errors"]):
    raise SystemExit("One or more recorded tests did not succeed")
summary = {
    "tests_passed": sum(int(r.get("tests")) for r in tests),
    "opening": summarize("opening-"),
    "longer_path": summarize(""),
    "guard": guard(),
}
print(json.dumps(summary, sort_keys=True, indent=2))
