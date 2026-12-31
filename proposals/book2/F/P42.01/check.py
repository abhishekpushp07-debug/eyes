"""Run python3 check.py from any directory. Check the isolated decision and example table."""
from pathlib import Path
import unittest

docs = Path(__file__).parent / "docs"
adr = " ".join((docs / "decisions/ADR-0013-languages.md").read_text().split())
rules = (docs / "book2/languages.md").read_text()
rows = [line.split("|")[1:3] for line in rules.splitlines() if line.startswith("|")][2:]


class LanguageDecision(unittest.TestCase):
    def test_decision(self):
        for rule in ("original words and structure", "every visible field a key",
                     "keys and stable IDs", "same picture", "performed language",
                     "captions as subtitles", "wrong branch", "detach a saved reference",
                     "../book2/languages.md", "`hi-Latn`", "`hi`", "`en`"):
            self.assertIn(rule, adr)

    def test_examples(self):
        self.assertEqual(len(rows), 4)
        for (given, result), expected in zip(rows, ("Suggest `hi-Latn`", "Keep `en`",
                                                   "Restore the link", "both K rows the source tag")):
            self.assertIn(expected, result, given)


if __name__ == "__main__":
    unittest.main()
