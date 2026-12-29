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
        with TemporaryDirectory(prefix="sample root ") as directory:
            root = Path(directory)
            tool = root / "retrace"
            tool.write_text("""#!/bin/sh
test "$(cat "$1")" = sample || exit 1
sed 's/studio.a.run/studio.App.run/g'
""")
            tool.chmod(0o700)
            mapping = root / "1" / "2"
            mapping.mkdir(parents=True)
            (mapping / "mapping.txt").write_text("sample")
            row = {**fixture("studio.b.next"), "id": "omit", "exception": "omit"}
            rows = [row, {**row, "appVersion": 2}, {**row, "buildId": 3}, {**row, "frames": []}]
            export = root / "input.jsonl"
            export.write_text("".join(json.dumps(r) + "\n" for r in rows))
            result = subprocess.run(
                ["sh", TOOLS / "retrace.sh", root, export],
                env={**os.environ, "PATH": directory + ":" + os.environ["PATH"]}, capture_output=True, check=True
            )
            self.assertNotIn(b"omit", result.stdout)
            report = summarize(result.stdout)
            self.assertEqual(report["groups"][0]["frames"], ["studio.App.run", "studio.b.next"])
            self.assertEqual(report["unreadable"], [2, 3, 4])


if __name__ == "__main__":
    unittest.main()
