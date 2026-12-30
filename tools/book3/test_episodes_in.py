"""The evening asks its questions in one order, stops at the first no, and never calls a question answered that nobody asked."""
import os
import stat
import subprocess
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
TITLE = "p69"
STUB = """#!/usr/bin/env bash
echo "$(basename "$0") $*" >> "$CALLS"
case "$*" in *"$NO"*) echo "e2.story:7: this is open"; exit 1 ;; esac
[ "$1" = diff ] && echo "${DIFF:-s1 1 SAME Save continues}"
exit 0
"""


class Evening(unittest.TestCase):
    def setUp(self):
        self.folder = Path(tempfile.mkdtemp())
        for name in ("studioc", "walk"):
            file = self.folder / name
            file.write_text(STUB)
            file.chmod(file.stat().st_mode | stat.S_IEXEC)

    def play(self, *words, no="nothing at all", diff=""):
        calls = self.folder / "calls"
        calls.write_text("")
        env = {**os.environ, "STUDIOC": str(self.folder / "studioc"), "WALK": str(self.folder / "walk"), "CALLS": str(calls), "NO": no}
        if diff:
            env["DIFF"] = diff
        done = subprocess.run(["bash", "tools/book3/episodes-in.sh", *words], cwd=ROOT, env=env, text=True, capture_output=True)
        page = ROOT / f"build/reports/evening/{TITLE}.md"
        return done.returncode, done.stdout, calls.read_text().splitlines(), page.read_text() if page.exists() else ""

    @property
    def whole(self):
        old = self.folder / "old"
        old.mkdir(exist_ok=True)
        return TITLE, "2-3", "--from", "/chapters", "--before", str(old)

    def test_every_question_in_its_order(self):
        code, said, calls, page = self.play(*self.whole)
        self.assertEqual(0, code, said)
        self.assertEqual(
            [
                "studioc story intake /chapters --into p69",
                "studioc compile p69",
                "studioc needs p69 --episodes 2-3",
                "studioc media p69",
                "studioc diff build/reports/evening/before build/titles/p69",
                "studioc sim p69 --through 3 --runs 10000",
                "walk p69 2",
                "walk p69 3",
            ],
            calls,
        )
        self.assertEqual(7, page.count("| yes |"))

    def test_it_stops_at_the_first_no_and_says_who(self):
        for no, calls, who in (
            ("intake", 1, "the writer"),
            ("compile", 2, "whoever binds"),
            ("needs", 3, "the writer"),
            ("media", 4, "whoever makes the pictures"),
            ("diff", 5, "the writer"),
            ("sim", 6, "whoever binds"),
            ("p69 2", 7, "whoever builds the tool"),
        ):
            code, said, made, page = self.play(*self.whole, no=no)
            self.assertEqual((1, calls), (code, len(made)), no)
            self.assertIn("this is open", said)
            self.assertIn(f"The next step is for {who}", said)
            self.assertEqual(1, page.count("**no**"), no)
            self.assertIn(who, page)

    def test_a_save_that_would_not_go_on_is_the_writers_decision(self):
        for line in ("s1 1 BREAKING Writer must decide", "Unable to verify compiled title packs"):
            code, said, calls, _ = self.play(*self.whole, diff=line)
            self.assertEqual((1, 5), (code, len(calls)), line)
            self.assertIn("Do the saves of the version before go on?", said)

    def test_the_title_that_is_out_may_be_the_one_that_is_written_anew(self):
        out = ROOT / f"build/titles/{TITLE}"
        fresh = not out.exists()
        out.mkdir(parents=True, exist_ok=True)
        code, said, calls, _ = self.play(TITLE, "1-1", "--before", str(out), "--no-glass")
        if fresh:
            out.rmdir()
        self.assertEqual(3, code, said)
        self.assertIn("studioc diff build/reports/evening/before build/titles/p69", calls)
        code, said, calls, _ = self.play(TITLE, "1-1", "--before", "/nowhere", "--no-glass")
        self.assertEqual((2, []), (code, calls), said)

    def test_what_nobody_asked_is_not_a_yes(self):
        code, said, calls, page = self.play(TITLE, "1-1", "--no-glass", "--runs", "20")
        self.assertEqual(3, code)
        self.assertEqual(["studioc compile p69", "studioc needs p69 --episodes 1-1", "studioc media p69", "studioc sim p69 --through 1 --runs 20"], calls)
        self.assertEqual(3, page.count("not asked: "))
        self.assertNotIn("tonight", said)

    def test_the_season_goes_to_the_needs_and_the_number_to_the_robot(self):
        _, _, calls, _ = self.play(TITLE, "s2.4-5", "--no-glass")
        self.assertIn("studioc needs p69 --episodes s2.4-5", calls)
        self.assertIn("studioc sim p69 --through 5 --runs 10000", calls)

    def test_words_that_make_no_sense_ask_nothing(self):
        for words in ((), (TITLE,), (TITLE, "3-2"), (TITLE, "two"), ("../x", "1-2"), (TITLE, "1-2", "--from"), (TITLE, "1-2", "--runs", "0"), (TITLE, "1-2", "more")):
            code, said, calls, _ = self.play(*words)
            self.assertEqual((2, []), (code, calls), words)
            self.assertIn("episodes-in.sh <title>", said)


if __name__ == "__main__":
    unittest.main()
