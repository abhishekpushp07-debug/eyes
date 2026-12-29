import csv
import io
import json
import subprocess
import tempfile
import unittest
from contextlib import redirect_stdout
from pathlib import Path
from unittest.mock import patch

import season_debt as debt
from season_reports import FAILED, PASSED, WAITING, Claim, judge

CART = {"kind": "clip", "id": "cart", "episode": 2, "what": "no_file"}
ROOM = {"kind": "place", "id": "shed", "episode": 1, "what": "stand_in"}


def claim(*faults, title="p75"):
    return Claim(FAILED if faults else PASSED, (), {"title": title, "hash": "abc", "engine": "e1", "seen": 9, "faults": list(faults), "numbers": {}})


class SeasonDebtTest(unittest.TestCase):
    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.out = Path(folder.name) / "debt"

    def days(self, *steps):
        """Each step is a day and what is owed on it. Returns kind, first day and day of payment of every line."""
        for day, faults in steps:
            debt.run(claim(*faults), self.out, day)
        with (self.out / "debt.csv").open(newline="") as lines:
            return [(row["kind"], row["since"], row["paid"]) for row in csv.DictReader(lines)]

    def test_a_later_day_keeps_the_first_one(self):
        self.assertEqual([("clip", "d1", ""), ("place", "d2", "")], self.days(("d1", [CART]), ("d2", [CART, ROOM]), ("d3", [ROOM, CART])))

    def test_a_paid_debt_moves_to_the_end_and_gets_its_day_once(self):
        self.assertEqual([("place", "d1", ""), ("clip", "d1", "d2")], self.days(("d1", [CART, ROOM]), ("d2", [ROOM]), ("d3", [ROOM])))

    def test_a_debt_that_comes_back_keeps_its_history(self):
        self.assertEqual([("clip", "d3", ""), ("clip", "d1", "d2")], self.days(("d1", [CART]), ("d2", []), ("d3", [CART]), ("d4", [CART])))

    def test_the_counts_hold_no_id(self):
        self.days(("d1", [CART, {**CART, "id": "gate"}, ROOM]), ("d2", [CART, ROOM]))
        text = (self.out / "debt.json").read_text()
        self.assertEqual({"owed:clip": 1, "owed:place": 1, "paid": 1}, json.loads(text)["numbers"])
        self.assertEqual([PASSED, WAITING, WAITING], [judge("debt", text, "p75", *build).word for build in (("abc", "e1"), ("abd", "e1"), ("abc", "e2"))])
        for name in ("cart", "gate", "shed"):
            self.assertNotIn(name, text)

    def test_without_a_report_of_this_build_nothing_is_paid(self):
        self.days(("d1", [CART]))
        before = (self.out / "debt.csv").read_text()
        self.assertEqual("missing: belongs to another build", debt.run(Claim(WAITING, ("missing: belongs to another build",)), self.out, "d2"))
        self.assertEqual(before, (self.out / "debt.csv").read_text())

    def test_a_report_that_has_not_looked_at_everything_pays_nothing(self):
        self.days(("d1", [CART]))
        before = (self.out / "debt.csv").read_text()
        for seen, word in ((8, WAITING), (9, PASSED)):
            text = json.dumps({**claim().report, "report": "missing", "seen": seen})
            build = debt.reports.Build("p75", "abc", "e1", 2, 9)
            with patch.object(debt.reports, "text_of", side_effect=lambda name: text if name == "missing" else None):
                found = debt.reports.claims(build)["missing"]
            self.assertEqual(word, found.word)
            said = debt.run(found, self.out, "d2")
            self.assertEqual(("missing: has seen 8 of 9 files", before) if word == WAITING else ("0 owed, 1 paid today", before.replace("d1,", "d1,d2")),
                             (said, (self.out / "debt.csv").read_text()))

    def test_the_list_never_goes_into_a_repository(self):
        """What is owed names every open thing of the story, and the repository is public."""
        self.out.parent.mkdir(exist_ok=True)
        subprocess.run(["git", "init", "-q", str(self.out.parent)], check=True)
        (self.out.parent / ".gitignore").write_text("/build/\n")
        with patch.object(debt.reports, "build_of"), patch.object(debt.reports, "claims", return_value={"missing": claim(CART)}):
            with self.assertRaisesRegex(SystemExit, "lies in the repository"):
                debt.main(["p75", "--out", str(self.out / "new")])
            self.assertFalse(self.out.exists())
            with redirect_stdout(io.StringIO()):
                self.assertEqual(0, debt.main(["p75", "--out", str(self.out.parent / "build/debt")]))

    def test_a_damaged_list_or_one_of_another_title_is_left_as_it_is(self):
        self.days(("d1", [CART]))
        whole = (self.out / "debt.csv").read_text()
        damaged = (whole.replace("p75", "")[:-1], whole.replace("since", "from"), "")
        for before, one in ((whole, claim(title="mini")), *((text, claim(CART)) for text in damaged)):
            (self.out / "debt.csv").write_text(before)
            with self.assertRaisesRegex(SystemExit, "debt.csv: "):
                debt.run(one, self.out, "d2")
            self.assertEqual(before, (self.out / "debt.csv").read_text())

    def test_the_command_says_what_it_has_written_and_waits_without_a_report(self):
        call = ["build/titles/p75", "--out", str(self.out)]
        part = Claim(WAITING, ("missing: has seen 8 of 9 files",), claim().report)
        with patch.object(debt.reports, "build_of"), redirect_stdout(io.StringIO()) as said:
            for found, code in ((claim(CART, ROOM), 0), (claim(ROOM), 0), (Claim(WAITING, ("missing: not written yet",)), 2), (part, 2)):
                with patch.object(debt.reports, "claims", return_value={"missing": found}):
                    self.assertEqual(code, debt.main(call))
        self.assertEqual(["2 owed, 0 paid today", "1 owed, 1 paid today", "missing: not written yet", "missing: has seen 8 of 9 files"], said.getvalue().splitlines())


if __name__ == "__main__":
    unittest.main()
