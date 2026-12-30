from pathlib import Path

expected = (
    "CloudSave", "AchievementUnlock", "Purchase", "UsageBatch", "CrashReport",
    "DeletionRequest", "ConfigurationFetch", "StatisticsFetch",
)


def table(pocket):
    path = Path(__file__).parent.parent / pocket / "docs/book2/outbound.md"
    return [line for line in path.read_text(encoding="utf-8").splitlines() if "|" in line]


previous = table("P45.01")


def valid(lines):
    rows = [[field.strip() for field in line.split("|")[1:-1]] for line in lines[2:]]
    return (
        lines[:5] == previous
        and all(line.startswith("|") and line.endswith("|") for line in lines)
        and all(len(row) == 6 and all(row) for row in rows)
        and tuple(row[0] for row in rows) == expected
    )


body = table("P46.01")
if not valid(body):
    raise SystemExit("Expected the exact P45.01 table followed by five named rows of six nonempty cells")
blank = body[-1].split("|")
blank[2] = " "
bad = [body[:-1], body + body[-1:], body[:-1] + body[-2:-1], body[:-1] + ["|".join(blank)]]
for index in range(2, 5):
    changed = body.copy()
    fields = changed[index].split("|")
    fields[-2] = " Different consent "
    changed[index] = "|".join(fields)
    bad.append(changed)
if any(valid(case) for case in bad):
    raise SystemExit("Invalid outbound table accepted")
print(f"Outbound draft matched P45.01, passed 8 x 6 cells and rejected {len(bad)} invalid tables")
