import re
import unittest
from pathlib import Path

PAGE = (Path(__file__).resolve().parents[1] / "docs/book2/authoring.md").read_text(encoding="utf-8")
TEXT = " ".join(PAGE.split())


class AuthoringTest(unittest.TestCase):
    def test_five_examples_against_work_orders(self):
        examples = re.findall(r"`(studioc [^`\n]+)`", PAGE)
        expected = [
            "studioc watch sample",
            "studioc play sample 1",
            "studioc pace sample 1",
            "studioc check sample",
            "studioc diff --since r1",
        ]
        self.assertCountEqual(expected, examples)
        for example in examples:
            row, = [line for line in PAGE.splitlines() if "`" + example + "`" in line]
            self.assertIn("?", row.split("|")[3])

    def test_setup_and_feedback(self):
        self.assertEqual(["1", "2", "3"], re.findall(r"^(\d+)\. ", PAGE, re.MULTILINE))
        for phrase in ("Java runtime", "studio command", "USB cable", "Android Debug Bridge",
                       "terminal player", "storyboard", "pictures in order", "phone follows each successful save"):
            self.assertIn(phrase, TEXT)

    def test_limits_and_availability(self):
        for phrase in ("This draft cannot run them", "last working version", "season break",
                       "never change your script", "never write a line for you", "never ship the game"):
            self.assertIn(phrase, TEXT)


if __name__ == "__main__":
    unittest.main()
