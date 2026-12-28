#!/usr/bin/env python3
"""Read-only Book 1 audit. Run from a full clone with the committed pocket index."""
import argparse
import csv
import json
import re
import subprocess
import sys
from collections import Counter
from graphlib import CycleError, TopologicalSorter
from pathlib import Path

IDS = tuple(f"P{phase:02d}.{part:02d}" for phase in range(1, 26) for part in range(1, 26))
# These prerequisites still apply after the final rows leave the open inventory.
FINAL_PARENTS = {
    "P25.24": ("P25.19", "P01.18"),
    "P25.25": ("P25.04", "P25.05", "P25.07", "P25.11", "P25.14", "P25.22", "P25.23", "P25.24"),
}
HEADER = ["id", "status", "commit", "date", "checks", "notes"]
NUMBER = re.compile(r"(?<![\w.])[+-]?(?:\d+(?:\.\d+)?|\.\d+)(?:%|[a-zA-Z]{1,4})?(?![\w.])")
ARTIFACT = re.compile(
    r"(?<![\w./\\:+-])(?:[\w.-]+/)*[\w.-]+\."
    r"(?:json|xml|html|md|csv|png|log|tsv|api|zip|apk|aab)(?![\w/\\-]|\.[\w.])"
)
POCKET = re.compile(r"\bP\d{2}\.\d{2}\b")

PLACEHOLDERS = {"", "-", "—", "0", "pending", "pending-device", "false", "no", "none", "n/a", "tbd", "unknown",
                "unverified"}
DEVIATION = re.compile(r"(?i)\b(?:deviation|alternative|different approach)[ \t]*:[ \t]*([^\r\n|;]*)")


def report_path(root, relative, *, directory=False):
    """Only regular entries under the selected root can supply audit evidence."""
    name = Path(relative)
    if name.is_absolute() or ".." in name.parts or any(p.casefold() == "builders" for p in name.parts):
        return None
    path = root / name
    try:
        if path.resolve(strict=True) != path:
            return None
        valid = path.is_dir() if directory else path.is_file()
    except (OSError, RuntimeError, ValueError):
        return None
    return path if valid else None


def _pending_rows(path):
    """Cross-references and completed rows are not pending device checks."""
    if path is None:
        return
    for row in path.read_text(encoding="utf-8").splitlines():
        fields = [cell.strip().strip("`") for cell in row.strip().strip("|").split("|")]
        if len(fields) >= 2 and POCKET.fullmatch(fields[0]) and fields[-1].casefold() in {"pending", "pending-device"}:
            yield fields[0]


def pending_ids(path):
    return set(_pending_rows(path))


def candidate_tree(root, revision):
    """Bind a fresh audit to the published tree, including files outside the ledger."""
    head, tree = subprocess.check_output(
        ["git", "rev-parse", "HEAD", "HEAD^{tree}"], cwd=root, encoding="utf-8"
    ).splitlines()
    if head != revision or subprocess.check_output(
        ["git", "status", "--porcelain", "--ignored", "--untracked-files=all", "--ignore-submodules=none"], cwd=root
    ):
        sys.exit("Audit requires the selected revision with no local changes or extra evidence")
    return tree


def history(root):
    shallow = subprocess.check_output(["git", "rev-parse", "--is-shallow-repository"], cwd=root, encoding="utf-8")
    if shallow.strip() != "false":
        sys.exit("Ledger audit requires full history to check unique commit references")
    lines = subprocess.check_output(
        ["git", "log", "HEAD", "--format=%H%x09%s"], cwd=root, encoding="utf-8"
    )
    return dict(line.split("\t", 1) for line in lines.splitlines())


def matches_commit(key, value, commits):
    if value == ":/^" + key + ":":
        return sum(subject.startswith(key + ":") for subject in commits.values()) == 1
    if not re.fullmatch(r"[0-9a-f]{7,40}", value):
        return False
    matches = [subject for sha, subject in commits.items() if sha.startswith(value)]
    return len(matches) == 1 and matches[0].startswith(key + ":")


