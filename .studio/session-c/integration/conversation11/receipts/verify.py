"""Check the allowlist, status, counters and digests of this portable aggregate receipt."""
import hashlib
import json
from pathlib import Path
import sys

root = Path(__file__).resolve().parent
allow = {"metrics.json", "coverage.json", "suites.json", "README.md", "verify.py"}


def require(ok, kind):
    if not ok:
        sys.exit(f"Invalid receipt — {kind}")


require({p.name for p in root.iterdir()} == allow | {"manifest.sha256"}, "unexpected material")
records = (root / "manifest.sha256").read_text().splitlines()
require(len(records) == len(allow), "missing file")
seen = set()
for line in records:
    expected, name = line.split("  ")
    require(name in allow and name not in seen, "unexpected file")
    part = root / name
    require(part.is_file() and not part.is_symlink(), "invalid file")
    require(hashlib.sha256(part.read_bytes()).hexdigest() == expected, "changed file")
    seen.add(name)
require(seen == allow, "incomplete allowlist")
metrics = json.loads((root / "metrics.json").read_text())
coverage = json.loads((root / "coverage.json").read_text())
suites = json.loads((root / "suites.json").read_text())
require(sum(suites.values()) == metrics["tests_passed"], "test count")
allowed_cases = {"B11EngineSessionTest": 1, "E1ChatFlowTest": 5, "B11ChatSessionTest": 2, "B11TapStormTest": 1,
                 "AutoSendTest": 3, "ConversationTapTest": 2, "B11AutoSendTest": 4}
require(all(allowed_cases.get(k) == v for k,v in suites.items()), "unexpected suite")
for name, size in {"B11EngineSessionTest": 1, "E1ChatFlowTest": 5, "B11ChatSessionTest": 2, "B11TapStormTest": 1}.items():
    require(suites.get(name) == size, "missing suite")
for kind in ("opening", "longer_path"):
    sample = metrics[kind]
    require(sample["rows_checked"] == 30 and sample["checkpoints"] == 10, "mounted samples")
    require(sample["bottom_counts"] == {"COMPOSER": 9, "OPTIONS": 1}, "mounted controls")
    require(sample["exact_exchange_and_poststep"], "exchange comparison")
    require(sample["accepted_by_controls"] + sample["direct_policy_inputs"] == sample["verified_prefixes"], "journal")
    require(sample["public_frames_compared"] == sample["verified_prefixes"] + 1, "projections")
    require(sample["semantic_actions"] == sample["accepted_by_controls"] + sample["notice_taps"] + sample["semantic_home"], "semantic actions")
    require(sample["accepted_by_controls"] == sample["semantic_sheet_choices"] + sample["semantic_replies"] + sample["semantic_sends"], "accepted controls")
opening = metrics["opening"]
longer = metrics["longer_path"]
require(opening["no_direct_actions"] and opening["verified_prefixes"] == 12 and opening["semantic_actions"] == 24, "opening")
require(opening["direct_routes"] == 0 and opening["direct_policy_inputs"] == 0, "opening route")
require(longer["verified_prefixes"] == 41 and longer["fortieth_hash_matched"], "longer path")
require(not longer["no_direct_actions"] and longer["direct_routes"] == 1 and longer["direct_policy_inputs"] == 8, "longer route")
storm = metrics["guard"]
require(storm["events"] == 500 and storm["accepted"] == storm["journal"] == storm["prefixes"] == 12, "guard storm")
require(all(storm[k] > 0 for k in ("stale", "resize", "competing")), "storm scenarios")
require(not coverage["at_least_40"] and coverage["exhaustive"], "route bounds")
require(coverage["states"] == 220139 and coverage["to_page"] == 84480, "search size")
require(coverage["shortest_before_page"] == 23 and coverage["longest_before_page"] == 31, "missing page")
require(coverage["declined"] == coverage["ended"] == coverage["other"] == 0, "incomplete traversal")
print(f"Verified {sum(suites.values())} successful checks and the aggregate route bounds")
