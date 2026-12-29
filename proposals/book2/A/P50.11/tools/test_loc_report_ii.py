import json
import subprocess
import sys
import unittest
from pathlib import Path
from tempfile import TemporaryDirectory

from loc_report_ii import compare, resolve, scan


A = "ui/panel/src/main/kotlin/One.kt"
B = "lib/src/test/kotlin/Two.kt"


def function(size):
    return "fun check() {\n" + "    tick()\n" * (size - 2) + "}\n"


class ReviewTest(unittest.TestCase):
    def setUp(self):
        workspace = TemporaryDirectory()
        self.addCleanup(workspace.cleanup)
        self.root = Path(workspace.name)
        for name in (A, B):
            (self.root / name).parent.mkdir(parents=True)
        (self.root / A).write_text("interface Port\nclass RunPolicy\nfun go(x: Int) = x\n", encoding="utf-8")
        (self.root / B).write_text(function(40), encoding="utf-8")
        self.start = scan(self.root, [A, B])

    def resolved(self, *rows):
        return resolve(self.start, self.start.source_sha256, rows)

    def test_strict_thresholds_and_offsets(self):
        (self.root / A).write_text(function(41) + "// short\n" * 260, encoding="utf-8")
        (self.root / B).write_text(function(40) + "// short\n" * 260, encoding="utf-8")
        result = scan(self.root, [B, A])
        self.assertEqual((("lib", 300), ("ui/panel", 301)), result.lines)
        self.assertEqual((("file", A, 1, "", 301), ("function", A, 1, "check", 41)), result.candidates)

    def test_nested_comments_and_template_braces_do_not_hide_expression(self):
        text = '/* /* fun ghost() { */ } */\nval stub = "${listOf("}")}"\n'
        text += 'fun chain() =\n    rows.map {\n' + '        tick()\n' * 38 + '    }\nfun next() = 2\n'
        (self.root / A).write_bytes(text.replace("\n", "\r\n").encode())
        self.assertEqual((("function", A, 3, "chain", 41),), scan(self.root, [A]).candidates)

    def test_order_independent_and_bound_to_exact_bytes(self):
        self.assertEqual(self.start, scan(self.root, [B, A]))
        (self.root / A).write_bytes((self.root / A).read_bytes().replace(b"Int", b"Any"))
        changed = scan(self.root, [A, B])
        self.assertEqual(changed.lines, self.start.lines)
        with self.assertRaises(ValueError):
            resolve(changed, self.start.source_sha256, [("public", A, 1, "Port", 0)])

    def test_reject_bad_file_selection(self):
        link = A.replace("One", "Link")
        (self.root / link).symlink_to(self.root / B)
        for paths in ([], [A, A], [link], ["x/src/main/Q.kt"], ["a/../" + A], ["titles/" + A],
                      ["BUILDERS/" + A], ["proposals/" + A], [str(self.root / B)], ["src/main/Q.kt"]):
            with self.subTest(paths=paths), self.assertRaises(ValueError):
                scan(self.root, paths)

    def test_cli_reports_no_resolved_facts_and_no_source_text(self):
        tool = str(Path(__file__).with_name("loc_report_ii.py"))
        command = [sys.executable, "-B", tool, str(self.root), A]
        run = subprocess.run(command, capture_output=True, text=True, check=True)
        self.assertEqual([], json.loads(run.stdout)["observed_kinds"])
        self.assertNotIn("RunPolicy", run.stdout)
        (self.root / A).write_bytes(b"\xff")
        run = subprocess.run(command, capture_output=True, text=True)
        self.assertEqual(2, run.returncode)
        self.assertNotIn("Traceback", run.stderr)
        self.assertEqual("", run.stdout)

    def test_fake_and_external_usage_are_separate(self):
        for real, fake in ((0, 0), (1, 1), (2, 0)):
            result = self.resolved(("interface", A, 1, "Port", real, fake), ("public", A, 1, "Port", 1))
            self.assertFalse(result.candidates)
        result = self.resolved(("interface", A, 1, "Port", 1, 0), ("public", A, 1, "Port", 0))
        self.assertEqual(["interface", "public"], [key[0] for key in result.candidates])

    def test_branch_arms_never_borrow_line_hits(self):
        result = self.resolved(("branch", A, 3, "go#0", 1), ("branch", A, 3, "go#1", 0))
        self.assertEqual((("branch", A, 3, "go#1", 0),), result.candidates)

    def test_parameter_requires_nonempty_uniform_observations(self):
        for calls, distinct in ((0, 0), (2, 2)):
            self.assertFalse(self.resolved(("parameter", A, 3, "go#x", calls, distinct)).candidates)
        self.assertEqual(1, len(self.resolved(("parameter", A, 3, "go#x", 3, 1)).candidates))

    def test_suffix_and_fold_cases(self):
        result = self.resolved(("type", A, 2, "RunPolicy", 1, 0), ("type", A, 2, "RunManager", 1, 1),
                               ("type", A, 2, "RunCoordinator", 2, 0), ("type", A, 2, "RunManagerKey", 1, 0))
        self.assertEqual(["fold", "type", "type"], [key[0] for key in result.candidates])
        doc = compare(result, result, {item: "Review owner identified" for item in result.candidates})
        self.assertEqual([("fold", A, 2, "RunPolicy", 1, 0)], doc["fold_pending"])
        self.assertEqual({"fold": 1, "type": 2}, doc["candidate_counts"][1]["ui/panel"])

    def test_missing_duplicate_bad_or_unbound_facts_fail(self):
        row = ("public", A, 1, "Port", 0)
        for rows in ([], [row, row], [("unknown", A, 1, "Port", 0)], [("public", A, 4, "Port", 0)],
                     [("branch", A, 1, "Port", False)], [("parameter", A, 3, "go#x", 0, 1)],
                     [("parameter", A, 3, "go#x", 2, 0)], [("type", A, 2, "RunPolicy", 1, -1)],
                     [("branch", "absent.kt", 1, "arm", 0)], [("interface", A, 1, "Port", 1)]):
            with self.subTest(rows=rows), self.assertRaises(ValueError):
                self.resolved(*rows)
        with self.assertRaises(ValueError):
            resolve(self.resolved(row), self.start.source_sha256, [row])

    def test_inventory_drift_blocks_savings_in_both_directions(self):
        subset = scan(self.root, [A])
        for old, new in ((self.start, subset), (subset, self.start)):
            with self.assertRaises(ValueError):
                compare(old, new, {})

    def test_both_sides_and_every_decision(self):
        before = self.resolved(("public", A, 1, "Port", 0))
        (self.root / A).write_bytes(b"")
        (self.root / B).write_text(function(41), encoding="utf-8")
        after = scan(self.root, [A, B])
        first, last = before.candidates[0], after.candidates[0]
        decisions = {first: "Remove unused declaration", last: "Keep contiguous test sequence"}
        report = compare(before, after, decisions)
        self.assertEqual([("lib", 40, 41), ("ui/panel", 3, 0)], report["module_lines"])
        self.assertEqual(2, report["net_lines_removed"])
        self.assertIsNone(report["fold_pending"])
        self.assertEqual(-2, compare(after, before, decisions)["net_lines_removed"])
        for invalid in ({}, {first: "Only first"}, {last: "Only last"}, {**decisions, last: "two\nlines"},
                        {**decisions, last: " "}, {**decisions, ("extra",): "Surplus"}):
            with self.subTest(invalid=invalid), self.assertRaises(ValueError):
                compare(before, after, invalid)


if __name__ == "__main__":
    unittest.main()