def measured(value, root):
    # The import placeholder counts files and dependencies even when no check ran.
    if re.search(r"(?i)\bunverified\b", value):
        return False
    # IDs, commit references and version strings alone cannot stand in for measurements.
    without_ids = POCKET.sub("", value)
    without_ids = re.sub(r"(?i)(?:^|[;|])\s*(?:device|date|commit|sha)\s*=[^;|]*", "", without_ids)
    without_ids = re.sub(r"\b\d{4}-\d{2}-\d{2}\b", "", without_ids)
    without_ids = re.sub(r"(?i)\b[A-Z]+[ \t]*#[ \t]*\d+\b", "", without_ids)
    without_ids = ARTIFACT.sub("", without_ids)
    without_ids = re.sub(r"\b(?:v?\d+\.\d+\.\d+|(?=[0-9a-f]*[a-f])[0-9a-f]{7,40})\b", "", without_ids)
    without_ids = re.sub(r"(?i)\b(?:commit|sha)\s*=\s*[0-9a-f]{7,40}\b", "", without_ids)
    if NUMBER.search(without_ids):
        return True
    for name in ARTIFACT.findall(value):
        if report_path(root, name) is not None:
            return True
        if re.fullmatch(r"ADR-[0-9]{4}-[a-z0-9-]+\.md", name):
            if report_path(root, "docs/decisions/" + name) is not None:
                return True
    return False


def device_check(spec):
    return spec["kind"] == "DEV" or (
        spec["kind"] == "BUILD" and "pending-device" in spec.get("text", "").lower()
    )


def check_results(key, specs, raw, root):
    """A legacy aggregate is sufficient only when it covers one non-device check."""
    kinds = [s["kind"] for s in specs if not device_check(s)]
    if not kinds:
        return []
    # Multi-check rows use KIND#n=value, indexed separately within each kind.
    pairs = re.findall(r"(?:^|[;|])\s*([A-Z]+#\d+)\s*=\s*([^;|]*)", raw)
    if len(kinds) == 1 and not pairs:
        return [] if measured(raw, root) else [f"{key} lacks measured {kinds[0]} evidence"]
    labels = dict(pairs)
    problems = [] if len(pairs) == len(labels) else [f"{key} duplicate check label"]
    seen = Counter()
    for kind in kinds:
        seen[kind] += 1
        label = f"{kind}#{seen[kind]}"
        if not measured(labels.get(label, ""), root):
            problems.append(f"{key} unverified {label}")
    return problems


def placeholder(value):
    # A punctuated status is still a placeholder. Keep prose about pending-device measurements.
    label = value.strip().strip("`*_").strip().casefold()
    status = re.match(r"unverified_*\b|pending-device[`*_]*\s*(?:-\s|[^\w\s`*-])", label)
    return label in PLACEHOLDERS or status is not None


def named_device(value):
    # A formatted status with a trailing explanation still supplies no handset name.
    name = re.split(r":|\s+[–—-]\s+", value, maxsplit=1)[0].strip(" \t\r\n`*_~.!?")
    return name.casefold() != "ok" and not placeholder(name)


def resolved(note, commits):
    reply = re.search(r"(?im)^Owner acknowledgement:[ \t]*(.+)$", note)
    if reply and not placeholder(reply[1]):
        return True
    found = re.search(r"(?im)^Resolved:[ \t]*([0-9a-f]{7,40})[ \t]*$", note)
    return bool(found and sum(sha.startswith(found[1]) for sha in commits) == 1)


def github_wait(key, row, checks):
    # The owner assigned exactly two workflow results to the pending-device queue.
    if row["status"] != "pending-device" or key not in {"P01.16", "P11.21"}:
        return False
    if "waits for the first green run on github" not in row["notes"].casefold():
        return False
    return len(checks) == 2 and checks[-1]["kind"] == {"P01.16": "DOC", "P11.21": "BUILD"}[key]


