from pathlib import Path

expected = (
    "CloudSave", "AchievementUnlock", "Purchase", "UsageBatch", "CrashReport",
    "DeletionRequest", "ConfigurationFetch", "StatisticsFetch",
)
path = Path(__file__).parent / "docs/book2/outbound.md"


def valid(lines):
    rows = [[field.strip() for field in line.split("|")[1:-1]] for line in lines]
    return (
        all(line.startswith("|") and line.endswith("|") for line in lines)
        and all(len(row) == 6 and all(row) for row in rows)
        and tuple(row[0] for row in rows) == expected
    )


body = [line for line in path.read_text(encoding="utf-8").splitlines() if line.startswith("|")][2:]
if not valid(body):
    raise SystemExit("Expected eight named rows of six nonempty cells")
bad = [body[1:], body + body[:1], body[:-1] + body[:1], [body[0].replace("Save snapshot", "")] + body[1:]]
if any(valid(case) for case in bad):
    raise SystemExit("Invalid outbound table accepted")
print("Outbound draft passed 8 x 6 cells and rejected 4 invalid tables")
