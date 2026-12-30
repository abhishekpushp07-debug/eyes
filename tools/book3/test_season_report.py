import json
import re
import unittest

import season_gate as gate
import season_report
import test_season_gate as whole
from season_reports import judge
from test_season_gate import BUILD, FOUND, NUMBERS, SHEET, fault, files, report

PAGE = """# p75, build 3f9a01c2d4e5, engine 5b470c502aaa, 2027-01-14

FAILED: 10 passed, 1 failed, 1 waiting.

Judged is the debug compile, which the robots and the phones play. The release compile has another number and has to tell the same.

## Waits, and for whom

**a person with a phone**

- a whole season on a weak phone (phone-floor)
  phone-floor: not written yet, tools/device/season-run.sh floor p75 writes it

## Failed

- light enough, and a plain form for everything (media)
  media: episode 2, clip cart: no plain form

## Passed

- nothing stands for something that is still to come
- every ending has a road
- robots walk every road and are never stuck
- a person has reached every ending
- a whole season on a phone in between
- a whole season on a strong phone
- a whole season without 3D and video
- somebody has read all of it in each language
- strangers play it to the end, each on another phone
- twenty of thirty strangers reach an ending

## In numbers

- home: 6000 of 10000 robot seasons
- away: 3999 of 10000 robot seasons
- late: 1 of 10000 robot seasons
- the heaviest is episode 1 with 10.0 MB installed, 4.0 MB of it films, all together 16.0 MB

## Debts

- owed: 2 picture, 1 voice
- paid so far: 4
"""


def page(debts=None, **changed):
    return season_report.page(gate.results(files(**changed), SHEET, BUILD, FOUND), debts, BUILD, "2027-01-14")


class SeasonReportTest(unittest.TestCase):
    def test_the_page_of_a_season_that_is_nearly_there(self):
        debts = judge("debt", report("debt", {"owed:picture": 2, "owed:voice": 1, "paid": 4}), *BUILD[:3])
        self.assertEqual(PAGE, page(debts, phone_floor=None, media=report("media", NUMBERS["media"], [fault("clip", "no_plain_form")])))

    def test_what_waits_stands_before_what_failed(self):
        text = page(panel=None, missing=report("missing", {}, [fault("voice", "placeholder")]))
        self.assertLess(text.index("## Waits"), text.index("## Failed"))
        self.assertLess(text.index("## Failed"), text.index("## Passed"))
        self.assertNotIn("## Waits", page())

    def test_what_is_yellow_is_read_although_it_has_passed(self):
        text = page(media=report("media", {**NUMBERS["media"], "films_small_bytes_1": 6_400_000}))
        self.assertIn("- light enough, and a plain form for everything\n  media: yellow, episode 1 has 6400000 of 8000000 bytes in small films\n", text)
        self.assertTrue(text.split("\n")[2].startswith("PASSED: 12 passed"))

    def test_no_line_is_longer_than_140(self):
        long = {"kind": "k" * 40, "id": "y" * 40, "episode": 2, "what": "x" * 40}
        for text in (page(), page(missing=report("missing", {}, [long] * 40)), page(**{name.replace("-", "_"): None for name in gate.NAMES})):
            self.assertLessEqual(max(map(len, text.splitlines())), 140)
        self.assertIn("and 28 more", page(missing=report("missing", {}, [long] * 40)))
        self.assertNotIn(" more\n", page(missing=report("missing", {}, [long] * season_report.MOST)))
        counts = {f"ending:{'z' * 150}": 10000, "seasons": 10000, "stuck": 0}
        debts = judge("debt", report("debt", {f"owed:{'k' * 9}{number}": 1 for number in range(40)}), *BUILD[:3])
        self.assertLessEqual(max(map(len, page(debts, campaign=report("campaign", counts)).splitlines())), 140)

    def test_everybody_finds_only_his_own_lines(self):
        text = page(panel=None, phone_plain=None).split("## Passed")[0]
        self.assertEqual(["phone-plain", "panel"], re.findall(r"\*\*\n\n- .*\((.*)\)\n  .*\n\n", text))
        self.assertNotIn("## Passed", page(**{name.replace("-", "_"): None for name in gate.NAMES}))

    def test_debts_are_those_of_this_build(self):
        for text, line in {
            report("debt", {"owed:clip": 3}, build="0" * 64): "- debt: belongs to another build",
            report("debt", {"owed:he was right": 3}): "- debt: numbers must be",
            report("debt", {"paid": 2}): "- owed: nothing\n- paid so far: 2",
        }.items():
            self.assertIn(f"## Debts\n\n{line}", page(judge("debt", text, *BUILD[:3])))

    def test_a_sentence_in_a_report_never_gets_onto_the_page(self):
        words = "He was right all along"
        for broken in (report("missing", {}, [{**fault("clip", "x"), "id": words}]), report("missing", {words: 1}), report("missing", {}, [{**fault("clip", "x"), "note": words}]), words):
            text = page(missing=broken)
            self.assertIn("## Failed", text)
            self.assertIsNone(re.search("right|along", text))


class ThePageOfTheseFilesTest(whole.TheCommandTest):
    """Every damage once more: the page ends with the code of the gate."""

    main = staticmethod(season_report.main)

    def test_the_debts_are_read_from_their_file(self):
        file = self.place / "debt.json"
        for text, line in ((report("debt", {"owed:clip": 3}, build=self.build.hash, engine=self.build.engine), "- owed: 3 clip"), ("", "- debt: is no JSON")):
            file.write_text(text)
            code, said = self.ends(str(self.place), str(file))
            self.assertEqual(0, code)
            self.assertIn(line, said)


if __name__ == "__main__":
    unittest.main()
