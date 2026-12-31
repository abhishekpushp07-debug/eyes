#!/usr/bin/env python3
"""python3 tools/book3/test_pockets.py"""
import io
import json
import sys
import tempfile
import unittest
from contextlib import redirect_stdout
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
import pockets  # noqa: E402


def order(key, deps="nothing", files=1, checks="- [JVM] AbcTest: seven answers\n", name=None):
    paths = "".join(f"- `engine/src/test/kotlin/{name or key + '-' + str(n)}Test.kt`\n" for n in range(files))
    return (f"## {key} [U] :script:model: Title of {key}: whole\n\nDepends on: {deps}\n\nFiles:\n{paths}\n"
            f"What it does.\n\nContract:\n```kotlin\n## not a pocket\n```\n\nDone when:\n{checks}\n")


def phase(number, **changed):
    """25 good pockets; `changed` replaces some: p07=order(...)."""
    keys = [f"P{number}.{n:02d}" for n in range(1, 26)]
    return "# Phase\n\n**Goal.** x\n\n" + "".join(changed.get("p" + k[-2:], order(k)) for k in keys)


class PocketsTest(unittest.TestCase):
    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.root = Path(folder.name)
        self.book = self.root / "docs/book3"
        self.book.mkdir(parents=True)

    def write(self, number, text):
        (self.book / f"phase-{number}.md").write_text(text, encoding="utf-8")

    def run_it(self, check=False):
        out = io.StringIO()
        with redirect_stdout(out):
            code = pockets.run(self.root, check)
        return code, out.getvalue()

    def found(self, *phases, base=frozenset(), older=("P14.02",)):
        every = []
        for number, text in phases:
            self.write(number, text)
            got, wrong = pockets.parse(self.book / f"phase-{number}.md", "f")
            self.assertEqual([], wrong)
            every += got
        errors, warnings = pockets.review(every, older, base)
        return list(errors), warnings

    def test_index_has_the_shape_of_book_1_and_is_the_same_twice(self):
        self.write(53, phase(53))
        self.write(52, phase(52, p07=order("P52.07", "P52.03, P52.05", 2, "- [DEV] one\n  and more\n- [JVM] two\n")))
        self.assertEqual(1, self.run_it(check=True)[0])
        self.assertFalse((self.book / "pockets.json").exists())
        self.assertEqual(0, self.run_it()[0])
        text = (self.book / "pockets.json").read_bytes()
        self.assertEqual((0, 0), (self.run_it()[0], self.run_it(check=True)[0]))
        self.assertEqual(text, (self.book / "pockets.json").read_bytes())
        index = json.loads(text)
        self.assertEqual(sorted(p["id"] for p in index), [p["id"] for p in index])
        self.assertEqual({
            "id": "P52.07", "phase": 52, "title": "Title of P52.07: whole", "tier": "U", "module": ":script:model",
            "deps": ["P52.03", "P52.05"],
            "files": ["engine/src/test/kotlin/P52.07-0Test.kt", "engine/src/test/kotlin/P52.07-1Test.kt"],
            "tests": ["0Test", "1Test"],
            "checks": [{"kind": "DEV", "text": "one and more"}, {"kind": "JVM", "text": "two"}],
        }, index[6])
        self.write(52, phase(52))
        code, out = self.run_it(check=True)
        self.assertEqual(1, code)
        self.assertIn("stale", out)

    def test_a_malformed_pocket_is_named_with_its_line_and_nothing_is_written(self):
        good = order("P52.01")
        for old, new in {"## P52.01": "## P52.1", "P52.01": "P53.01", "- [JVM]": "- [TEST]"}.items():
            text = good.replace(old, new, 1)
            self.write(52, text)
            line = next(n for n, (a, b) in enumerate(zip(good.splitlines(), text.splitlines()), 1) if a != b)
            code, out = self.run_it()
            self.assertEqual(1, code, new)
            self.assertIn(f"ERROR: docs/book3/phase-52.md:{line}: ", out)
            self.assertFalse((self.book / "pockets.json").exists())
        self.write(52, good + good)
        self.assertIn("here twice", self.run_it()[1])

    def test_words_beside_the_numbers_are_read_past(self):
        self.write(52, order("P52.01") + order("P52.02", "P52.01, S02's hook. Builder: B.")
                   .replace("[U] :script:model: ", "").replace("Files:\n- `", "Files: `").replace("Done when:\n", "")
                   + order("P52.03", "all above").replace("Test.kt`", "Test.kt`, `Second.kt`, its layout"))
        self.assertEqual(0, self.run_it()[0])
        index = json.loads((self.book / "pockets.json").read_text())
        first, second, third = index["pockets"] if isinstance(index, dict) else index
        self.assertEqual((["P52.01"], "", 1), (second["deps"], second["module"], len(second["checks"])))
        self.assertEqual(["P52.01", "P52.02"], third["deps"])
        self.assertEqual("engine/src/test/kotlin/Second.kt", third["files"][1])

    def test_each_rule_is_an_error_in_a_whole_phase_and_a_warning_before(self):
        rules = {
            "P52.02 needs P52.30, which does not exist": order("P52.02", "P52.30"),
            "P52.02 needs P14.99, which does not exist": order("P52.02", "P14.99"),
            "P52.02 has 7 files, at most 6": order("P52.02", files=7),
            "P52.02 has no check": order("P52.02", checks=""),
            "P52.02 has no file: name whole paths, one with `...` does not count":
                order("P52.02", files=0, checks="- [DOC] x\n"),
            "P52.01 and P52.02 both make engine/src/test/kotlin/P52.01-0Test.kt: let one depend on the other, or cut "
            "the file": order("P52.02", name="P52.01-0"),
        }
        for text, broken in rules.items():
            self.assertEqual(([text], []), self.found((52, phase(52, p02=broken))))
            errors, warnings = self.found((52, order("P52.01") + broken))
            self.assertEqual(([], ["phase 52 has 2 of 25 pockets", text]), (errors, warnings))

    def test_only_the_walk_the_gate_and_open_ends_go_without_a_file(self):
        missing = "has no file: name whole paths, one with `...` does not count"
        wrongs = [("02", "DOC", "U"), ("02", "DEV", "U"), ("23", "SHOT", "S")]
        rights = [("02", "STORY", "U"), ("02", "DOC", "LIVE"), ("24", "SHOT", "U"), ("25", "BUILD", "S")]
        for number, kind, tier in wrongs + rights:
            key = f"P52.{number}"
            text = order(key, files=0, checks=f"- [{kind}] it runs\n").replace("[U]", f"[{tier}]")
            errors, _ = self.found((52, phase(52, **{"p" + number: text})))
            self.assertEqual([f"{key} {missing}"] if (number, kind, tier) in wrongs else [], errors)

    def test_a_check_on_the_jvm_or_the_robot_names_its_test_file(self):
        path = "sim/src/test/kotlin/studio/sim/WalkTest.kt"
        checks = "- [DOC] read\n- [JVM] AbcTest: one\n- [SIM] two\n"
        broken = ["P52.02 check 2 [JVM] names no test file, the whole path of a `Test.kt`",
                  "P52.02 check 3 [SIM] names no test file, the whole path of a `Test.kt`"]
        for files, expected in {path: [], "sim/src/main/kotlin/Walk.kt": broken, "WalkTest.kt": broken,
                                "sim/src/main/kotlin/A.kt`, `sim/.../WalkTest.kt": broken}.items():
            text = order("P52.02", checks=checks).replace("engine/src/test/kotlin/P52.02-0Test.kt", files)
            self.assertEqual((expected, []), self.found((52, phase(52, p02=text))), files)
        for file, expected in {"tools/book3/test_walk.py": [], "tools/book3/walk.py": 1, path: 1}.items():
            text = order("P52.02", checks="- [TOOL] every road\n").replace("engine/src/test/kotlin/P52.02-0Test.kt", file)
            missing = "P52.02 check 1 [TOOL] names no test file, the whole path of a `test_*.py`"
            self.assertEqual((expected and [missing], []), self.found((52, phase(52, p02=text))), file)
        inside = order("P52.02", files=0, checks=f"- [SIM] `{path}`: every road\n")
        self.write(52, phase(52, p02=inside))
        self.assertEqual(0, self.run_it()[0])
        second = json.loads((self.book / "pockets.json").read_text())[1]
        self.assertEqual(([path], ["WalkTest"]), (second["files"], second["tests"]))
        # Every fault of every crew comes in one run, and a clean phase is written all the same.
        self.write(52, phase(52, p02=order("P52.02", files=0, checks="- [SIM] two\n")))
        self.write(53, phase(53, p07=order("P53.07", files=0)))
        self.write(54, phase(54))
        code, out = self.run_it(check=True)
        self.assertEqual(1, code)
        for fault in ("P52.02 check 1 [SIM]", "P53.07 check 1 [JVM]"):
            self.assertIn(f"ERROR: {fault} names no test file", out)
        self.run_it()
        self.assertEqual({54}, {p["phase"] for p in json.loads((self.book / "pockets.json").read_text())})
        self.write(54, phase(54, p07=order("P54.07", checks="")))
        self.run_it()
        self.assertEqual([], json.loads((self.book / "pockets.json").read_text()))

    def test_one_line_is_read_like_many(self):
        text = """## P52.02 [U] :engine: Short
Builder L, checked by A. Depends on: P52.01, P14.02. Files: `engine/src/test/kotlin/OneTest.kt`, `Two.kt`

Prose with a word on it. Done when: [SHOT] first
and more · [JVM] second

## P52.03 [S] :engine: Dots
Depends on P52.02. Files: `engine/.../ThreeTest.kt`, `FourTest.kt`, `engine/src/main/kotlin/Five.kt`
- [DOC] read
"""
        self.write(52, text)
        (one, two), wrong = pockets.parse(self.book / "phase-52.md", "f")
        self.assertEqual([], wrong)
        self.assertEqual(["P52.01", "P14.02"], one["deps"])
        self.assertEqual([f"engine/src/test/kotlin/{name}.kt" for name in ("OneTest", "Two")], one["files"])
        self.assertEqual(["OneTest"], one["tests"])
        self.assertEqual([{"kind": "SHOT", "text": "first and more"}, {"kind": "JVM", "text": "second"}], one["checks"])
        self.assertEqual((["P52.02"], []), (two["deps"], two["tests"]))
        self.assertEqual(["engine/src/main/kotlin/Five.kt"], two["files"])
        self.assertEqual([{"kind": "DOC", "text": "read"}], two["checks"])

    def test_a_phase_with_an_error_is_left_out_and_the_others_are_written(self):
        self.write(51, phase(51))
        self.write(52, phase(52, p02=order("P52.02", checks="")))
        self.write(53, phase(53, p02=order("P53.02", checks="- [TEST] one\n")))
        self.write(54, phase(54, p01=order("P54.01", "P55.01")))
        self.write(55, phase(55, p01=order("P55.01", "P54.01"), p03=order("P55.03", "P51.01")))
        self.write(57, phase(57))
        code, out = self.run_it()
        self.assertEqual(1, code)
        self.assertIn("not in the index until their orders are right: phase 52, 53, 54, 55\n", out)
        index = json.loads((self.book / "pockets.json").read_text())
        self.assertEqual([51, 57], sorted({p["phase"] for p in index}))
        self.assertEqual(1, self.run_it(check=True)[0])
        self.assertNotIn("stale", self.run_it(check=True)[1])

    def test_a_file_is_shared_by_order_or_because_it_was_there(self):
        shared = order("P52.02", "P52.01", name="P52.01-0"), order("P52.03", "P52.02", name="P52.01-0")
        self.assertEqual(([], []), self.found((52, phase(52, p02=shared[0], p03=shared[1]))))
        loose = phase(52, p02=order("P52.02", name="P52.01-0"))
        self.assertEqual(([], []), self.found((52, loose), base={"engine/src/test/kotlin/P52.01-0Test.kt"}))

    def test_other_books_and_phases_not_written_yet(self):
        text = phase(52, p02=order("P52.02", "P14.02, P33.04, P54.03"))
        errors, warnings = self.found((52, text))
        self.assertEqual([], errors)
        self.assertEqual(["P52.02 needs P33.04 of Book 2", "P52.02 needs P54.03"], [w.split(",")[0] for w in warnings])
        # Phase 53 stands in for a phase that is whole and still has no such pocket.
        errors, _ = self.found((52, phase(52, p02=order("P52.02", "P53.26"))), (53, phase(53)))
        self.assertEqual(["P52.02 needs P53.26, which does not exist"], errors)

    def test_what_was_promised_later_is_numbered_on_and_stands_on_its_own_page(self):
        """P63.26 and on. A fault in one of them does not take the 25 of its phase out of the index."""
        numbers = lambda: [p["id"][4:] for p in json.loads((self.book / "pockets.json").read_text())][25:]
        later = self.book / "phase-52-forms.md"
        self.write(52, phase(52))
        later.write_text("## Decisions\n\n" + order("P52.26", "P52.03") + order("P52.27", "P52.26"))
        self.assertEqual(0, self.run_it()[0], self.run_it()[1])
        self.assertEqual(["26", "27"], numbers())
        (self.book / "phase-52-report.md").write_text("## 52 numbers\n\n## 1. What was measured\n")
        self.assertEqual(0, self.run_it(check=True)[0], "a page without an order is no page of orders")
        for text, fault in {
            order("P52.26") + order("P52.28"): "phase 52 goes on after 25 with P52.28, but P52.27 is missing",
            order("P52.26", checks=""): "P52.26 has no check",
            order("P52.26", "P52.27"): "P52.26 needs P52.27, which does not exist",
            order("P52.26") + order("P52.07"): "phase-52-forms.md: P52.07 stands on an earlier page too",
            order("P52.26", "P52.27") + order("P52.27", "P52.26"): "a circle of pockets: P52.2",
        }.items():
            later.write_text(text)
            code, out = self.run_it()
            self.assertEqual(1, code, fault)
            self.assertIn(f"ERROR: {fault}", out)
            self.assertEqual([], numbers(), fault)
            self.assertIn("not in the index until their orders are right: phase 52 above 25\n", out)
        # Without its 25 the phase has no ground for what came later.
        later.write_text(order("P52.26"))
        self.write(52, phase(52, p02=order("P52.02", checks="")))
        self.assertIn("ERROR: P52.02 has no check", self.run_it()[1])
        self.assertEqual([], json.loads((self.book / "pockets.json").read_text()))

    def test_a_circle_is_always_an_error(self):
        errors, _ = self.found((52, order("P52.01", "P52.02") + order("P52.02", "P52.01")))
        self.assertEqual(1, len(errors))
        self.assertIn("a circle of pockets: P52.0", errors[0])


if __name__ == "__main__":
    unittest.main()
