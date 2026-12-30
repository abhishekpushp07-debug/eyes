import io
import re
import tempfile
import unittest
from contextlib import redirect_stdout
from pathlib import Path
from unittest.mock import patch

import people
from season_reports import FAILED, PASSED, WAITING, Build, judge

BUILD, ENGINE = "3f9a01c2d4e5" + "0" * 52, "5b470c502aaa" + "0" * 28
MADE_OF = f"p75,{BUILD[:12]},{ENGINE[:12]},2026-12-28"
OLD = f"p75,{'0' * 12},{ENGINE[:12]},2026-12-28"


def said(name, *lines, head=None):
    """(word, reasons, how many were seen) of a sheet with these lines."""
    sheet = "\n".join([head or ",".join(people.SHEETS[name]), *lines])
    report = people.report(name, sheet, "p75", BUILD, ENGINE)
    claim = judge(name, report and people.json.dumps(report), "p75", BUILD, ENGINE)
    return claim.word, claim.reasons, report and report["seen"]


class PeopleTest(unittest.TestCase):
    def test_a_language_counts_when_somebody_has_read_all_of_it(self):
        self.assertEqual((PASSED, (), 2), said("readers", f"{MADE_OF},hindi,0", f"{MADE_OF},english,0", f"{MADE_OF},hindi,0"))
        self.assertEqual((FAILED, ("readers: the whole title, language hindi: 3 places are wrong",), 1), said("readers", f"{MADE_OF},hindi,3"))
        self.assertEqual((PASSED, (), 1), said("readers", f"{MADE_OF},hindi,3", f"{MADE_OF},hindi,0"), "he read it once more")

    def test_a_stranger_counts_on_a_phone_of_his_own_and_one_who_stops_is_a_fault(self):
        whole = [f"{MADE_OF},{phone},0" for phone in people.PHONES]
        self.assertEqual((PASSED, (), 3), said("strangers", *whole, whole[0]))
        self.assertEqual((PASSED, (), 1), said("strangers", *[whole[0]] * 3))
        self.assertEqual((FAILED, ("strangers: episode 4, stranger middle: has stopped",), 3), said("strangers", *whole, f"{MADE_OF},middle,4"))

    def test_another_build_and_an_empty_sheet_wait_and_say_where_to_write(self):
        for name, kind in (("readers", "hindi"), ("strangers", "floor")):
            waits = (WAITING, (f"{name}: not written yet, a line in docs/book3/{name}.csv writes it",), None)
            for lines in ((), (f"{OLD},{kind},0",), (f"{MADE_OF},{kind},0".replace("p75", "mini"),)):
                self.assertEqual(waits, said(name, *lines))

    def test_a_line_that_nobody_can_read_is_named_and_never_quoted(self):
        words = "He was right all along"
        for line, field in ((f"{MADE_OF},{words},0", "language"), (f"{MADE_OF},hindi,{words}", "wrong"), (words, "title"), (f"{MADE_OF},hindi,0,{words}", "too many fields")):
            word, reasons, _ = said("readers", f"{MADE_OF},english,0", line)
            self.assertEqual((FAILED, (f"readers: the whole title, line readers.csv:3: has a wrong {field}",)), (word, reasons))
        self.assertEqual((FAILED, ("strangers: the whole title, line strangers.csv:1: has a wrong first line",), 1), said("strangers", head="phone"))

    def test_the_command_prints_lines_that_the_sheet_takes(self):
        with tempfile.TemporaryDirectory() as folder, redirect_stdout(io.StringIO()) as out:
            build = Build("p75", BUILD, ENGINE, 2, 4)
            with patch.object(people, "BOOK", Path(folder)), patch.object(people.reports, "build_of", return_value=build):
                for name, forms in people.SHEETS.items():
                    (Path(folder) / f"{name}.csv").write_text(",".join(forms) + "\n")
                self.assertEqual((0, 2), (people.main(["p75"]), people.main([])))
        lines = re.findall(r"^p75,.*$", out.getvalue(), re.M)
        for name, copied in (("readers", lines[:3]), ("strangers", lines[3:])):
            self.assertEqual((PASSED, (), 3), said(name, *copied))

    def test_the_real_sheets_are_in_order_and_the_page_tells_of_both(self):
        page = (people.BOOK / "endings.md").read_text(encoding="utf-8")
        for name, text in people.texts("p75", BUILD, ENGINE).items():
            self.assertNotEqual(FAILED, judge(name, text, "p75", BUILD, ENGINE).word)
            self.assertIn(f"docs/book3/{name}.csv", page)
        for word in (*people.LANGUAGES, "wrong", "stopped"):
            self.assertIn(f"`{word}`", page)


if __name__ == "__main__":
    unittest.main()
