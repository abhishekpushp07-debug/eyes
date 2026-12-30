"""The evening asks its questions in one order, stops at the first no, and never calls a question answered that nobody asked."""
import os
import stat
import subprocess
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
TITLE = "p69"
# It says what the real tools say when they are through, or what lies in $SAY under its first word.
STUB = """#!/usr/bin/env bash
echo "$(basename "$0") $*" >> "$CALLS"
case "$*" in *"$NO"*) echo "e2.story:7: this is open"; exit 1 ;; esac
if [ -f "$SAY/$1" ]; then cat "$SAY/$1"
else case $1 in
  story) echo "Read from the folder: chapters 1, 2, 3, 4, 5. Left aside and not played: 7 files."; [ $# = 5 ] || exit 1 ;;
  compile) echo "Compiled /somewhere/build/titles/$2"; [ -z "${ANEW:-}" ] || echo anew > "build/titles/$2/title.pack" ;;
  needs) span=${4##*.}; echo "Episodes $((10#${span%-*})) to $((10#${span#*-})) are settled" ;;
  media) echo "0 questions not asked yet" ;;
  diff) echo "${DIFF:-s1/e1 SAME ? Save continues}"; [ ! -f "$2/s1/e02.pack" ] || echo "s1/e2 TEXT ? Save continues" ;;
  sim) printf '%s\\n' "$2 through s1.e$4: $6 seasons, seed 1" "Nothing stands in the way" ;;
  *) echo "$1 · cover · 2 of 2 walks ended · 0 findings · 0 open" ;;
esac; fi
case "$*" in *"$DIES"*) kill -9 $$ ;; *"$LATE"*) exit 1 ;; esac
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
        calls, no_one = self.folder / "calls", "nothing at all"
        calls.write_text("")
        env = {**os.environ, "STUDIOC": str(self.folder / "studioc"), "WALK": str(self.folder / "walk"), "CALLS": str(calls), "NO": no, "SAY": str(self.folder / "say"), "DIES": no_one, "LATE": no_one}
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


class Night(unittest.TestCase):
    """A yes that nobody earned is the dangerous fault. Each evening has a tree of its own, with a space in its path."""

    def setUp(self):
        self.root = Path(tempfile.mkdtemp()) / "my tree"
        for folder in ("say", "sub", "my chapters", "tools/book3", f"titles/{TITLE}"):
            (self.root / folder).mkdir(parents=True)
        subprocess.run(["git", "init", "-q", str(self.root)], check=True)
        for name in ("studioc", "walk"):
            (self.root / name).write_text(STUB)
            (self.root / name).chmod(0o755)
        self.season("s1", 3)
        self.page = self.root / f"build/reports/evening/{TITLE}.md"

    def season(self, name, count):
        rows = ", ".join(f'{{id="{name}{n}", number={n}, file="e{n}.story"}}' for n in range(1, count + 1))
        with open(self.root / f"titles/{TITLE}/title.toml", "a") as file:
            file.write(f'[[seasons]]\nid = "{name}"\nepisodes = [{rows}]\n')

    def out(self, *packs, folder="old"):
        """A compiled title that players have."""
        for name in (*packs, "title.pack"):
            file = self.root / folder / name
            file.parent.mkdir(parents=True, exist_ok=True)
            file.write_text("of yesterday")
        return folder

    def play(self, *words, here="", **more):
        calls = self.root / "calls"
        calls.write_text("")
        env = {name: value for name, value in os.environ.items() if name != "STUDIOC"}
        env |= {"STUDIOC": "./studioc", "WALK": "./walk", "CALLS": str(calls), "SAY": str(self.root / "say")}
        env |= {"NO": "nothing at all", "DIES": "nothing at all", "LATE": "nothing at all"} | more
        script = ROOT / "tools/book3/episodes-in.sh"
        done = subprocess.run(["bash", str(script), *words], cwd=self.root / here, env=env, text=True, capture_output=True)
        return done.returncode, done.stdout + done.stderr, calls.read_text().splitlines()

    def whole(self, span="2-3", **more):
        return self.play(TITLE, span, "--from", "my chapters", "--before", self.out(), **more)

    def said(self, tool, *lines):
        (self.root / "say" / tool).write_text("".join(line + "\n" for line in lines))

    def refused(self, answer, question):
        code, said, _ = answer
        self.assertEqual(1, code, said)
        self.assertIn(f"NO    {question}", said)
        self.assertIn("**no**", self.page.read_text())
        self.assertNotIn("tonight", said + self.page.read_text())

    ORDER = (
        ("story", "Are the chapters"),
        ("compile", "Does the title compile"),
        ("needs", "Is everything the episodes ask for"),
        ("media", "Do films, walls and rooms fit"),
        ("diff", "Do the saves"),
        ("sim", "Do 10000 seasons"),
        (TITLE, "Does the real screen end"),
    )

    def test_the_whole_evening_is_a_yes_when_every_tool_says_so(self):
        code, said, calls = self.whole()
        self.assertEqual((0, 8), (code, len(calls)), said)
        self.assertIn("tonight", self.page.read_text())

    def test_a_tool_that_says_nothing_has_not_said_yes(self):
        for tool, question in self.ORDER:
            self.said(tool)
            self.refused(self.whole(), question)
            (self.root / "say" / tool).unlink()

    def test_a_tool_that_is_killed_or_ends_badly_has_not_said_yes_whatever_it_said(self):
        for tool, question in self.ORDER:
            word = "walk" if tool == TITLE else tool
            only = f"{TITLE} 2" if tool == TITLE else word
            self.refused(self.whole(DIES=only), question)
            self.refused(self.whole(LATE=only), question)

    def test_what_a_tool_says_counts_also_when_it_ends_well(self):
        for tool, question, line in (
            ("compile", "Does the title compile", "seasons/s1/e2.story:7: error BIND_INVALID No such line"),
            ("needs", "Is everything the episodes ask for", "Episodes 2 to 3 are held back, open lines: 1"),
            ("needs", "Is everything the episodes ask for", "Episodes 2 to 30 are held back, open lines: 1"),
            ("sim", "Do 10000 seasons", f"{TITLE} through s1.e3: 10000 seasons, seed 1\nIn the way: 1"),
            ("sim", "Do 10000 seasons", f"{TITLE} through s1.e2: 10000 seasons, seed 1\nNothing stands in the way"),
            ("sim", "Do 10000 seasons", f"{TITLE} through s1.e3: 200 seasons, seed 1\nNothing stands in the way"),
            (TITLE, "Does the real screen end", f"{TITLE} · cover · 1 of 2 walks ended · 0 findings · 1 open"),
            (TITLE, "Does the real screen end", f"{TITLE} · cover · 1 of 2 walks ended · 9 findings · 10 open"),
        ):
            self.said(tool, *line.split("\n"))
            self.refused(self.whole(), question)
            (self.root / "say" / tool).unlink()
        self.said("compile", "Compiled /somewhere", "seasons/s1/e2.story:7: error BIND_INVALID No such line")
        self.refused(self.whole(), "Does the title compile")

    def test_every_chapter_of_the_range_lies_in_the_folder(self):
        for line in ("No chapter was read.", "Read from the folder: chapter 3.", "Read from the folder: chapters 1, 2.", "Read from the folder: chapters 12, 23, 30."):
            self.said("story", "It can be played tonight.", line)
            code, said, calls = self.whole()
            self.assertEqual((1, 1), (code, len(calls)), line)
            self.assertIn("NO    Are the chapters", said)
        self.said("story", "Read from the folder: chapters 2, 3.")
        self.assertEqual(0, self.whole()[0])
        self.said("story", "Read from the folder: chapter 3. Left aside and not played: 2 files.")
        self.refused(self.whole(), "Are the chapters")
        self.assertEqual(0, self.whole("3-3")[0])

    def test_nobody_who_is_in_an_episode_that_is_out_begins_again(self):
        first, second, new = "s1/e1 SAME ? Save continues", "s1/e2 TEXT ? Save continues", "s1/e10 STRUCTURE ? Episode restarts with carried state"
        packs = ("s1/e01.pack", "s1/e02.pack")
        call = (TITLE, "1-2", "--before", self.out(*packs), "--no-glass")
        for lines in ((first, second.replace("TEXT", "STRUCTURE")), (first,), (first, "s1/e20 SAME ? Save continues"), (first, "s2/e2 SAME ? Save continues")):
            self.said("diff", *lines)
            self.refused(self.play(*call), "Do the saves")
        self.said("diff", first, second, new)
        self.assertEqual(3, self.play(*call)[0])
        self.out("s1/e10.pack")
        self.refused(self.play(*call), "Do the saves")

    def test_what_is_out_now_is_kept_apart_from_what_is_compiled(self):
        kept = self.root / "build/reports/evening/before/title.pack"
        for name in ("folder", "link"):
            now = self.out(folder=f"build/titles/{TITLE}")
            if name == "link":
                (self.root / "link").symlink_to(self.root / now)
            self.assertEqual(3, self.play(TITLE, "1-1", "--no-glass", "--before", "link" if name == "link" else now, ANEW="yes")[0])
            self.assertEqual("of yesterday", kept.read_text(), name)
            self.assertEqual("anew\n", (self.root / now / "title.pack").read_text())
        # Whoever asks again after a mend names the copy, because the title that was out is overwritten by now.
        self.assertEqual(3, self.play(TITLE, "1-1", "--no-glass", "--before", str(kept.parent))[0])
        self.assertEqual("of yesterday", kept.read_text())
        self.assertEqual(2, self.play(TITLE, "1-1", "--no-glass", "--before", "nowhere")[0])
        self.assertEqual("of yesterday", kept.read_text())

    def test_the_page_of_yesterday_does_not_answer_for_tonight(self):
        for more in ({"DIES": "needs"}, {"STUDIOC": ""}):
            self.assertEqual(0, self.whole()[0])
            (self.root / "tools/book3/p.sh").write_text("echo it does not build; exit 1")
            code, said, _ = self.whole(**more)
            self.assertNotEqual(0, code)
            self.assertNotIn("tonight", said + (self.page.read_text() if self.page.exists() else ""))
        self.assertIn("nothing was asked", said)
        self.assertEqual(0, self.whole()[0])
        self.assertEqual(2, self.play(TITLE, "1-1", "--before", "nowhere")[0])
        self.assertFalse(self.page.exists())

    def test_studioc_is_built_when_nobody_names_one(self):
        built = "script/cli/build/install/studioc/bin/studioc"
        (self.root / "tools/book3/p.sh").write_text(f'[ "$1" = :script:cli:installDist ] && mkdir -p "$(dirname {built})" && cp studioc {built}')
        code, said, calls = self.play(TITLE, "1-1", "--no-glass", STUDIOC="")
        self.assertEqual((3, 4), (code, len(calls)), said)

    def test_the_walk_shows_every_episode_of_the_range(self):
        self.said("sim", f"{TITLE} through s1.e10: 10000 seasons, seed 1", "Nothing stands in the way")
        code, said, calls = self.play(TITLE, "008-010")
        self.assertEqual(3, code, said)
        self.assertEqual([f"walk {TITLE} 8", f"walk {TITLE} 9", f"walk {TITLE} 10"], [call for call in calls if call.startswith("walk")])

    def test_the_robots_play_to_the_season_that_was_asked_about(self):
        self.season("s2", 5)
        self.said("sim", f"{TITLE} through s2.e5: 10000 seasons, seed 1", "Nothing stands in the way")
        code, said, calls = self.play(TITLE, "s2.4-5")
        self.assertIn(f"studioc sim {TITLE} --through 8 --runs 10000", calls)
        # The walk takes the first episode with this number, and that one stands in the first season.
        self.assertEqual((3, []), (code, [call for call in calls if call.startswith("walk")]), said)
        self.said("sim", f"{TITLE} through s1.e5: 10000 seasons, seed 1", "Nothing stands in the way")
        self.refused(self.play(TITLE, "s2.4-5"), "Do 10000 seasons")

    def test_it_may_be_called_from_any_folder(self):
        self.out("s1/e01.pack")
        code, said, calls = self.play(TITLE, "1-1", "--from", "../my chapters", "--before", "../old", here="sub")
        self.assertEqual(0, code, said)
        self.assertEqual(f"studioc story intake {self.root}/sub/../my chapters --into {TITLE}", calls[0])
        script = os.path.relpath(ROOT / "tools/book3/episodes-in.sh", self.root / "sub")
        said = subprocess.run(["bash", script], cwd=self.root / "sub", text=True, capture_output=True).stdout
        self.assertIn("episodes-in.sh <title>", said)


if __name__ == "__main__":
    unittest.main()
