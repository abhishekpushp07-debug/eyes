"""Measure the light on the finished sheets: python3 -m unittest discover -s tools/assets/paper"""

import copy
from pathlib import Path
import sys
import tomllib
import unittest

import numpy as np

sys.path.insert(0, str(Path(__file__).parent))
import hand
import relief

RECIPE = tomllib.loads((Path(__file__).parent / "p59.toml").read_text("utf-8"))
HANDS, PAD = hand.hands(RECIPE), RECIPE["pressed"][0]
SIZE = (hand.WIDTH, PAD["height"])
FIXTURE = Path(__file__).parents[3] / "titles/_fixtures/p59"


def beside(share: np.ndarray, box: tuple, bare: tuple) -> float:
    """How many times livelier a box is than a place on the same sheet where nothing was ever pressed."""
    return (relief.liveliness(share, box) + relief.UNSEEN) / (relief.liveliness(share, bare) + relief.UNSEEN)


class ReliefTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.files = relief.pressed(PAD, HANDS)
        cls.heights = relief.opened(cls.files["img/e1/pad-heights.webp"])
        words = tomllib.loads(cls.files["img/e1/pad.paper.toml"].decode())["papers"]["pad"]["relief"]["dents"]
        cls.dents = {}
        for dent in words:
            x, y, wide, high = dent["place"].values()
            box = [round(part * side) for part, side in zip((x, y, x + wide, y + high), SIZE * 2)]
            bare = [box[0], SIZE[1] - 20 - (box[3] - box[1]), box[2], SIZE[1] - 20]  # the empty foot of the sheet
            cls.dents[dent["id"]] = (tuple(box), tuple(bare), dent["sides"])

    def test_the_compiler_reads_these_very_words(self):
        for file in ("assets/img/e1/pad.paper.toml", "seasons/s1/e1.bind.toml"):
            self.assertTrue(self.files["img/e1/pad.paper.toml"] in (FIXTURE / file).read_bytes(), file)

    def test_overhead_the_sheet_comes_back_and_the_dents_are_gone(self):
        flat = relief.light(np.full_like(self.heights, 180), SIZE, (0, 0))
        dented = relief.light(self.heights, SIZE, (0, 0))
        self.assertGreaterEqual(flat.min(), 253 / 255)
        self.assertGreaterEqual(dented.min(), 253 / 255)
        for box, bare, _ in self.dents.values():
            self.assertLess(beside(dented.mean(axis=2), box, bare), 1.05)

    def test_named_sides_show_and_the_others_stay_flat(self):
        clean = relief.opened(self.files["img/e1/pad.webp"]).mean(axis=2)
        for side in relief.LAMPS:
            share = relief.opened(self.files[f"img/e1/pad-{side}.webp"]).mean(axis=2) / clean
            for name, (box, bare, sides) in self.dents.items():
                with self.subTest(name, side=side):
                    found = beside(share, box, bare)
                    self.assertGreaterEqual(found, 1.6) if side in sides else self.assertLessEqual(found, 1.2)

    def test_a_still_is_the_page_as_the_shader_lights_it_at_that_stop(self):
        """A sheet that is darker, or lit from beside its stop, would jump as the lamp comes to rest."""
        clean = relief.opened(self.files["img/e1/pad.webp"]).mean(axis=2)
        for side, lamp in relief.LAMPS.items():
            share = relief.opened(self.files[f"img/e1/pad-{side}.webp"]).mean(axis=2) / clean
            apart = relief.blur(share - relief.light(self.heights, SIZE, lamp).mean(axis=2), 4)
            with self.subTest(side):
                self.assertLess(np.abs(apart).mean(), 0.006)

    def test_what_the_finger_finds_the_eye_finds_too(self):
        """On both roads. A touch's slack before that place, 8 dp of a small phone, neither of them finds anything."""
        slack = 8 / (0.4 * 360)  # LampHands: from overhead to the rim in 0.4 of the width
        clean = relief.opened(self.files["img/e1/pad.webp"]).mean(axis=2)
        for side, lamp in relief.LAMPS.items():
            still = relief.opened(self.files[f"img/e1/pad-{side}.webp"]).mean(axis=2) / clean
            for way, seen in ((relief.LOW, True), (relief.LOW - slack, False)):
                shader = relief.light(self.heights, SIZE, tuple(way * place for place in lamp)).mean(axis=2)
                stills = 1 + relief.shows(way) * (still - 1)
                for name, (box, bare, sides) in self.dents.items():
                    for road, share in (("shader", shader), ("stills", stills)):
                        with self.subTest(name, side=side, road=road, way=way):
                            self.assertEqual(beside(share, box, bare) > relief.FLAT, seen and side in sides)

    def test_the_wall_under_the_lamp_is_dark_and_the_far_one_bright(self):
        groove = np.full((512, 512, 3), 180, np.uint8)
        groove[:, 254:259] = 120
        for x in (-1, 1):
            across = relief.light(groove, (1200, 1200), (x, 0)).mean(axis=(0, 2))
            left, right = across[round(254.5 * 1200 / 512)], across[round(258.5 * 1200 / 512)]
            self.assertGreater(right / left if x < 0 else left / right, 1.3)

    def test_a_dent_that_hides_is_refused_by_name(self):
        faint = copy.deepcopy(PAD)
        faint["dent"][1]["change"]["weight"] = 0.4
        with self.assertRaisesRegex(ValueError, "dent 'time', left"):
            relief.pressed(faint, HANDS)

    def test_a_dent_that_only_the_lowest_lamp_shows_is_refused_too(self):
        """A finger finds a dent from where a lamp begins to be low. There too the eye has to see it."""
        faint = copy.deepcopy(PAD)
        faint["dent"][1]["change"]["weight"] = 1.3
        with self.assertRaisesRegex(ValueError, "dent 'time', right, edge of low"):
            relief.pressed(faint, HANDS)

    def test_a_dent_for_one_side_shows_from_that_side_alone(self):
        single = copy.deepcopy(PAD)
        single["dent"][0]["sides"] = ["left"]
        # The tool refuses a side that is named and hides, or shows and is not named.
        self.assertEqual(self.files.keys(), relief.pressed(single, HANDS).keys())

    def test_what_stands_around_a_faint_dent_does_not_count_for_it(self):
        for name, left, top in (("a strong dent", 230, 650), ("the written line", 190, 250)):
            faint = copy.deepcopy(PAD)
            faint["dent"][1].update(left=left, top=top, sides=list(relief.LAMPS))
            faint["dent"][1]["change"]["weight"] = 0.4
            with self.subTest(name), self.assertRaisesRegex(ValueError, "dent 'time', left"):
                relief.pressed(faint, HANDS)

    def test_a_dent_that_shows_where_nothing_was_said_is_refused(self):
        grey = np.repeat(self.heights[..., :1], 3, axis=2)  # a scan knows no sides
        box, bare, _ = self.dents["time"]
        found = beside(relief.light(grey, SIZE, (0, -1)).mean(axis=2), box, bare)
        with self.assertRaisesRegex(ValueError, "not named"):
            relief.judge("'time', top", found, False)

    def test_a_dent_is_judged_by_the_numbers_of_its_brief(self):
        """1.6 times bare paper where it is named, 1.2 where it is not. A little less, and the player tilts the lamp for nothing."""
        relief.judge("'time', left, still", 1.6, True)
        relief.judge("'time', top, still", 1.2, False)
        for found, named in ((1.59, True), (1.21, False)):
            with self.subTest(found), self.assertRaisesRegex(ValueError, "dent 'time'"):
                relief.judge("'time'", found, named)

    def test_the_line_written_on_the_sheet_is_pressed_into_it(self):
        """Ink on a smooth sheet looks printed. Under a low lamp the pen's own line stands out from every side."""
        empty = {**PAD, "lines": []}
        bare = relief.opened(relief.pressed(empty, HANDS)["img/e1/pad-heights.webp"])
        line = (110, 186, 838, 253)  # "Please ask at the counter." in the recipe
        for side, lamp in relief.LAMPS.items():
            written, blank = (relief.light(sheet, SIZE, lamp).mean(axis=2) for sheet in (self.heights, bare))
            with self.subTest(side):
                self.assertGreater(relief.play(written, line, blank), 1.5)

    def test_a_height_picture_keeps_every_bit(self):
        """Loss that no eye sees in a photo is a blotch under a low lamp."""
        self.assertTrue(np.array_equal(self.heights, relief.opened(relief.exact(self.heights))))

    def test_a_height_picture_over_its_limit_is_refused_by_name(self):
        """The pad three times as long, by its own road. No half of a sheet is ever handed on."""
        with self.assertRaisesRegex(ValueError, "the height picture needs [0-9]+ of 60000 bytes"):
            relief.pressed({**PAD, "height": 4000}, HANDS)

    def test_the_files_stay_small(self):
        self.assertEqual(relief.MAP, self.heights.shape[1])
        self.assertLessEqual(len(self.files["img/e1/pad-heights.webp"]), 60_000)
        for side in relief.LAMPS:
            self.assertLessEqual(len(self.files[f"img/e1/pad-{side}.webp"]), relief.STILL_BYTES)


if __name__ == "__main__":
    unittest.main()
