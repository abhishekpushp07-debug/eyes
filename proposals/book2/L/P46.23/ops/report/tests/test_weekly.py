"""Run python3 -B -m unittest discover -s tests from ops/report."""

import os
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

from weekly import read_input, render, write_report


class WeeklyTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.addCleanup(os.chdir, Path.cwd())
        os.chdir(temp.name)
        scope = dict(title="SampleA", titleVersion=2)
        self.index = dict(**scope, questions={})
        self.week = dict(**scope, firstDay=11, daily=[], stops={},
                         sessions={"3": dict(total=20, crashed=1), "4": dict(total=0, crashed=0)},
                         groups=[dict(frames=[f"studio.sample.f{i}"], count=i) for i in range(1, 4)])
        for ep in range(1, 7):
            self.week["stops"][str(ep)] = {"2": ep}
            for day in (11, 17):
                questions = {}
                for q in (1, 2):
                    n = 2 * ep + q
                    self.index["questions"][f"{ep}.{q}"] = dict(line=1000 + n, lastStep=2)
                    questions[str(q)] = dict(answered=20, hintSteps=[20 - n, 0, n] + [0] * 13)
                lengths = [0] * 8
                lengths[3 if day == 11 else 5] = 20
                self.week["daily"].append(dict(**scope, day=day, episode=ep, lengths=lengths,
                                               questions=questions, decisions={"2": {"0": 7, "1": 13}}))

    def test_fixture_week(self):
        file = write_report(self.week, self.index)
        page = file.read_text("utf-8")
        self.assertEqual(file.stat().st_mode & 0o077, 0)
        self.assertEqual(page.count("<table>"), 5)
        for ep in range(1, 7):
            self.assertIn(f"<td>{ep}</td><td>{40 + ep}</td><td>40</td><td>Q2 × {ep}</td>", page)
        self.assertEqual(page.count("75–179 s"), 6)
        self.assertEqual(page.count("#0 × 14, #1 × 26"), 6)
        lines = [page.index(f"<td>{n}</td>") for n in range(1014, 1004, -1)]
        self.assertEqual(lines, sorted(lines))
        self.assertNotIn("1004", page)
        self.assertIn("95.0%", page)
        self.assertEqual(page.count("studio.sample.f"), 3)
        self.assertLess(page.index("sample.f3"), page.index("sample.f2"))

    def test_rollover_drops_withdrawn_groups_and_old_funnel(self):
        out = write_report(self.week, self.index)
        self.assertIn("studio.sample.f3", out.read_text("utf-8"))
        revised = dict(self.week, firstDay=18, daily=[], stops={}, sessions={}, groups=[
            dict(frames=["studio.sample.f3"], count=0),
            dict(frames=["studio.sample.f4"], count=2),
        ])
        write_report(revised, self.index)
        page = out.read_text("utf-8")
        self.assertIn("Days 18–24", page)
        self.assertIn("studio.sample.f4", page)
        self.assertNotIn("studio.sample.f3", page)
        self.assertNotIn("Q2 ×", page)
        self.assertNotIn("95.0%", page)
        revised["groups"][1]["count"] = 0
        write_report(revised, self.index)
        self.assertNotIn("studio.sample.", out.read_text("utf-8"))
        self.assertEqual(list(out.parent.iterdir()), [out])

    def test_invalid_crash_groups_cannot_replace_the_page(self):
        out = write_report(self.week, self.index)
        before = out.read_bytes()
        top = [dict(count=2, frames=("studio.sample.A", "studio.sample.B"))] * 10
        malformed = ("abc", {}, [], [""], ["  "], [None], ["a", "b", "c"])
        for groups in [{}, ""] + [top + [dict(count=1, frames=value)] for value in malformed]:
            with self.subTest(groups=groups), self.assertRaises(ValueError):
                write_report(dict(self.week, groups=groups), self.index)
            self.assertEqual(out.read_bytes(), before)

    def test_missing_evidence_and_escaping(self):
        del self.week["stops"], self.week["sessions"]
        self.week["groups"][0]["frames"] = ["</td><script>"]
        page = render(self.week, self.index)
        self.assertNotIn("<script>", page)
        self.assertIn("&lt;script&gt;", page)
        self.assertIn("<td>Unavailable</td><td>40</td><td>Unavailable</td>", page)
        self.assertNotIn("95.0%", page)

    def test_only_stops_and_open_ended_bucket(self):
        self.week["stops"]["7"] = {"3": 4}
        for row in self.week["daily"]:
            row["lengths"] = [0] * 7 + [20]
        page = render(self.week, self.index)
        self.assertIn("<td>7</td><td>4</td><td>0</td><td>Q3 × 4</td><td>—</td>", page)
        self.assertEqual(page.count("≥900 s"), 6)

    def test_reject_bad_inputs_before_replacement(self):
        out = write_report(self.week, self.index)
        before = out.read_bytes()
        row = self.week["daily"][0]
        for extra in (row, dict(row, day=18), dict(row, day=12, titleVersion=1), dict(row, day=12, lengths=[-1]*8)):
            with self.assertRaises(ValueError):
                write_report(dict(self.week, daily=self.week["daily"] + [extra]), self.index)
        with self.assertRaises(ValueError):
            write_report(self.week, dict(self.index, titleVersion=1))
        with patch("weekly.os.replace", side_effect=OSError), self.assertRaises(OSError):
            write_report(self.week, self.index)
        self.assertEqual(out.read_bytes(), before)
        self.assertEqual(list(out.parent.iterdir()), [out])

    def test_version_types_and_stop_bounds(self):
        self.week["titleVersion"] = self.index["titleVersion"] = 1
        for row in self.week["daily"]:
            row["titleVersion"] = 1
        with self.assertRaises(ValueError):
            render(self.week, dict(self.index, titleVersion=True))
        for key in ("0", "256", "01"):
            with self.assertRaises(ValueError):
                render(dict(self.week, stops={key: {}}), self.index)
        self.week["daily"][0]["titleVersion"] = True
        with self.assertRaises(ValueError):
            render(self.week, self.index)

    def test_ambiguous_counts_leave_last_report_intact(self):
        out = write_report(self.week, self.index)
        previous = out.read_bytes()
        row = self.week["daily"][0]
        for mapping, source, keys in (
            (self.index["questions"], "1.2", ("01.2", "1.02", "1.2.0")),
            (row["questions"], "2", ("02", "0", "4096")),
            (row["decisions"], "2", ("+2", "0", "4096")),
            (row["decisions"]["2"], "1", ("01", "-1", "256")),
            (self.week["stops"]["1"], "2", (" 2", "0", "4096")),
        ):
            for key in keys:
                with self.subTest(key=key), patch.dict(mapping, {key: mapping[source]}):
                    with self.assertRaises(ValueError):
                        write_report(self.week, self.index)
                    self.assertEqual(out.read_bytes(), previous)

    def test_duplicate_json_keys_are_not_silently_overwritten(self):
        source = Path("counts.json")
        source.write_text('{"decisions":{"2":{"1":7,"1":13}}}', encoding="utf-8")
        with self.assertRaises(ValueError):
            read_input(source)
        source.write_text('{"decisions":{"2":{"0":7,"1":13}}}', encoding="utf-8")
        self.assertEqual(read_input(source)["decisions"]["2"], {"0": 7, "1": 13})

    def test_private_destination(self):
        for path in ("docs/weekly.html", "titles/sample/build/weekly.html", "build/../docs/weekly.html"):
            with self.assertRaises(ValueError):
                write_report(self.week, self.index, path)
        Path("docs").mkdir()
        Path("build").symlink_to("docs", target_is_directory=True)
        with self.assertRaises(ValueError):
            write_report(self.week, self.index)
        self.assertFalse(list(Path("docs").iterdir()))
        os.chdir("docs")
        with self.assertRaises(ValueError):
            write_report(self.week, self.index)
