import hashlib
import json
import tempfile
import unittest
from pathlib import Path

import season_reports as reports

CLIP = {"kind": "clip", "id": "cart", "episode": 2, "what": "no_plain_form"}
CLEAN = {"title": "p75", "hash": "abc", "seen": 214, "faults": [], "numbers": {"episode_bytes_1": 5242880}}


def judged(name="media", **change):
    return reports.judge(name, json.dumps({**CLEAN, **change}), "p75", "abc")


class SeasonReportsTest(unittest.TestCase):
    def test_only_a_report_that_saw_something_and_found_nothing_has_passed(self):
        self.assertEqual((reports.PASSED, ()), judged()[:2])
        self.assertEqual((reports.FAILED, ("media: episode 2, clip cart: no_plain_form",)), judged(faults=[CLIP])[:2])

    def test_absent_of_another_build_or_blind_is_waiting_with_its_reason(self):
        absent = reports.judge("endings", None, "p75", "abc")
        self.assertEqual(reports.WAITING, absent.word)
        self.assertIn("S15", absent.reasons[0])
        for change, reason in (({"hash": "abd"}, "another build"), ({"title": "p74"}, "another build"), ({"seen": 0}, "looked at nothing")):
            for faults in ([], [CLIP]):
                claim = judged(**change, faults=faults)
                self.assertEqual(reports.WAITING, claim.word, change)
                self.assertIn(reason, claim.reasons[0])

    def test_a_sentence_cannot_hide_anywhere(self):
        said = "he said so"
        places = [{"title": said}, {"hash": said}, {"numbers": {said: 1}}, {"numbers": {"a": said}}, {"words": said}, {"seen": said}]
        places += [{"faults": [{**CLIP, key: said}]} for key in CLIP] + [{"faults": [{**CLIP, "words": said}]}, {"faults": [said]}]
        for change in places:
            claim = judged(**change)
            self.assertEqual(reports.FAILED, claim.word, change)
            self.assertTrue(claim.reasons[0].startswith("media: "))
            self.assertNotIn(said, claim.reasons[0])

    def test_a_damaged_file_fails_and_is_named(self):
        for text in ("", "{", "[]", "null", '{"title": "p75"}', json.dumps({**CLEAN, "seen": True}), json.dumps({**CLEAN, "numbers": {"a": float("nan")}})):
            claim = reports.judge("media", text, "p75", "abc")
            self.assertEqual(reports.FAILED, claim.word, text)
            self.assertTrue(claim.reasons[0].startswith("media: "))

    def test_the_folder_is_read_for_the_build_that_lies_there(self):
        with tempfile.TemporaryDirectory() as folder:
            index = b'{"title": "p75", "files": []}'
            (Path(folder) / "index.json").write_bytes(index)
            build = reports.build_of(folder)
            self.assertEqual(("p75", hashlib.sha256(index).hexdigest()), build)
            (Path(folder) / "missing.json").write_text(json.dumps({**CLEAN, "hash": build[1]}))
            found = {name: claim.word for name, claim in reports.claims(folder, *build).items()}
            self.assertEqual({"missing": reports.PASSED, "media": reports.WAITING, "endings": reports.WAITING}, found)


if __name__ == "__main__":
    unittest.main()
