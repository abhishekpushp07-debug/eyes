"""Check the proposed document set, independent of the future adapter scanner."""
from pathlib import Path

docs = Path(__file__).parent / "docs"
adr = (docs / "decisions/ADR-0015-identity-and-cloud.md").read_text(encoding="utf-8")
accounts = (docs / "book2/accounts.md").read_text(encoding="utf-8")
outbound = (docs / "book2/outbound.md").read_text(encoding="utf-8")

for phrase in ("studio keeps no accounts", "platform's games profile", "Only an explicit yes",
               "Android device backup remains unchanged", "system's own setting"):
    if phrase not in " ".join(adr.split()):
        raise ValueError(f"ADR needs review for {phrase}")
if not accounts.strip():
    raise ValueError("Missing account rules")
rows = [[cell.strip() for cell in line.strip().strip("|").split("|")]
        for line in outbound.splitlines() if "|" in line]
header, separator, *data = rows
if header != "Kind What Where When Why Consent".split() or separator != ["---"] * 6:
    raise ValueError("Expected the six outbound columns")
if sorted(row[0] for row in data) != ["AchievementUnlock", "CloudSave"]:
    raise ValueError("Expected exactly one row per allowed kind")
if any(len(row) != 6 or not all(row) for row in data):
    raise ValueError("Every row must fill all six columns")
print("3 documents checked, 2 outbound kinds, 6 columns")
