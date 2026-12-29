"""Read one scrubbed report per line. Never print the original envelope or tool diagnostics."""

import argparse
import json
import re
import subprocess
import sys
from collections import Counter, defaultdict
from pathlib import Path

DIMENSIONS = ("appVersion", "model", "systemVersion")
PROJECTED = {*DIMENSIONS, "buildId", "frames"}
EXPORTED = PROJECTED | {"id", "day", "tier", "safeMode", "kind", "exception", "otherFrames", "title", "episode"}
NAME = r"[A-Za-z_$][A-Za-z_$0-9]*"
FRAME = re.compile(rf"studio\.(?:{NAME}\.)+(?:{NAME}|<init>|<clinit>)")
TRACE = re.compile(r"\s*at\s+([^\s(]+)\([^()]*\)\s*")


def unique_fields(pairs):
    fields = dict(pairs)
    if len(fields) != len(pairs):
        raise ValueError("duplicate field")
    return fields


def integer(value):
    return type(value) is int and 0 <= value <= 2147483647


def accepted_export(row):
    # Match P46.09's closed synthetic registry before starting any external tool.
    return (
        isinstance(row["id"], str) and re.fullmatch("[a-f0-9]{32}", row["id"]) and
        integer(row["day"]) and integer(row["otherFrames"]) and
        row["model"] == "SampleModel" and row["tier"] == "Low" and type(row["safeMode"]) is bool and
        row["kind"] == "Crash" and row["exception"] == "SampleException" and
        row["title"] in ("SampleA", "SampleB") and integer(row["episode"]) and 1 <= row["episode"] <= 255 and
        all(frame == "studio.sample.Main.run" for frame in row["frames"])
    )


def decode(line, exported):
    try:
        line = line.removesuffix(b"\n").removesuffix(b"\r")
        if len(line) > 32768:
            return None
        report = json.loads(line.decode("utf-8"), object_pairs_hook=unique_fields)
        if not isinstance(report, dict) or report.keys() != (EXPORTED if exported else PROJECTED):
            return None
        if not all(integer(report[field]) for field in ("appVersion", "buildId", "systemVersion")):
            return None
        if report["model"] not in ("SampleModel", "Other") or not report["systemVersion"]:
            return None
        frames = report["frames"]
        if not isinstance(frames, list) or not 1 <= len(frames) <= 32:
            return None
        if exported:
            if not accepted_export(report) or json.dumps(report, separators=(",", ":")).encode() != line:
                return None
        elif not all(isinstance(f, str) and len(f) <= 256 and FRAME.fullmatch(f) for f in frames):
            return None
        return {key: report[key] for key in (*DIMENSIONS, "buildId", "frames")}
    except (ValueError, RecursionError):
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
    reports = (decode(line, args.mappings is not None) for line in sys.stdin.buffer)
    if args.mappings is not None:
        root = args.mappings.resolve()
        for row in reports:
            print(json.dumps(restore(row, root) or {"unreadable": True}))
    else:
        print(json.dumps(group(reports), sort_keys=True, indent=2))
