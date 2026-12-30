"""Measure the finished pictures: python3 -m unittest discover -s tools/assets/paper"""

import io
from pathlib import Path
import subprocess
import sys
import tempfile
import tomllib
import unittest

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).parent))
import hand

RECIPE = tomllib.loads((Path(__file__).parent / "p59.toml").read_text("utf-8"))
HANDS = hand.hands(RECIPE)
FIXTURE = Path(__file__).parents[3] / "titles/_fixtures/p59"


def measured_slant(picture: np.ndarray, record: dict, size: float) -> float:
    """Stand the letters up line by line: at the right angle the ink falls into the sharpest columns."""
    dark, angles = np.clip(200 - picture, 0, None), np.arange(-30, 30.5, 0.5)
    score = np.zeros(len(angles))
    for row in range(len(record["lines"])):
        line = record["top"] + row * record["pitch"]
        band = dark[max(0, round(line - 2.4 * size)) : round(line + 1.2 * size)]
        rows, columns = np.nonzero(band)
        for index, angle in enumerate(angles):
            moved = columns - np.round((len(band) - rows) * np.tan(np.radians(angle))).astype(int) + 400
            score[index] += (np.diff(np.bincount(moved, band[rows, columns], band.shape[1] + 800)) ** 2).sum()
    return float(angles[score.argmax()])


class HandTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.notes = [(record, *hand.note(record, HANDS)) for record in RECIPE["note"]]

    def pages(self):
        for record, picture, words in self.notes:
            grey = np.asarray(Image.open(io.BytesIO(picture)).convert("L"), float)
            yield record, picture, grey, tomllib.loads(words)["papers"][Path(record["file"]).stem]["features"]

    def test_the_picture_leans_as_the_numbers_say(self):
        for record, _, grey, _ in self.pages():
            numbers = HANDS[record["hand"]]
            with self.subTest(record["file"]):
                self.assertAlmostEqual(numbers.slant, measured_slant(grey, record, numbers.size), delta=3)

    def test_every_place_holds_ink_and_lies_on_the_sheet(self):
        for record, _, grey, features in self.pages():
            self.assertEqual(["tail", "cross-stroke", "dot", "lean"], [feature["id"] for feature in features])
            for feature in features:
                self.assertGreaterEqual(len(feature["places"]), 3)
                for place in feature["places"]:
                    left, top, wide, high = place.values()
                    x, y = left * grey.shape[1], top * grey.shape[0]
                    cut = grey[int(y) : int(y + high * grey.shape[0]), int(x) : int(x + wide * grey.shape[1])]
                    with self.subTest(record["file"], trait=feature["id"], place=place):
                        self.assertLessEqual(max(left + wide, top + high), 1)
                        self.assertGreater((cut < 150).mean(), 0.02)

    def test_the_compiler_reads_these_very_words(self):
        for record, _, words in self.notes:
            for file in (Path("assets", record["file"]).with_suffix(".paper.toml"), "seasons/s1/e1.bind.toml"):
                self.assertTrue(words in (FIXTURE / file).read_text("utf-8"), f"{record['file']}: {file}")

    def test_two_runs_are_equal_and_small(self):
        for record, picture, words in self.notes:
            self.assertEqual((picture, words), hand.note(record, HANDS))
            self.assertLessEqual(len(picture), hand.MOST_BYTES)
            self.assertEqual(hand.WIDTH, Image.open(io.BytesIO(picture)).width)

    def test_the_traits_tell_the_hands_apart_and_see_through_the_disguise(self):
        first, second, disguised = ({f["id"]: f["value"] for f in features} for _, _, _, features in self.pages())
        self.assertEqual(set(), {key for key in first if first[key] == second[key]})
        self.assertEqual({"lean"}, {key for key in first if first[key] != disguised[key]})

    def test_a_letter_nobody_drew_is_named(self):
        with self.assertRaisesRegex(ValueError, "'7'"):
            hand.write(HANDS["second"], ["at 7"], 0, 0, 100, 1, (hand.WIDTH, 900))

    def test_a_line_that_runs_off_the_sheet_is_refused_with_its_name_and_the_millimetres(self):
        text = (Path(__file__).parent / "p59.toml").read_text("utf-8")
        line = "Try the big tray by the gate"
        self.assertEqual(1, text.count(line))
        with tempfile.TemporaryDirectory() as folder:
            for more, named in ((" and the tray by the old gate", r"line 5 .Try the big tray .* [0-9.]+ mm .*right"), ("", None)):
                recipe = Path(folder) / "recipe.toml"
                recipe.write_text(text.replace(line, line + more), "utf-8")
                run = [sys.executable, hand.__file__, str(recipe), folder]
                done = subprocess.run(run, capture_output=True, text=True, check=False)
                with self.subTest(more):
                    self.assertEqual(0 if named is None else 1, done.returncode, done.stderr)
                    if named:
                        self.assertRegex(done.stderr, named)

    def test_every_edge_of_the_sheet_counts(self):
        size = (hand.WIDTH, 900)
        for place, edge in (((-60, 200), "left"), ((1150, 200), "right"), ((100, 10), "top"), ((100, 895), "bottom")):
            with self.subTest(edge), self.assertRaisesRegex(ValueError, f"line 1 'try it' .* mm .*{edge}"):
                hand.write(HANDS["first"], ["try it"], *place, 100, 1, size)
        self.assertTrue(hand.write(HANDS["first"], ["", "try it"], 100, 200, 100, 1, size)[0])


if __name__ == "__main__":
    unittest.main()
