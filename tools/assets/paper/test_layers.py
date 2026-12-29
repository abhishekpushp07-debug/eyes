"""Hold the finished layers over their sheet: python3 -m unittest discover -s tools/assets/paper"""

from pathlib import Path
import sys
import tomllib
import unittest

import numpy as np

sys.path.insert(0, str(Path(__file__).parent))
import hand
import layers
import relief

RECIPE = tomllib.loads((Path(__file__).parent / "p59.toml").read_text("utf-8"))
SLIP = RECIPE["held"][0]
FIXTURE = Path(__file__).parents[3] / "titles/_fixtures/p59"


class LayersTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.files = layers.held(SLIP, hand.hands(RECIPE))
        cls.page = 0.75 * relief.opened(cls.files["img/e1/slip.webp"]) / 255  # with the lamp behind it the sheet is darker
        cls.words = tomllib.loads(cls.files["img/e1/slip.paper.toml"].decode())["papers"]["slip"]["layers"]["layers"]

    def over(self, layer):
        """The page with the layer at full strength, as the phone lays it on."""
        cover = relief.opened(self.files[f"img/e1/{layer['picture']}.webp"]) / 255
        self.assertEqual(self.page.shape, cover.shape)
        if layer["kind"] in layers.THROUGH:
            return 1 - (1 - self.page) * (1 - cover)
        return self.page * cover

    def test_a_layer_shows_in_its_place_and_nowhere_else(self):
        for layer in self.words:
            with self.subTest(layer["id"]):
                change = np.abs(self.over(layer) - self.page).mean(axis=2)
                x, y, wide, high = layer["place"].values()
                rows, columns = change.shape
                place = np.zeros_like(change, bool)
                place[round(y * rows) : round((y + high) * rows), round(x * columns) : round((x + wide) * columns)] = True
                self.assertGreater(change[place].max(), 0.1)
                self.assertLess(change[~place].max(), 0.04)

    def test_what_lets_light_through_gets_lighter_and_ink_darker(self):
        for layer in self.words:
            change = (self.over(layer) - self.page).mean()
            self.assertGreater(change if layer["kind"] in layers.THROUGH else -change, 0, layer["id"])

    def test_no_place_lies_on_another(self):
        for one in self.words:
            for other in self.words:
                if one is not other:
                    a, b = list(one["place"].values()), list(other["place"].values())
                    apart = a[0] + a[2] <= b[0] or b[0] + b[2] <= a[0] or a[1] + a[3] <= b[1] or b[1] + b[3] <= a[1]
                    self.assertTrue(apart, (one["id"], other["id"]))

    def test_the_compiler_reads_these_very_words(self):
        words = self.files["img/e1/slip.paper.toml"].decode()
        self.assertEqual(words, (FIXTURE / "assets/img/e1/slip.paper.toml").read_text("utf-8"))
        bindings = (FIXTURE / "seasons/s1/e1.bind.toml").read_text("utf-8")
        for layer in words.split("\n\n")[1:3]:  # The story lays the wheel and the note on its day list.
            self.assertIn(layer.strip().replace("papers.slip.", "papers.day-list."), bindings)

    def test_the_files_stay_small(self):
        for name, data in self.files.items():
            self.assertLessEqual(len(data), 90_000 if name.endswith("slip.webp") else 30_000, name)


if __name__ == "__main__":
    unittest.main()
