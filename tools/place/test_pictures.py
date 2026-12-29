#!/usr/bin/env python3
"""What the pictures of the store room show, and what they must not. usage: python test_pictures.py"""
import json
import unittest
from pathlib import Path

from PIL import Image

SHIPPED = Path(__file__).resolve().parents[2] / "titles/_fixtures/p68/assets/place"
SIZES = dict(still=(1080, 1440), round=(2880, 800))
FINGER = dict(still=0.13, round=0.13 * 600 / 2880)  # the smallest region, of what the phone shows at once


def shared(a, b):
    """The part of the smaller of two boxes that lies under the other."""
    (ax, ay, aw, ah), (bx, by, bw, bh) = a, b
    wide, high = min(ax + aw, bx + bw) - max(ax, bx), min(ay + ah, by + bh) - max(ay, by)
    return max(wide, 0) * max(high, 0) / min(aw * ah, bw * bh)


class PicturesTest(unittest.TestCase):
    def setUp(self):
        self.place = json.loads((SHIPPED / "storeroom.json").read_text())
        self.shown = {(stand["id"], kind): {region["id"]: region["coords"] for region in picture["regions"]}
                      for stand in self.place["stands"] for kind, picture in stand["pictures"].items()}

    def test_every_stand_has_both_pictures_in_their_size(self):
        for stand in self.place["stands"]:
            for kind, size in SIZES.items():
                with Image.open(SHIPPED / f"{stand['pictures'][kind]['asset']}.webp") as picture:
                    self.assertEqual(size, picture.size, (stand["id"], kind))

    def test_every_spot_and_tape_point_is_in_a_still(self):
        things = self.place["things"]
        wanted = {thing["id"] for thing in things["spots"] + things["tape"]}
        seen = {name for (_, kind), regions in self.shown.items() if kind == "still" for name in regions}
        self.assertEqual(set(), wanted - seen)

    def test_the_shelf_hides_what_stands_behind_it(self):
        self.assertNotIn("ledger", self.shown["a", "still"])
        self.assertNotIn("ledger", self.shown["a", "round"])
        self.assertIn("ledger", self.shown["c", "still"])

    def test_a_finger_finds_every_region(self):
        for (stand, kind), regions in self.shown.items():
            for name, (x, y, wide, high) in regions.items():
                self.assertGreaterEqual(wide, FINGER[kind] - 0.0002, (stand, kind, name))
                self.assertTrue(0 <= x and x + wide <= 1 and 0 <= y and y + high <= 1, (stand, kind, name))

    def test_two_spots_share_less_than_a_third(self):
        spots = [thing["id"] for thing in self.place["things"]["spots"]]
        for picture, regions in self.shown.items():
            found = [name for name in spots if name in regions]
            for k, one in enumerate(found):
                for other in found[k + 1:]:
                    self.assertLess(shared(regions[one], regions[other]), 1 / 3, (picture, one, other))


if __name__ == "__main__":
    unittest.main()
