"""Check the proposed decision and the support state table offline."""
from pathlib import Path

docs = Path(__file__).parent / "docs"
decision = (docs / "decisions/ADR-0014-delivery.md").read_text(encoding="utf-8")
support = (docs / "book2/delivery.md").read_text(encoding="utf-8")
required = (
    "Play Asset Delivery", "first episode's entire unit ships in the base", "Other units are on demand",
    "every required file", "PackDelivery", "100 asset packs per bundle", "1.5 GB compressed download",
    "A pack travels with the app version", "Book 3", "signed manifests",
    "https://support.google.com/googleplay/android-developer/answer/9859372?hl=en",
    "https://developer.android.com/guide/playcore/asset-delivery#asset-updates",
)
for phrase in required:
    if phrase not in " ".join(decision.split()):
        raise ValueError(f"Review ADR-0014 for {phrase!r}")

rows = [[cell.strip() for cell in line.strip("|").split("|")]
        for line in support.splitlines() if line.startswith("|")]
expected = {"Not installed", "Pending", "Downloading", "Waiting for Wi-Fi",
            "Needs confirmation", "Installed", "Failed"}
if rows[:2] != [["State", "What the player can do"], ["---", "---"]]:
    raise ValueError("Missing support table header")
actions = rows[2:]
if any(len(row) != 2 or not all(row) for row in actions):
    raise ValueError("Each state needs a support action")
if len(actions) != len(expected) or {row[0] for row in actions} != expected:
    raise ValueError("Explain all seven states exactly once")
print("2 documents checked, 3 channel constraints, 2 source links, 7 delivery states")
