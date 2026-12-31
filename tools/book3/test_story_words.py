"""No word of a story in the studio's own code."""
import contextlib
import importlib.util
import io
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path
from unittest import mock

TOOL = Path(__file__).resolve().with_name("story-words.py")
spec = importlib.util.spec_from_file_location("story_words", TOOL)
story_words = importlib.util.module_from_spec(spec)
spec.loader.exec_module(story_words)

CAST = """
[[contacts]]
id = "wren"
name = "Dr. Odile Marrow"
aliases = ["Odd Sound"]
[[threads]]
title = "Night Shift"
"""
SCRIPT = """# HOW: phone
You are at the Tin Harbour. · rain
+ P01 | Brass whistle | It was in the drawer.
Odile: nothing here counts, not even Quarrel
"""


class StoryWords(unittest.TestCase):
    def setUp(self):
        place = tempfile.TemporaryDirectory()
        self.addCleanup(place.cleanup)
        self.root = Path(place.name)
        subprocess.run(["git", "init", "-q"], cwd=self.root, check=True)
        self.write("config/genericity/allow.txt", "sound # audio\nharbour #\n")
        self.title("lamp")

    def write(self, path, text):
        file = self.root / path
        file.parent.mkdir(parents=True, exist_ok=True)
        file.write_text(text, "utf-8")

    def title(self, name, cast=CAST, script=SCRIPT):
        self.write(f"titles/{name}/title.toml", "")
        self.write(f"titles/{name}/cast.toml", cast)
        self.write(f"titles/{name}/seasons/s1/e1.story", script)

    def found(self):
        return [row.split(" belongs")[0] for row in story_words.findings(self.root)]

    def test_clean_code_passes(self):
        self.write("engine/Vm.kt", "val sound = quarrel(night, shift, tin, whistle)")
        self.assertEqual([], self.found())

    def test_a_person_a_place_and_a_pin_are_found_in_every_language(self):
        self.write("ui/Card.kt", "\nval marrow = 1 // Odile Marrow")
        self.write("tools/x.py", "WHERE = 'a tin   harbour'")
        self.write("app/res/strings.xml", "<string>Brass Whistle</string>")
        self.assertEqual(
            ["app/res/strings.xml:1: 'brass whistle'", "tools/x.py:1: 'tin harbour'", "ui/Card.kt:2: 'marrow'", "ui/Card.kt:2: 'odile'", "ui/Card.kt:2: 'marrow'"],
            self.found(),
        )

    def test_a_name_inside_a_longer_name_is_found(self):
        self.write("ui/Card.kt", "fun marrowCard() = BRASS_WHISTLE + tomorrow + marrows")
        self.assertEqual(["ui/Card.kt:1: 'marrow'", "ui/Card.kt:1: 'brass whistle'"], self.found())

    def test_a_name_in_hindi_and_one_with_an_accent_are_whole_words(self):
        cast = '[[contacts]]\nname = "Al"\naliases = ["\u092e\u093e\u092f\u093e", "\u0930\u093f\u092f\u093e"]\n[[contacts]]\nname = "Zoe\u0308 Bye"\n'
        self.title("other", cast=cast, script="+ P02 | \u0932\u093e\u0932 \u091a\u093e\u092c\u0940 | Red.\n")
        self.write("app/res/hi.xml", "<string>\u092e\u093e\u092f\u093e</string>\n\u0932\u093e\u0932 \u091a\u093e\u092c\u0940\n\u092e\u093e\u092f\u093e\u0935\u0940 \u0932\u093e\u0932\nZo\u00eb Bye")
        self.assertEqual(
            ["app/res/hi.xml:1: '\u092e\u093e\u092f\u093e'", "app/res/hi.xml:2: '\u0932\u093e\u0932 \u091a\u093e\u092c\u0940'", "app/res/hi.xml:4: 'zo\u00eb bye'"],
            self.found(),
        )

    def test_an_alias_is_found_and_only_a_reason_lets_a_word_through(self):
        self.write("ui/Card.kt", "val a = \"Odd Sound\"\nval b = \"Lantern\"\nval c = sound")
        self.title("other", cast='[[contacts]]\nname = "Al Lantern"\n')
        self.assertEqual(["ui/Card.kt:1: 'odd sound'", "ui/Card.kt:2: 'lantern'"], self.found())
        self.write("config/genericity/allow.txt", "sound # audio\nlantern #\n")
        self.assertEqual(["ui/Card.kt:1: 'odd sound'", "ui/Card.kt:2: 'lantern'"], self.found())
        self.write("config/genericity/allow.txt", "sound # audio\nlantern # a lamp of the panel\n")
        self.assertEqual(["ui/Card.kt:1: 'odd sound'"], self.found())

    def test_chapters_are_read_under_both_names(self):
        self.write("titles/lamp/seasons/s1/e2.txt", "+ P02 | Copper kettle | It is cold.\n")
        self.write("ui/Card.kt", "copperKettle")
        self.assertEqual(["ui/Card.kt:1: 'copper kettle'"], self.found())

    def test_a_later_season_is_read_too(self):
        self.write("titles/lamp/seasons/s2/e9.story", "+ P09 | Copper kettle | It is cold.\n")
        self.write("ui/Card.kt", "copperKettle")
        self.assertEqual(["ui/Card.kt:1: 'copper kettle'"], self.found())

    def test_of_two_names_that_begin_the_same_the_whole_one_is_told(self):
        self.write("titles/lamp/seasons/s1/e2.story", "+ P02 | Brass | A lump.\n")
        self.write("ui/Card.kt", "brassWhistle + brass")
        self.assertEqual(["ui/Card.kt:1: 'brass whistle'", "ui/Card.kt:1: 'brass'"], self.found())

    def test_every_kind_of_file_the_studio_writes_code_in_is_read(self):
        kinds = "kt kts java py sh xml toml json properties html css js tsv agsl glsl pro".split()
        for kind in kinds:
            self.write(f"ui/a.{kind}", "Marrow")
        self.write("ui/a.png", "Marrow")
        self.assertEqual(sorted(f"ui/a.{kind}:1: 'marrow'" for kind in kinds), sorted(self.found()))

    def test_a_title_added_now_is_covered_and_a_template_is_none(self):
        self.write("ui/Card.kt", "val a = \"Pelham\" // Brine")
        self.title("_template", cast='[[contacts]]\nname = "Al Brine"\n')
        self.assertEqual([], self.found())
        self.title("other", cast='[[contacts]]\nname = "Al Pelham"\n')
        self.assertEqual(["ui/Card.kt:1: 'pelham'"], self.found())

    def test_stories_papers_and_golden_files_may_name_them(self):
        for path in ("docs/a.toml", "titles/other/x.json", "sim/src/test/A.kt", "script/model/src/test/golden/a.json", "script/cli/src/test/fixtures/a.tsv"):
            self.write(path, "Odile Marrow")
        self.assertEqual([], self.found())
        self.write("script/cli/src/test/A.kt", "Odile Marrow")
        self.assertEqual(["script/cli/src/test/A.kt:1: 'odile'", "script/cli/src/test/A.kt:1: 'marrow'"], self.found())

    def test_no_line_of_the_story_is_printed_and_the_answer_is_red(self):
        self.write("ui/Card.kt", "val marrow = 1")
        out = io.StringIO()
        with mock.patch.object(sys, "argv", ["story-words.py", str(self.root)]), contextlib.redirect_stdout(out):
            self.assertEqual(1, story_words.main())
        self.assertEqual("ui/Card.kt:1: 'marrow' belongs to titles/lamp\n", out.getvalue())


if __name__ == "__main__":
    unittest.main()
