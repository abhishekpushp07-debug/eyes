import datetime
import io
import json
import re
import tempfile
import unittest
from contextlib import redirect_stdout
from pathlib import Path
from unittest.mock import patch

import endings
from season_reports import FAILED, PASSED, WAITING

BUILD, ENGINE = "3f9a01c2d4e5" + "0" * 52, "5b470c502aaa" + "0" * 28
KNOWN = ["home", "away", "late"]


def sheet(*lines):
    return "\n".join([",".join(endings.HEAD), *lines]) + "\n"


def line(ending="home", title="p75", build=BUILD[:12], engine=ENGINE[:12], day="2026-12-28", phone="floor", note="1"):
    return ",".join((title, ending, build, engine, day, phone, note))


class EndingsTest(unittest.TestCase):
    def judge(self, *lines, known=KNOWN):
        return endings.judge(sheet(*lines), known, "p75", BUILD, ENGINE)

    def test_every_ending_has_its_line_or_waits(self):
        self.assertEqual(PASSED, self.judge(*map(line, KNOWN), line("home", note="2")).word)
        claim = self.judge(line("home"))
        self.assertEqual((WAITING, 2), (claim.word, len(claim.reasons)))
        self.assertIn("away", claim.reasons[0])

    def test_an_ending_of_another_build_engine_or_title_does_not_count(self):
        for other in (line(build="0" * 12), line(engine="0" * 12), line(title="mini")):
            self.assertEqual((WAITING, 3), (self.judge(other).word, len(self.judge(other).reasons)))

    def test_an_unknown_id_fails(self):
        claim = self.judge(*map(line, KNOWN), line("gone"))
        self.assertEqual((FAILED, 1), (claim.word, len(claim.reasons)))
        self.assertIn("line 5", claim.reasons[0])

    def test_a_line_with_free_text_fails_and_the_text_is_never_printed(self):
        words = "He was right all along"
        fields = [line(**{name: words}) for name in ("title", "ending", "build", "engine", "day", "phone", "note")]
        for broken in (*fields, line() + "," + words, words):
            claim = self.judge(*map(line, KNOWN), broken)
            self.assertEqual(FAILED, claim.word)
            self.assertNotIn("right", " ".join(claim.reasons))

    def test_each_phone_that_the_page_offers_may_stand_in_a_line_and_no_other(self):
        page = (endings.SHEET.parent / "endings.md").read_text(encoding="utf-8")
        offered = re.findall("`([a-z]+)`", next(row for row in page.splitlines() if row.startswith("| phone |")))
        self.assertEqual({"floor", "middle", "reference"}, set(offered))
        for phone in offered:
            self.assertEqual(PASSED, self.judge(*(line(ending, phone=phone) for ending in KNOWN)).word, phone)
        self.assertEqual(("endings.csv, line 2: phone",), self.judge(line(phone="weak")).reasons)

    def test_a_day_that_does_not_exist_and_a_missing_head_fail(self):
        for day in ("2026-02-30", "14.01.2026", "20260114"):
            self.assertEqual(FAILED, self.judge(*map(line, KNOWN), line(day=day)).word)
        self.assertEqual(FAILED, endings.judge("", KNOWN, "p75", BUILD, ENGINE).word)

    def test_nobody_has_reached_an_ending_on_a_day_to_come(self):
        for ahead, word in ((0, PASSED), (1, PASSED), (2, FAILED)):
            day = (datetime.date.today() + datetime.timedelta(days=ahead)).isoformat()
            self.assertEqual(word, self.judge(*(line(ending, day=day) for ending in KNOWN)).word)

    def test_an_unknown_id_of_another_title_is_none_of_our_business(self):
        self.assertEqual(PASSED, self.judge(*map(line, KNOWN), line("gone", title="mini")).word)

    def test_no_known_ending_is_no_pass(self):
        for lines in ((), (line(),)):
            self.assertEqual(WAITING, self.judge(*lines, known=[]).word)
        self.assertEqual(KNOWN, endings.ids({"numbers": {"seasons": 9, "ending:home": 4, "ending:away": 5, "ending:late": 0}}))

    def test_the_real_sheet_is_in_order(self):
        self.assertNotEqual(FAILED, endings.judge(endings.text_of(endings.SHEET), [], "p75", BUILD, ENGINE).word)

    def test_the_command_ends_with_the_word_and_a_sheet_that_is_no_text_fails(self):
        campaign = {"report": "campaign", "title": "p75", "hash": BUILD, "engine": ENGINE, "seen": 9, "faults": [], "numbers": {f"ending:{ending}": 3 for ending in KNOWN}}
        with tempfile.TemporaryDirectory() as folder:
            place, file = Path(folder), Path(folder) / "endings.csv"
            whole, build = sheet(*map(line, KNOWN)).encode(), endings.reports.Build("p75", BUILD, ENGINE, 3, 5)
            reports = patch.multiple(endings.reports, FOLDER=place, build_of=lambda _: build)
            with reports, patch.object(endings, "SHEET", file), redirect_stdout(io.StringIO()) as said:
                self.assertEqual(1, endings.main(["p75"]))
                file.write_bytes(whole)
                self.assertEqual(2, endings.main(["p75"]))
                (place / "campaign.json").write_text(json.dumps(campaign))
                self.assertEqual(0, endings.main(["p75"]))
                file.write_bytes(sheet().encode())
                self.assertEqual(2, endings.main(["p75"]))
                file.write_bytes(whole + b"p75,home,\xff\n")
                self.assertEqual(1, endings.main(["p75"]))
        self.assertIn(f"\np75,late,{BUILD[:12]},{ENGINE[:12]},{datetime.date.today()},floor,0\n", said.getvalue())
        self.assertIn("endings.csv, line 5: build, engine, day, phone, note", said.getvalue())


if __name__ == "__main__":
    unittest.main()
