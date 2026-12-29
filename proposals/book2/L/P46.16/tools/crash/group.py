"""Read one scrubbed report per line. Never print the original envelope or tool diagnostics."""

import argparse
import json
import re
import subprocess
import sys
from collections import Counter, defaultdict
from pathlib import Path

DIMENSIONS = ("appVersion", "model", "systemVersion")
NAME = r"[A-Za-z_$][A-Za-z_$0-9]*"
FRAME = re.compile(rf"studio\.(?:{NAME}\.)+(?:{NAME}|<init>|<clinit>)")
TRACE = re.compile(r"\s*at\s+([^\s(]+)\([^()]*\)\s*")


def decode(line):
    try:
        report = json.loads(line)
        if not isinstance(report, dict) or "unreadable" in report:
            return None
        for field in ("appVersion", "buildId", "systemVersion"):
            value = report[field]
            if type(value) is not int or not 0 <= value <= 2147483647:
                return None
        if report["model"] not in ("SampleModel", "Other") or not report["systemVersion"]:
            return None
        frames = report["frames"]
        if not isinstance(frames, list) or not 1 <= len(frames) <= 32:
            return None
        if all(isinstance(f, str) and len(f) <= 256 and FRAME.fullmatch(f) for f in frames):
            return {key: report[key] for key in (*DIMENSIONS, "buildId", "frames")}
    except (KeyError, ValueError, RecursionError):
        return None


def restore(report, root):
    if report is None:
        return None
    mapping = root / str(report["appVersion"]) / str(report["buildId"]) / "mapping.txt"
    trace = "".join(f"\tat {frame}(Unknown Source)\n" for frame in report["frames"])
    try:
        if not mapping.is_file():
            return None
        result = subprocess.run(
            ["retrace", str(mapping)], input=trace, capture_output=True, check=True, encoding="utf-8", timeout=30
        )
    except (OSError, subprocess.SubprocessError, UnicodeError):
        return None
    restored = []
    for line in result.stdout.splitlines():
        if not line.strip():
            continue
        match = TRACE.fullmatch(line)
        if not match or not FRAME.fullmatch(match[1]) or len(match[1]) > 256:
            return None
        restored.append(match[1])
    # Without line numbers, never guess between alternatives or incomplete stacks.
    if len(restored) != len(report["frames"]):
        return None
    return {**report, "frames": restored}


def group(reports):
    groups = defaultdict(list)
    unreadable = []
    for number, report in enumerate(reports, 1):
        if report is None:
            unreadable.append(number)
        else:
            groups[tuple(report["frames"][:2])].append(report)
    ranked = sorted(groups, key=lambda key: (-len(groups[key]), key))
    top = []
    for key in ranked[:10]:
        rows = groups[key]
        counts = {field: Counter(row[field] for row in rows) for field in DIMENSIONS}
        top.append({"frames": key, "count": len(rows), **counts})
    return {"groups": top, "unreadable": unreadable}


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--mappings", type=Path, help="restore reports using the private mapping tree")
    args = parser.parse_args()
    reports = map(decode, sys.stdin.buffer)
    if args.mappings is not None:
        root = args.mappings.resolve()
        for row in reports:
            print(json.dumps(restore(row, root) or {"unreadable": True}))
    else:
        print(json.dumps(group(reports), sort_keys=True, indent=2))
