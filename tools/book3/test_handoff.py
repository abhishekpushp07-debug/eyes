import csv
import io
import tempfile
import unittest
from contextlib import redirect_stderr, redirect_stdout
from pathlib import Path
from unittest.mock import patch

import handoff

SMALL = """# Book 3: planned and built

Made by `tools/book3/handoff.py` from the work orders and the ledgers. Do not edit it: run it again.

6 pockets are ordered. 1 done, 1 pending-device, 4 not begun.

| Phase | Ordered | done | pending-device | not begun |
| ---: | ---: | ---: | ---: | ---: |
| 51 | 3 | 1 | 1 | 1 |
| 52 | 3 |  |  | 3 |

## What the open ones need

- **a phone** (1): P51.02
- **somebody who builds it** (4): P51.03, P52.04, P52.06 to .07

## Built differently from the order

- P51.02: one file

## Faults

- P52.09: has a row and no order
"""


def pocket(key, *kinds):
    return {"id": key, "phase": int(key[1:3]), "checks": [{"kind": kind, "text": "one"} for kind in kinds]}


def row(key, status, checks="[JVM] 3 tests, 0 failed", notes=""):
    return {"id": key, "status": status, "checks": checks, "notes": notes}


class HandoffTest(unittest.TestCase):
    def test_every_pocket_is_counted_once(self):
        pockets = [pocket(f"P{phase}.{number:02d}", "JVM") for phase in handoff.PHASES for number in range(1, 26)]
        rows = [row("P51.01", "done"), row("P52.02", "built"), row("P75.24", "pending-live")]
        marks, faults = handoff.compare(pockets, rows)
        text = handoff.page(rows, marks, faults)
        self.assertEqual((625, []), (len(marks), faults))
        self.assertIn("625 pockets are ordered. 1 done, 1 built, 1 pending-live, 622 not begun.", text)
        self.assertIn("| 51 | 25 | 1 |  |  | 24 |", text)
        self.assertIn("- **an account, a server or people** (1): P75.24", text)
        self.assertIn("P51.02 to .25, P52.01, P52.03 to .25, ", text)

    def test_the_whole_page_of_a_small_book(self):
        pockets = [pocket(key, "JVM") for key in ("P51.01", "P51.02", "P51.03", "P52.04", "P52.06", "P52.07")]
        rows = [row("P51.01", "done"), row("P51.02", "pending-device", notes="Differs: one file"), row("P52.09", "built")]
        with patch.object(handoff, "PHASES", (51, 52)):
            self.assertEqual(SMALL, handoff.page(rows, *handoff.compare(pockets, rows)))
            self.assertTrue(handoff.page(rows[:1], *handoff.compare(pockets, rows[:1])).endswith("## Faults\n\nNone.\n"))

    def test_a_done_whose_row_is_silent_about_a_check_is_a_fault(self):
        pockets = [pocket("P51.01", "JVM", "DOC", "SIM", "DEV")]
        for checks, silent in {
            "[JVM] one; SIM#1=two; DEV three; DOC": [], "WallTest 5/5; SIM; DOC": ["DEV"], "[JVM] one": ["DOC", "SIM", "DEV"],
            "the tests": ["JVM", "DOC", "SIM", "DEV"], None: ["JVM", "DOC", "SIM", "DEV"],
        }.items():
            faults = handoff.compare(pockets, [row("P51.01", "done", checks)])[1]
            self.assertEqual([f"P51.01: is done, and its row says nothing about [{kind}]" for kind in silent], faults)
            self.assertEqual([], handoff.compare(pockets, [row("P51.01", "built", checks)])[1])

    def test_a_done_whose_row_says_that_a_check_did_not_run_is_a_fault(self):
        pockets = [pocket("P51.01", "JVM", "SHOT", "DEV")]
        for checks, open_ones in {
            "[JVM] WallTest 5, 0 failed; [SHOT] open: 40 pictures; [DEV] not run": ["SHOT", "DEV"], "JVM waits; SHOT 4, DEV ran": ["JVM"],
            "[JVM] WallTest is new and has not run; [SHOT] waiting: no gate; [DEV] one phone": ["JVM", "SHOT"],
            "[JVM] opens every cut, says waiting; [SHOT] 4 looked at; [DEV] one phone; the old tool was not run": [],
        }.items():
            faults = handoff.compare(pockets, [row("P51.01", "done", checks)])[1]
            self.assertEqual([f"P51.01: is done, and its row says that [{kind}] did not run" for kind in open_ones], faults, checks)
            self.assertEqual([], handoff.compare(pockets, [row("P51.01", "built", checks)])[1])

    def test_what_the_cto_sent_back_is_counted_and_comes_before_anything_new(self):
        pockets, rows = [pocket(f"P52.{number:02d}", "JVM") for number in (9, 10, 11)], [row("P52.09", "back"), row("P52.10", "built")]
        with patch.object(handoff, "PHASES", (52,)):
            text = handoff.page(rows, *handoff.compare(pockets, rows))
        self.assertIn("3 pockets are ordered. 1 built, 1 back, 1 not begun.", text)
        self.assertIn("- **a mend, before anything new** (1): P52.09\n", text)
        self.assertTrue(text.endswith("## Faults\n\nNone.\n"))

    def test_an_open_pocket_is_not_begun_and_its_row_may_say_why(self):
        rows = [row("P51.01", "open", notes="waits for another crew"), row("P51.02", "open")]
        marks, faults = handoff.compare([pocket(key, "JVM") for key in ("P51.01", "P51.02")], rows)
        self.assertEqual(({"P51.01": handoff.FREE, "P51.02": handoff.FREE}, []), (marks, faults))
        self.assertEqual(["P51.02: is not begun, and nobody has written why"], handoff.unexplained(rows, marks))

    def test_a_row_that_fits_no_order_is_a_fault_and_never_a_number(self):
        pockets = [pocket("P51.01", "JVM")]
        self.assertEqual(["P51.01: 'not begun' is no mark"], handoff.compare(pockets, [row("P51.01", "not begun")])[1])
        rows = [row("P51.26", "done"), row("P51.01", "finished"), row("P51.01", "built"), row("P51.01", "done")]
        marks, faults = handoff.compare(pockets, rows)
        self.assertEqual({"P51.01": "built"}, marks)
        self.assertEqual(["P51.26: has a row and no order", "P51.01: 'finished' is no mark", "P51.01: has two rows"], faults)

    def test_every_mark_of_the_rule_book_is_known_and_says_what_it_needs(self):
        marks = ("done", "built", "pending-device", "pending-live", "pending-story", "pending-build", "blocked", "waiting")
        pockets = [pocket(f"P51.{number:02d}", "JVM") for number in range(1, 9)]
        rows = [row(one["id"], mark) for one, mark in zip(pockets, marks)]
        found, faults = handoff.compare(pockets, rows)
        self.assertEqual((list(marks), []), (list(found.values()), faults))
        text = handoff.page(rows, found, faults)
        for key, need in {"P51.05": "the story", "P51.06": "an Android build", "P51.08": "a pocket before it"}.items():
            self.assertIn(f"- **{need}** (1): {key}\n", text)

    def test_the_table_of_marks_is_whole_and_no_mark_is_known_here_alone(self):
        """The Gradle check reads the same file. A mark that stood twice would mean the last row, and nobody would see it."""
        with (handoff.ROOT / "docs/book3/marks.csv").open(newline="") as lines:
            table = list(csv.reader(lines))
        self.assertEqual(["mark", "check", "ground", "needs"], table[0])
        for mark, _, ground, needs in table[1:]:
            self.assertIn(ground, ("yes", "no"), mark)
            self.assertEqual(mark == "done", needs == "", mark)
        named = [handoff.FREE if one[0] == handoff.OPEN else one[0] for one in table[1:]]
        self.assertEqual(named, list(handoff.MARKS))
        self.assertEqual("done", named[0], "the page counts what is done first")

    def test_what_was_built_differently_is_read_from_the_notes(self):
        pockets = [pocket("P51.01", "JVM"), pocket("P51.02", "JVM")]
        rows = [row("P51.01", "built", notes="Fast. Differs: two files and not one"), row("P51.02", "built", notes=None)]
        text = handoff.page(rows, *handoff.compare(pockets, rows))
        self.assertIn("- P51.01: two files and not one\n", text)
        self.assertNotIn("- P51.02:", text)
        self.assertIn("Nobody has said so.", handoff.page(rows[1:], *handoff.compare(pockets, rows[1:])))

    def test_a_row_with_a_comma_too_many_is_named(self):
        with tempfile.TemporaryDirectory() as folder:
            ledger = Path(folder) / "docs/book3/ledger/s01.csv"
            ledger.parent.mkdir(parents=True)
            good, bare = 'P51.01,built,1a,day,"one, two",note', "P51.02,built,1a,day,one, two,note"
            ledger.write_text("\n".join(["id,status,commit,date,checks,notes", good, bare, "P51.03,built"]))
            faults = [fault for fault in handoff.load(Path(folder))[2] if "fields" in fault]
        self.assertEqual(["s01.csv: P51.02", "s01.csv: P51.03"], [fault[:15] for fault in faults])

    def test_a_ledger_or_an_order_that_is_not_there_is_named(self):
        with tempfile.TemporaryDirectory() as folder:
            book = Path(folder) / "docs/book3"
            (book / "ledger").mkdir(parents=True)
            for crew in range(1, 15):
                (book / f"ledger/s{crew:02d}.csv").write_text("id,status,commit,date,checks,notes\n")
            (book / "ledger/s03.csv").write_text("")
            for file, numbers in {"phase-51.md": range(1, 25), "phase-51-more.md": (25,), "phase-52.md": range(2, 26)}.items():
                (book / file).write_text("".join(f"## P{file[6:8]}.{number:02d} One\n" for number in numbers))
            with patch.object(handoff, "PHASES", (51, 52, 53)):
                pockets, rows, faults = handoff.load(Path(folder))
        self.assertEqual((49, []), (len(pockets), rows))
        named = ["phase 52: has 24", "phase 53: has 0 ", "s03.csv: its fir", "s15.csv: is not "]
        self.assertEqual(named, [fault[:16] for fault in faults])

    def test_the_check_ends_with_1_as_long_as_there_is_a_fault(self):
        with redirect_stdout(io.StringIO()) as said:
            for faults, rows, code in ((["phase 74: is open"], [], 1), ([], [row("P51.26", "built")], 1), ([], [], 0)):
                with patch.object(handoff, "load", return_value=([pocket("P51.01", "JVM")], rows, faults)):
                    self.assertEqual((code, 0), (handoff.main(["--check"]), handoff.main([])))
        self.assertTrue(said.getvalue().startswith("phase 74: is open\n# Book 3"))
        self.assertIn("1 pockets, no fault\n# Book 3", said.getvalue())

    def test_at_the_end_whatever_is_open_and_waits_for_nothing_needs_a_reason(self):
        """Only with --end: while the crews build, most pockets are open."""
        keys = [f"P51.{number:02d}" for number in range(1, 11)]
        rows = [row(keys[0], "done"), row(keys[1], "pending-device"), row(keys[2], "waiting"), row(keys[3], "built"), row(keys[4], "built", notes=" "),
                row(keys[5], "built", notes="nobody was left to read it"), row(keys[6], "blocked", notes=None), row(keys[7], "blocked", notes="D5"),
                row(keys[8], "back")]
        with patch.object(handoff, "load", side_effect=lambda root: ([pocket(key, "JVM") for key in keys], rows, [])):
            for words, code, said in ((["--check"], 0, "10 pockets, no fault\n"), (["--check", "--end"], 1, "".join(
                    f"{key}: is {mark}, and nobody has written why\n"
                    for key, mark in ((keys[3], "built"), (keys[4], "built"), (keys[6], "blocked"), (keys[8], "back"), (keys[9], "not begun"))))):
                with redirect_stdout(io.StringIO()) as out:
                    self.assertEqual((code, said), (handoff.main(words), out.getvalue()))

    def test_a_word_that_nobody_knows_is_no_clean_check(self):
        for words in (["--end"], ["--chek"], ["--check", "--edn"]):
            with redirect_stdout(io.StringIO()) as out, redirect_stderr(io.StringIO()):
                self.assertEqual((2, ""), (handoff.main(words), out.getvalue()), words)

    def test_the_real_tree_can_be_read(self):
        pockets, rows, _ = handoff.load(handoff.ROOT)
        self.assertGreater(len(pockets), 0)
        self.assertGreater(len(rows), 0)
        handoff.page(rows, *handoff.compare(pockets, rows))


if __name__ == "__main__":
    unittest.main()
