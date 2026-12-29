import json
import tempfile
import unittest
from pathlib import Path

import season_debt as debt
from season_reports import FAILED, PASSED, WAITING, Claim

CART = {"kind": "clip", "id": "cart", "episode": 2, "what": "no_file"}
ROOM = {"kind": "place", "id": "shed", "episode": 1, "what": "stand_in"}


def claim(*faults):
    return Claim(FAILED if faults else PASSED, (), {"faults": list(faults)})


class SeasonDebtTest(unittest.TestCase):
    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.out = Path(folder.name) / "debt"

    def days(self, *steps):
        """Each step is a day and what is owed on it. Returns kind, first day and day of payment of every line."""
        for day, faults in steps:
            debt.run(claim(*faults), self.out, day)
        return [(row["kind"], row["since"], row["paid"]) for row in debt.read(self.out / "debt.csv")]

    def test_a_later_day_keeps_the_first_one(self):
        self.assertEqual([("clip", "d1", ""), ("place", "d2", "")], self.days(("d1", [CART]), ("d2", [CART, ROOM]), ("d3", [ROOM, CART])))

    def test_a_paid_debt_moves_to_the_end_and_gets_its_day_once(self):
        self.assertEqual([("place", "d1", ""), ("clip", "d1", "d2")], self.days(("d1", [CART, ROOM]), ("d2", [ROOM]), ("d3", [ROOM])))

    def test_a_debt_that_comes_back_keeps_its_history(self):
        self.assertEqual([("clip", "d3", ""), ("clip", "d1", "d2")], self.days(("d1", [CART]), ("d2", []), ("d3", [CART]), ("d4", [CART])))

    def test_the_counts_hold_no_id(self):
        self.days(("d1", [CART, {**CART, "id": "gate"}, ROOM]), ("d2", [CART, ROOM]))
        text = (self.out / "debt.json").read_text()
        self.assertEqual({"owed": {"clip": 1, "place": 1}, "paid": 1}, json.loads(text))
        for name in ("cart", "gate", "shed"):
            self.assertNotIn(name, text)

    def test_without_a_report_of_this_build_nothing_is_paid(self):
        self.days(("d1", [CART]))
        before = (self.out / "debt.csv").read_text()
        self.assertEqual("missing: belongs to another build", debt.run(Claim(WAITING, ("missing: belongs to another build",)), self.out, "d2"))
        self.assertEqual(before, (self.out / "debt.csv").read_text())


if __name__ == "__main__":
    unittest.main()
