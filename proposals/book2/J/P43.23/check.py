"""Check the operator guide and pending index offline. This cannot validate LIVE evidence."""
from pathlib import Path
import re

root = Path(__file__).resolve().parent
guide = (root / "tools/live/delivery-live.md").read_text(encoding="utf-8")
index = (root / "docs/book2/pending-live.md").read_text(encoding="utf-8")
proofs = [
    ("internal-release", "internal testing track"),
    ("store-install", "store listing"),
    ("wifi-ready", "Wi-Fi"),
    ("mobile-question", "mobile"),
    ("unit-removed", "remove"),
    ("unit-restored", "again"),
]
if "../../tools/live/delivery-live.md" not in index or any("pending-live" not in doc for doc in (guide, index)):
    raise ValueError("Keep the guide link and pending-live label")
steps = re.split(r"^## ", guide, flags=re.M)[1:]
rows = [line for line in index.splitlines() if line.startswith("| ")][2:]
if len(steps) != len(proofs) + 1 or not steps[-1].startswith("Close the run") or len(rows) != len(proofs):
    raise ValueError("Require six numbered steps, six index rows and a closeout")
for i, ((name, action), step, row) in enumerate(zip(proofs, steps, rows), 1):
    filename = f"{i:02}-{name}.png"
    if not step.startswith(f"{i}. ") or action not in step or "Save " not in step:
        raise ValueError(f"Review action for step {i}")
    if any(re.findall(r"[\w.-]+\.png", text) != [filename] for text in (step, row)):
        raise ValueError(f"Expected {filename} exactly once in step {i} and its index row")
print("Six action and screenshot pairs checked in two documents. No LIVE evidence checked.")
