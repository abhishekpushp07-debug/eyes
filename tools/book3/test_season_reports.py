import hashlib
import io
import json
import tempfile
import unittest
from contextlib import redirect_stdout
from pathlib import Path
from unittest.mock import patch

import season_reports as reports

CLIP = {"kind": "clip", "id": "cart", "episode": 2, "what": "no_plain_form"}
CLEAN = {"title": "p75", "hash": "abc", "engine": "e1", "seen": 214, "faults": [], "numbers": {"episode_bytes_1": 5242880, "stuck": 0}}


def judged(name="media", **change):
    return reports.judge(name, json.dumps({**CLEAN, **change}), "p75", "abc", "e1")


class SeasonReportsTest(unittest.TestCase):
    def test_only_a_report_that_saw_something_and_found_nothing_has_passed(self):
        self.assertEqual((reports.PASSED, ()), judged()[:2])
        self.assertEqual((reports.FAILED, ("media: episode 2, clip cart: no_plain_form",)), judged(faults=[CLIP])[:2])

    def test_absent_of_another_build_or_blind_is_waiting_with_its_reason(self):
        absent = reports.judge("endings", None, "p75", "abc", "e1")
        self.assertEqual(reports.WAITING, absent.word)
        self.assertIn("S15", absent.reasons[0])
        old = [({"hash": "abd"}, "another build"), ({"title": "p74"}, "another build"), ({"engine": "e2"}, "another engine")]
        for change, reason in (*old, ({"seen": 0}, "looked at nothing")):
            for faults in ([], [CLIP]):
                claim = judged(**change, faults=faults)
                self.assertEqual(reports.WAITING, claim.word, change)
                self.assertIn(reason, claim.reasons[0])

    def test_a_sentence_cannot_hide_anywhere(self):
        said = "he said so"
        places = [{"title": said}, {"hash": said}, {"engine": said}, {"numbers": {said: 1}}, {"numbers": {"a": said}}, {"words": said}, {"seen": said}]
        places += [{"faults": [{**CLIP, key: said}]} for key in CLIP] + [{"faults": [{**CLIP, "words": said}]}, {"faults": [said]}]
        for change in places:
            claim = judged(**change)
            self.assertEqual(reports.FAILED, claim.word, change)
            self.assertTrue(claim.reasons[0].startswith("media: "))
            self.assertNotIn(said, claim.reasons[0])

    def test_a_damaged_file_fails_and_is_named(self):
        whole = json.dumps(CLEAN)
        twice = [whole.replace('"faults": []', f'"faults": {json.dumps([CLIP])}, "faults": []')]
        twice += [whole.replace('"numbers": {', '"numbers": {"episode_bytes_1": 9, ')]
        numbers = [json.dumps({**CLEAN, "numbers": {"a": number}}) for number in (float("nan"), float("inf"), -1, 10**400, True)]
        damaged = ["", "{", "[]", "null", '{"title": "p75"}', whole[:-1], whole.encode()[:-3] + b"\xff}", json.dumps({**CLEAN, "seen": True})]
        for text in damaged + twice + numbers:
            claim = reports.judge("media", text, "p75", "abc", "e1")
            self.assertEqual(reports.FAILED, claim.word, text)
            self.assertTrue(claim.reasons[0].startswith("media: "))

    def test_the_command_reads_the_build_that_lies_there_and_passes_only_with_all_three(self):
        with tempfile.TemporaryDirectory() as folder, patch.object(reports, "FOLDER", Path(folder)), redirect_stdout(io.StringIO()) as said:
            index = b'{"title": "p75", "files": [{"path": "s1/e01.pack"}, {"path": "title.pack"}, {"path": "s1/e02.pack"}]}'
            (Path(folder) / "index.json").write_bytes(index)
            build = reports.build_of(folder)
            self.assertEqual(("p75", hashlib.sha256(index).hexdigest(), reports.engine_of(), 2, 3), build)
            clean = json.dumps({**CLEAN, "hash": build.hash, "engine": build.engine, "seen": 1})
            for name in reports.OWNERS:
                self.assertEqual(2, reports.main([folder]))
                (Path(folder) / f"{name}.json").write_text(clean)
            self.assertEqual(0, reports.main([folder]))
            (Path(folder) / "media.json").write_bytes(b"\xff")
            (Path(folder) / "missing.json").unlink()
            self.assertEqual(1, reports.main([folder]))
        self.assertIn("failed  media\n  media: is no JSON\n", said.getvalue())

    def test_an_engine_is_new_with_each_change_of_it_and_with_nothing_else(self):
        with tempfile.TemporaryDirectory() as folder, patch.object(reports, "ROOT", Path(folder)), redirect_stdout(io.StringIO()) as said:
            def write(file, text):
                (Path(folder) / file).parent.mkdir(parents=True, exist_ok=True)
                (Path(folder) / file).write_text(text)
                return reports.engine_of()

            for place in reports.ENGINE:
                with self.assertRaises(SystemExit):
                    reports.engine_of()
                (Path(folder) / place / "a").mkdir(parents=True)
                (Path(folder) / place / "a/A.kt").write_text("1")
            first = reports.engine_of()
            self.assertEqual({first}, {write("docs/page.md", "1"), write(f"{reports.ENGINE[0]}/a/A.kt", "1")})
            changed = {write(f"{place}/a/{file}", "2") for place in reports.ENGINE for file in ("A.kt", "B.kt")}
            self.assertEqual(6, len(changed - {first}))
            (Path(folder) / reports.ENGINE[0] / "a/B.kt").rename(Path(folder) / reports.ENGINE[0] / "a/C.kt")
            self.assertNotIn(reports.engine_of(), changed)
            self.assertEqual(0, reports.main(["--engine"]))
            self.assertEqual(reports.engine_of(), said.getvalue().strip())


if __name__ == "__main__":
    unittest.main()
