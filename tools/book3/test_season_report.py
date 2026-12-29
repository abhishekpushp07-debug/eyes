import re
import unittest

import season_gate as gate
import season_report
from test_season_gate import BUILD, EPISODES, FOUND, NUMBERS, SHEET, fault, files, report

PAGE = """# p75, build 3f9a01c2d4e5, 2027-01-14

FAILED: 9 passed, 1 failed, 1 waiting.

## Waits, and for whom

**a person with a phone**

- a whole season on a weak phone (phone-floor)
  phone-floor: not written yet, its owner writes it

## Failed

- light enough, and a plain form for everything (media)
  media: episode 2, clip cart: no_plain_form

## Passed

- nothing stands for something that is still to come
- every ending has a road
- robots walk every road and are never stuck
- a person has reached every ending
- a whole season on a phone in between
- a whole season on a strong phone
- a whole season without 3D and video
- strangers play it to the end, each on another phone
- twenty of thirty strangers reach an ending

## In numbers

- home: 6000 of 10000 robot seasons
- away: 3999 of 10000 robot seasons
- late: 1 of 10000 robot seasons
- the heaviest is episode 1 with 8.0 MB, all together 16.0 MB

## Debts

- owed: 2 picture, 1 voice
- paid so far: 4
"""


def page(debts=None, **changed):
    return season_report.page(gate.results(files(**changed), SHEET, "p75", BUILD, EPISODES, FOUND), debts, "p75", BUILD, "2027-01-14")


class SeasonReportTest(unittest.TestCase):
    def test_the_page_of_a_season_that_is_nearly_there(self):
        debts = {"owed": {"picture": 2, "voice": 1}, "paid": 4}
        self.assertEqual(PAGE, page(debts, phone_floor=None, media=report(NUMBERS["media"], [fault("clip", "no_plain_form")])))

    def test_what_waits_stands_before_what_failed(self):
        text = page(panel=None, missing=report({}, [fault("voice", "placeholder")]))
        self.assertLess(text.index("## Waits"), text.index("## Failed"))
        self.assertLess(text.index("## Failed"), text.index("## Passed"))
        self.assertNotIn("## Waits", page())

    def test_no_line_is_longer_than_140(self):
        long = {**fault("clip", "x" * 90), "id": "y" * 90}
        for text in (page(), page(missing=report({}, [long] * 40)), page(**{name.replace("-", "_"): None for name in gate.NAMES})):
            self.assertLessEqual(max(map(len, text.splitlines())), season_report.WIDTH)
        self.assertIn("and 28 more", page(missing=report({}, [long] * 40)))

    def test_a_sentence_in_a_report_never_gets_onto_the_page(self):
        words = "He was right all along"
        for broken in (report({}, [{**fault("clip", "x"), "id": words}]), report({words: 1}), report({}, [{**fault("clip", "x"), "note": words}]), words):
            text = page(missing=broken)
            self.assertIn("## Failed", text)
            self.assertIsNone(re.search("right|along", text))


if __name__ == "__main__":
    unittest.main()
