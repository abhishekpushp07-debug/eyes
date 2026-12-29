import tempfile
import unittest
from pathlib import Path

import handoff


def pocket(key, *kinds):
    return {"id": key, "phase": int(key[1:3]), "checks": [{"kind": kind, "text": "one"} for kind in kinds]}


def row(key, status, checks="[JVM] 3 tests, 0 failed", notes=""):
    return {"id": key, "status": status, "checks": checks, "notes": notes}


class HandoffTest(unittest.TestCase):
    def test_every_pocket_is_counted_once(self):
        pockets = [pocket(f"P{phase}.{number:02d}", "JVM") for phase in handoff.PHASES for number in range(1, 26)]
        rows = [row("P51.01", "done"), row("P52.02", "built"), row("P75.24", "pending-live")]
        marks, faults = handoff.compare(pockets, rows)
        text = handoff.page(pockets, rows, marks, faults)
        self.assertEqual((625, []), (len(marks), faults))
        self.assertIn("625 pockets are ordered. 1 done, 1 built, 1 pending-live, 622 not begun.", text)
        self.assertIn("| 51 | 25 | 1 |  |  | 24 |", text)
        self.assertIn("- **an account, a server or people** (1): P75.24", text)
        self.assertIn("P51.02 to .25, P52.01, P52.03 to .25, ", text)

    def test_a_done_whose_row_is_silent_about_a_check_is_a_fault(self):
        pockets = [pocket("P51.01", "JVM", "DOC", "SIM", "DEV")]
        for checks, silent in {"[JVM] one; SIM#1=two; DEV three": [], "[JVM] one": ["SIM", "DEV"], "": ["JVM", "SIM", "DEV"]}.items():
            faults = handoff.compare(pockets, [row("P51.01", "done", checks)])[1]
            self.assertEqual([f"P51.01: is done, and its row says nothing about [{kind}]" for kind in silent], faults)
            self.assertEqual([], handoff.compare(pockets, [row("P51.01", "built", checks)])[1])

    def test_a_row_that_fits_no_order_is_a_fault_and_never_a_number(self):
        pockets = [pocket("P51.01", "JVM")]
        rows = [row("P51.26", "done"), row("P51.01", "finished"), row("P51.01", "built"), row("P51.01", "done")]
        marks, faults = handoff.compare(pockets, rows)
        self.assertEqual({"P51.01": "built"}, marks)
        self.assertEqual(["P51.26: has a row and no order", "P51.01: 'finished' is no mark", "P51.01: has two rows"], faults)

    def test_what_was_built_differently_is_read_from_the_notes(self):
        pockets = [pocket("P51.01", "JVM"), pocket("P51.02", "JVM")]
        rows = [row("P51.01", "built", notes="Fast. Differs: two files and not one"), row("P51.02", "built", notes=None)]
        text = handoff.page(pockets, rows, *handoff.compare(pockets, rows))
        self.assertIn("- P51.01: two files and not one\n", text)
        self.assertNotIn("- P51.02:", text)
        self.assertIn("Nobody has said so.", handoff.page(pockets, rows[1:], *handoff.compare(pockets, rows[1:])))

    def test_a_row_with_a_comma_too_many_is_named(self):
        with tempfile.TemporaryDirectory() as folder:
            ledger = Path(folder) / "docs/book3/ledger/s01.csv"
            ledger.parent.mkdir(parents=True)
            good, bare = 'P51.01,built,1a,day,"one, two",note', "P51.02,built,1a,day,one, two,note"
            ledger.write_text("\n".join(["id,status,commit,date,checks,notes", good, bare, "P51.03,built"]))
            faults = [fault for fault in handoff.load(Path(folder))[2] if "fields" in fault]
        self.assertEqual(["s01.csv: P51.02", "s01.csv: P51.03"], [fault[:15] for fault in faults])

    def test_the_real_tree_can_be_read(self):
        pockets, rows, _ = handoff.load(handoff.ROOT)
        self.assertGreater(len(pockets), 0)
        self.assertGreater(len(rows), 0)
        handoff.page(pockets, rows, *handoff.compare(pockets, rows))


if __name__ == "__main__":
    unittest.main()