def audit(root, rows, index, commits):
    root = root.resolve()
    errors = []
    counts = Counter()
    deviations = []
    definitions = {p["id"]: p["checks"] for p in index}
    deps = {p["id"]: p.get("deps", ()) for p in index}
    status_by_id = {row["id"]: row["status"] for row in rows}
    if len(index) != len(IDS) or set(definitions) != set(IDS):
        errors.append("expected the complete unique Book 1 index")
    for key, parents in FINAL_PARENTS.items():
        actual = deps.get(key)
        if not isinstance(actual, list) or not all(isinstance(parent, str) for parent in actual):
            deps[key] = ()
        if Counter(deps[key]) != Counter(parents):
            errors.append(f"{key} mismatched direct parents")
    try:
        TopologicalSorter(deps).prepare()
    except CycleError as cycle:
        errors.append("cyclic pocket dependencies: " + " -> ".join(cycle.args[1]))
    pending = Counter(_pending_rows(report_path(root, "docs/book1/pending-device.md")))
    expected_pending = set()
    seen = Counter(row["id"] for row in rows)
    for key in sorted(set(IDS) | set(seen)):
        if key not in IDS:
            errors.append("unexpected pocket ID in ledger")
        elif seen[key] != 1:
            errors.append(f"{key} rows={seen[key]}")
    for row in rows:
        key, status = row["id"], row["status"]
        if key not in IDS or key not in definitions:
            continue
        if not matches_commit(key, row["commit"], commits):
            errors.append(f"{key} missing or mismatched reachable commit")
        if status == "waiting":
            errors.append(f"{key} awaiting acceptance")
        elif status not in {"done", "blocked", "pending-device"}:
            errors.append(f"{key} unknown status")
        if status in {"done", "pending-device"}:
            allowed = {"done", "pending-device"}
            if status == "pending-device":
                allowed.add("waiting")  # A waiting parent already fails the audit and can share a device queue.
            for parent in deps[key]:
                if status_by_id.get(parent) not in allowed:
                    errors.append(f"{key} requires {parent}")
        checks = definitions[key]
        counts.update(c["kind"] for c in checks)
        if status == "blocked":
            if report_path(root, f"docs/blockers/{key}.md") is None:
                errors.append(f"{key} missing blocker")
        workflow = github_wait(key, row, checks)
        # Keep the earlier check live. Only the upstream run itself can wait.
        installation = (key == "P13.01" and len(checks) == 2 and checks[-1]["kind"] == "BUILD"
                        and checks[-1].get("text") == "debug build installs and shows the hub placeholder")
        required = checks[:-1] if workflow or (installation and status == "pending-device") else checks
        errors.extend(check_results(key, required, row["checks"], root))
        has_device = workflow or installation or any(device_check(c) for c in checks)
        if has_device:
            devices = re.findall(r"(?i)(?:^|[;|])\s*device\s*=([^;|]*)", row["checks"])
            recorded = devices and all(map(named_device, devices))
            if status == "done" and not recorded:
                errors.append(f"{key} device not named")
            elif status != "done":
                expected_pending.add(key)
                if key not in pending:
                    errors.append(f"{key} missing from pending-device.md")
        elif status == "pending-device":
            errors.append(f"{key} has no DEV check")
        for match in DEVIATION.finditer(row["notes"]):
            reason = match[1].strip()
            if placeholder(reason):
                errors.append(f"{key} missing deviation reason")
            else:
                deviations.append((key, reason))
    for key, count in sorted(pending.items()):
        if count > 1:
            errors.append(f"{key} duplicate in pending-device.md")
        if key not in expected_pending:
            errors.append(f"{key} unexpected in pending-device.md")
    folder = report_path(root, "docs/blockers", directory=True)
    if folder is None and ((root / "docs/blockers").exists() or (root / "docs/blockers").is_symlink()):
        errors.append("invalid blocker directory")
    for note in sorted(folder.glob("P*.md")) if folder else ():
        if note.stem not in IDS or report_path(root, note.relative_to(root)) is None:
            errors.append("invalid blocker path")
        elif note.stem not in seen or not resolved(note.read_text(encoding="utf-8"), commits):
            errors.append(f"{note.stem} unresolved or unacknowledged blocker")
    return errors, counts, deviations


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path.cwd())
    args = parser.parse_args()
    root = args.root.resolve()
    ledger = report_path(root, "docs/ledger.csv")
    catalog = report_path(root, "docs/book1/pockets.json")
    if ledger is None or catalog is None:
        sys.exit("Expected regular ledger and pocket index files under the selected root")
    with ledger.open(encoding="utf-8", newline="") as f:
        reader = csv.DictReader(f, strict=True)
        if reader.fieldnames != HEADER:
            sys.exit("Unexpected ledger header")
        rows = list(reader)
    if any(None in row or None in row.values() for row in rows):
        sys.exit("Malformed ledger row")
    index = json.loads(catalog.read_text(encoding="utf-8"))
    problems, totals, deviations = audit(root, rows, index, history(root))
    print("status", dict(sorted(Counter(row["status"] for row in rows).items())))
    print("rows", len(rows), "checks", dict(sorted(totals.items())), "issues", len(problems))
    for key, reason in deviations:
        print(key, reason)
    for problem in problems:
        print(problem, file=sys.stderr)
    return int(bool(problems))


if __name__ == "__main__":
    sys.exit(main())
