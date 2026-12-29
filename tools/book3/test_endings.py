import unittest

import endings
from season_reports import FAILED, PASSED, WAITING

BUILD = "3f9a01c2d4e5" + "0" * 52
KNOWN = ["home", "away", "late"]


def sheet(*lines):
    return "\n".join([",".join(endings.HEAD), *lines]) + "\n"


def line(ending="home", title="p75", build=BUILD[:12], day="2027-01-14", phone="floor", note="1"):
    return ",".join((title, ending, build, day, phone, note))


class EndingsTest(unittest.TestCase):
    def judge(self, *lines, known=KNOWN):
        return endings.judge(sheet(*lines), known, "p75", BUILD)

    def test_every_ending_has_its_line_or_waits(self):
        self.assertEqual(PASSED, self.judge(*map(line, KNOWN), line("home", note="2")).word)
        claim = self.judge(line("home"))
        self.assertEqual((WAITING, 2), (claim.word, len(claim.reasons)))
        self.assertIn("away", claim.reasons[0])

    def test_an_ending_of_another_build_or_title_does_not_count(self):
        for other in (line(build="0" * 12), line(title="mini")):
            self.assertEqual((WAITING, 3), (self.judge(other).word, len(self.judge(other).reasons)))

    def test_an_unknown_id_fails(self):
        claim = self.judge(*map(line, KNOWN), line("gone"))
        self.assertEqual((FAILED, 1), (claim.word, len(claim.reasons)))
        self.assertIn("line 5", claim.reasons[0])

    def test_a_line_with_free_text_fails_and_the_text_is_never_printed(self):
        words = "He was right all along"
        for broken in (line(note=words), line(words), line(phone=words), line(day=words), line(build=words), line() + "," + words, words, line(title=words)):
            claim = self.judge(*map(line, KNOWN), broken)
            self.assertEqual(FAILED, claim.word)
            self.assertNotIn("right", " ".join(claim.reasons))

    def test_a_day_that_does_not_exist_and_a_missing_head_fail(self):
        for day in ("2027-02-30", "14.01.2027", "20270114"):
            self.assertEqual(FAILED, self.judge(*map(line, KNOWN), line(day=day)).word)
        self.assertEqual(FAILED, endings.judge("", KNOWN, "p75", BUILD).word)

    def test_no_known_ending_is_no_pass(self):
        for lines in ((), (line(),)):
            self.assertEqual(WAITING, self.judge(*lines, known=[]).word)
        self.assertEqual(KNOWN, endings.ids({"numbers": {"seasons": 9, "ending:home": 4, "ending:away": 5, "ending:late": 0}}))

    def test_the_real_sheet_is_in_order(self):
        titles = {row.split(",")[0] for row in endings.SHEET.read_text().splitlines()[1:]}
        for title in titles or {"p75"}:
            self.assertNotEqual(FAILED, endings.judge(endings.SHEET.read_text(), [row.split(",")[1] for row in endings.SHEET.read_text().splitlines()[1:]], title, BUILD).word)


if __name__ == "__main__":
    unittest.main()
