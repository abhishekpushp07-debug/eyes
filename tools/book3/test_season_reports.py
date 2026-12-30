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
CLEAN = {"report": "media", "title": "p75", "hash": "abc", "engine": "e1", "seen": 214, "faults": [], "numbers": {"episode_bytes_1": 5242880, "stuck": 0}}


def judged(name="media", **change):
    return reports.judge(name, json.dumps({**CLEAN, **change}), "p75", "abc", "e1")


def compiled(folder):
    """A compiled title of two episodes. Returns its index."""
    listed = []
    for path, data in {"s1/e01.pack": b"1", "s1/e02.pack": b"22", "title.pack": b"333"}.items():
        file = Path(folder) / path
        file.parent.mkdir(exist_ok=True)
        file.write_bytes(data)
        listed.append({"path": path, "size": len(data), "sha256": hashlib.sha256(data).hexdigest()})
    index = Path(folder) / "index.json"
    index.write_text(json.dumps({"title": "p75", "files": listed}))
    return index


class SeasonReportsTest(unittest.TestCase):
    def test_only_a_report_that_saw_something_and_found_nothing_has_passed(self):
        self.assertEqual((reports.PASSED, ()), judged()[:2])
        self.assertEqual((reports.FAILED, ("media: episode 2, clip cart: no plain form",)), judged(faults=[CLIP])[:2])

    def test_absent_of_another_build_or_blind_is_waiting_with_its_reason(self):
        absent = reports.judge("endings", None, "p75", "abc", "e1")
        self.assertEqual(reports.WAITING, absent.word)
        self.assertIn("./gradlew :script:cli:seasonReports -Pstudio.title=p75 writes it", absent.reasons[0])
        old = [({"hash": "abd"}, "another build"), ({"title": "p74"}, "another build"), ({"engine": "e2"}, "another engine")]
        for change, reason in (*old, ({"seen": 0}, "looked at nothing")):
            for faults in ([], [CLIP]):
                claim = judged(**change, faults=faults)
                self.assertEqual(reports.WAITING, claim.word, change)
                self.assertIn(reason, claim.reasons[0])
        nothing = reports.judge("endings", json.dumps({**CLEAN, "report": "endings", "seen": 0}), "p75", "abc", "e1")
        self.assertEqual(("endings: has looked at nothing, the title has no book/endings.toml that can be read",), nothing.reasons)

    def test_what_belongs_to_no_episode_is_wrong_in_the_whole_title(self):
        self.assertEqual(("media: the whole title, clip cart: no plain form",), judged(faults=[{**CLIP, "episode": 0}]).reasons)

    def test_a_sentence_cannot_hide_anywhere(self):
        said = "he said so"
        places = [{"title": said}, {"hash": said}, {"engine": said}, {"numbers": {said: 1}}, {"numbers": {"a": said}}, {"words": said}, {"seen": said}]
        places += [{"faults": [{**CLIP, key: said}]} for key in CLIP] + [{"faults": [{**CLIP, "words": said}]}, {"faults": [said]}]
        for change in places:
            claim = judged(**change)
            self.assertEqual(reports.FAILED, claim.word, change)
            self.assertTrue(claim.reasons[0].startswith("media: "))
            self.assertNotIn(said, claim.reasons[0])

    def test_a_sentence_whose_words_are_tied_together_is_not_printed(self):
        said = "he_was_right_all_along_and_she_never_told_him"
        for key, word in (("kind", "of a fault is no plain name"), ("what", "of a fault is no plain name"), ("id", "episode 2, clip with a long name: no plain form")):
            claim = judged(faults=[{**CLIP, key: said}])
            self.assertEqual(reports.FAILED, claim.word)
            self.assertIn(word, claim.reasons[0])
            self.assertNotIn("right", claim.reasons[0])
        self.assertIn(said[:40], judged(faults=[{**CLIP, "id": said[:40]}]).reasons[0])

    def test_a_report_under_another_name_proves_nothing(self):
        text = json.dumps(CLEAN)
        silent = json.dumps({key: value for key, value in CLEAN.items() if key != "report"})
        words = {("media", text): reports.PASSED, ("phone-floor", text): reports.FAILED, ("missing", text): reports.FAILED,
                 ("media", silent): reports.FAILED, ("phone-floor", silent): reports.FAILED, ("debt", silent): reports.FAILED}
        self.assertEqual(words, {(name, report): reports.judge(name, report, "p75", "abc", "e1").word for name, report in words})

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
            index = compiled(folder)
            build = reports.build_of(folder)
            self.assertEqual(("p75", hashlib.sha256(index.read_bytes()).hexdigest(), reports.engine_of(), 2, 3), build)

            def write(name, seen=3):
                (Path(folder) / f"{name}.json").write_text(json.dumps({**CLEAN, "report": name, "hash": build.hash, "engine": build.engine, "seen": seen}))

            for name in reports.OWNERS:
                self.assertEqual(2, reports.main([folder]))
                write(name)
            self.assertEqual(0, reports.main([folder]))
            for name in ("missing", "media"):
                for seen in (2, 4):
                    write(name, seen)
                    self.assertEqual(2, reports.main([folder]))
                    self.assertIn(f"waiting {name}\n  {name}: has seen {seen} of 3 files\n", said.getvalue())
                write(name)
            (Path(folder) / "media.json").write_bytes(b"\xff")
            (Path(folder) / "missing.json").unlink()
            self.assertEqual(1, reports.main([folder]))
        self.assertIn("failed  media\n  media: is no JSON\n", said.getvalue())

    def test_a_part_that_has_found_a_fault_has_failed_and_says_both(self):
        claim = reports.whole(judged(faults=[CLIP], seen=2), "media", 3, "files")
        self.assertEqual((reports.FAILED, ("media: episode 2, clip cart: no plain form", "media: has seen 2 of 3 files")), claim[:2])

    def test_a_title_that_does_not_lie_there_as_its_index_says_has_no_build(self):
        with tempfile.TemporaryDirectory() as folder:
            index = compiled(folder)
            whole, pack = index.read_bytes(), Path(folder) / "s1/e02.pack"
            for damaged in (b"", b"[]", b"{}", whole[:-9], whole.replace(b'"size"', b'"sise"')):
                index.write_bytes(damaged)
                with self.assertRaisesRegex(SystemExit, "its index.json is not there or damaged"):
                    reports.build_of(folder)
            index.write_bytes(whole)
            for change in (lambda: pack.write_bytes(b"23"), pack.unlink):
                change()
                with self.assertRaisesRegex(SystemExit, "s1/e02.pack is not the file"):
                    reports.build_of(folder)
            index.unlink()
            with self.assertRaisesRegex(SystemExit, "not there or damaged"):
                reports.build_of(folder)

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
