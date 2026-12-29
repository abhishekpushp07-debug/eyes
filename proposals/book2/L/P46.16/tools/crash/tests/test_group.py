import json
import os
from pathlib import Path
import subprocess
import sys
from tempfile import TemporaryDirectory
import unittest

TOOLS = Path(__file__).resolve().parents[1]


def fixture(frame, n=0):
    return dict(appVersion=1 + n % 2, buildId=2, model="Other" if n % 3 else "SampleModel", systemVersion=30 + n % 2,
                frames=["studio.a.run", frame, f"studio.a.tail{n}"])


def export():
    return dict(id="a" * 32, day=9, appVersion=1, buildId=2, model="SampleModel", systemVersion=30,
                tier="Low", safeMode=False, kind="Crash", exception="SampleException",
                frames=["studio.sample.Main.run"] * 2, otherFrames=1, title="SampleA", episode=1)


def compact(row):
    return json.dumps(row, separators=(",", ":")).encode()


def retrace(rows, script="sed 's/studio.sample.Main.run/studio.App.run/g'", expect_call=True):
    with TemporaryDirectory(prefix="sample root ") as directory:
        root = Path(directory)
        tool = root / "retrace"
        tool.write_text('#!/bin/sh\ntouch called\ntest "$(cat "$1")" = sample || exit 1\n' + script + "\n")
        tool.chmod(0o700)
        mapping = root / "1" / "2"
        mapping.mkdir(parents=True)
        (mapping / "mapping.txt").write_text("sample")
        source = root / "input.jsonl"
        source.write_bytes(b"".join((r if isinstance(r, bytes) else compact(r)) + b"\n" for r in rows))
        result = subprocess.run(
            ["sh", TOOLS / "retrace.sh", root, source], cwd=root,
            env={**os.environ, "PATH": directory + ":" + os.environ["PATH"]}, capture_output=True, check=True
        )
        if (root / "called").exists() != expect_call or result.stderr or b"omit" in result.stdout:
            raise AssertionError("unexpected invocation or output")
        return result.stdout


def summarize(lines):
    result = subprocess.run([sys.executable, TOOLS / "group.py"], input=lines, capture_output=True, check=True)
    return json.loads(result.stdout)


class CrashGroups(unittest.TestCase):
    def test_twenty_reports(self):
        counts = [6, 5, 4, 3, 2]
        rows = [fixture(f"studio.b.f{i}", n) for i, count in enumerate(counts) for n in range(count)]
        report = summarize(b"".join(json.dumps(row).encode() + b"\n" for row in reversed(rows)))
        self.assertEqual(report["unreadable"], [])
        for i, group in enumerate(report["groups"]):
            self.assertEqual(group["frames"], ["studio.a.run", f"studio.b.f{i}"])
        self.assertEqual([g["count"] for g in report["groups"]], counts)
        self.assertEqual(report["groups"][0]["appVersion"], {"1": 3, "2": 3})
        self.assertEqual(report["groups"][0]["systemVersion"], {"30": 3, "31": 3})
        self.assertEqual(report["groups"][0]["model"], {"SampleModel": 2, "Other": 4})

    def test_limit_ties_and_bad_rows(self):
        rows = [fixture(f"studio.b.f{i:02}") for i in reversed(range(12))]
        rows.append({**rows[0], "appVersion": True})
        report = summarize(b"".join(json.dumps(row).encode() + b"\n" for row in rows) + b"\xff\n")
        self.assertEqual(report["unreadable"], [13, 14])
        self.assertEqual([g["frames"][1] for g in report["groups"]], [f"studio.b.f{i:02}" for i in range(10)])

    def test_retrace_and_missing_mapping(self):
        row = export()
        rows = [row, {**row, "appVersion": 2}, {**row, "buildId": 3}, {**row, "frames": []}]
        restored = retrace(rows)
        self.assertEqual(json.loads(restored.splitlines()[0]), {
            "appVersion": 1, "buildId": 2, "model": "SampleModel", "systemVersion": 30,
            "frames": ["studio.App.run", "studio.App.run"]
        })
        report = summarize(restored)
        self.assertEqual(report["groups"][0]["frames"], ["studio.App.run", "studio.App.run"])
        self.assertEqual(report["unreadable"], [2, 3, 4])

    def test_only_collector_rows_reach_retrace(self):
        row = export()
        invalid = [
            {"message": "omit"}, {"id": "omit"}, {"day": False}, {"model": "Other"}, {"tier": "High"},
            {"safeMode": 0}, {"kind": "Other"}, {"exception": "omit"}, {"otherFrames": -1},
            {"title": "Other"}, {"episode": 256}, {"frames": ["studio.a.next"]}, {"frames": row["frames"] * 17},
            {"buildId": True}, {"systemVersion": 0}, {"appVersion": 2147483648}
        ]
        rows = [{**row, **change} for change in invalid]
        rows += [{k: v for k, v in row.items() if k != "day"}, fixture("studio.a.next"),
                 b'{"id":"omit",' + compact(row)[1:], json.dumps(row).encode(), b'\xff', b'']
        restored = retrace(rows, expect_call=False)
        self.assertEqual(restored.splitlines(), [b'{"unreadable": true}'] * len(rows))

    def test_raw_export_cannot_bypass_missing_mapping(self):
        projected = fixture("studio.b.next")
        rows = [compact(export()), compact({**projected, "message": "omit"}),
                b'{"model":"omit",' + compact(projected)[1:], compact(projected)]
        report = summarize(b"\n".join(rows))
        self.assertEqual(report["unreadable"], [1, 2, 3])
        self.assertEqual([group["count"] for group in report["groups"]], [1])

    def test_failed_ambiguous_or_partial_retrace(self):
        for script in ("echo omit >&2; exit 1", "head -1", "cat; echo 'or studio.Other.run'", "sed s/studio/other/"):
            with self.subTest(script=script):
                report = summarize(retrace([export()], script))
                self.assertEqual(report, {"groups": [], "unreadable": [1]})


if __name__ == "__main__":
    unittest.main()
