"""P50.11 review candidates from approved Kotlin inputs and optional, resolved observations."""
import argparse
import hashlib
import json
from collections import Counter
from dataclasses import asdict, dataclass
from pathlib import Path

from loc_report import approved_file, cleaned, functions


@dataclass(frozen=True)
class Snapshot:
    source_sha256: str
    files: tuple
    lines: tuple
    candidates: tuple
    observed_kinds: tuple = ()


def scan(root, paths):
    """Read each explicit source once. Missing, ambiguous and excluded paths invalidate the inventory."""
    root = root.resolve(strict=True)
    totals = Counter()
    lengths = {}
    hashes, findings = [], []
    for name in sorted(paths):
        parts = name.split("/")
        if (not name.endswith(".kt") or name in lengths or parts.count("src") != 1
                or not 0 < parts.index("src") <= len(parts) - 3
                or {"", ".", "..", "titles", "builders", "proposals"} & {p.casefold() for p in parts}
                or "\\" in name):
            raise ValueError("expected unique module Kotlin paths")
        path = approved_file(root, name)
        if path is None:
            raise ValueError("expected regular Kotlin files below root")
        data = path.read_bytes()
        hashes.append((name, hashlib.sha256(data).hexdigest()))
        raw = data.decode("utf-8").replace("\r\n", "\n").replace("\r", "\n")
        length = lengths[name] = raw.count("\n") + int(bool(raw) and not raw.endswith("\n"))
        totals[name.split("/src/")[0]] += length
        if length > 300:
            findings.append(("file", name, 1, "", length))
        for symbol, line, size in functions(cleaned(raw)):
            if size > 40:
                findings.append(("function", name, line, symbol, size))
    if not hashes:
        raise ValueError("empty inventory")
    digest = hashlib.sha256(json.dumps(hashes, separators=(",", ":")).encode()).hexdigest()
    return Snapshot(digest, tuple(lengths.items()), tuple(sorted(totals.items())), tuple(findings))


def resolve(snapshot, source_sha256, rows):
    """Consume detached compiler and coverage counts. Never deduce semantics from token matches."""
    lengths = dict(snapshot.files)
    if snapshot.observed_kinds or snapshot.source_sha256 != source_sha256:
        raise ValueError("observations belong to different sources")
    findings = list(snapshot.candidates)
    seen = set()
    for kind, name, line, symbol, *counts in rows:
        key = kind, name, line, symbol
        if (not isinstance(kind, str) or not isinstance(name, str)
                or not isinstance(symbol, str) or not symbol.strip() or not symbol.isprintable()
                or type(line) is not int or not 1 <= line <= lengths.get(name, 0) or key in seen
                or any(type(n) is not int or n < 0 for n in counts)):
            raise ValueError("invalid or duplicate observation")
        seen.add(key)
        match kind, counts:
            case "interface", [real, fake]:
                candidate = real == 1 and fake == 0
            case "public" | "branch", [hits]:
                candidate = hits == 0
            case "parameter", [calls, values] if values <= calls and bool(calls) == bool(values):
                candidate = values == 1
            case "type", [callers, tests]:
                candidate = symbol.casefold().endswith(("manager", "coordinator", "policy"))
                if candidate and callers == 1 and tests == 0:
                    key = ("fold", name, line, symbol)
            case _:
                raise ValueError("unknown or inconsistent observation")
        if candidate:
            findings.append((*key, *counts))
    if not seen:
        raise ValueError("empty observations")
    kinds = tuple(sorted({row[0] for row in seen}))
    return Snapshot(source_sha256, snapshot.files, snapshot.lines, tuple(sorted(findings)), kinds)


def by_module(snapshot):
    """Sparse candidate counts only. Missing rows carry no proof of absence."""
    counts = {m: Counter() for m, _ in snapshot.lines}
    for kind, name, *_ in snapshot.candidates:
        counts[name.split("/src/")[0]][kind] += 1
    return counts


def compare(before, after, decisions):
    """One decision per distinct measured finding. Never infer approval or gate status."""
    if dict(before.files).keys() != dict(after.files).keys():
        raise ValueError("cannot compare different file inventories")
    old, new = dict(before.lines), dict(after.lines)
    first, last = set(before.candidates), set(after.candidates)
    if set(decisions) != first | last:
        raise ValueError("missing or stale decisions")
    rows = []
    for key in sorted(first | last):
        reason = decisions[key]
        if not isinstance(reason, str) or not reason.strip() or not reason.isprintable():
            raise ValueError("expected one printable line per decision")
        rows.append((key, key in first, key in last, reason))
    return {
        "sources": [before.source_sha256, after.source_sha256],
        "observed_kinds": [before.observed_kinds, after.observed_kinds],
        "candidate_counts": [by_module(before), by_module(after)],
        "module_lines": [(m, old.get(m, 0), new.get(m, 0)) for m in sorted(old.keys() | new.keys())],
        "net_lines_removed": sum(old.values()) - sum(new.values()),
        "decisions": rows,
        "fold_pending": sorted(key for key in last if key[0] == "fold") if "type" in after.observed_kinds else None,
    }


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("root", type=Path)
    parser.add_argument("paths", nargs="+")
    args = parser.parse_args()
    try:
        summary = scan(args.root, args.paths)
    except (OSError, ValueError, RecursionError):
        parser.error("cannot inspect the selected Kotlin sources")
    print(json.dumps(asdict(summary), sort_keys=True, indent=2))
