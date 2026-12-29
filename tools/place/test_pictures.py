#!/usr/bin/env python3
"""What the pictures of the store room show, and what they must not. usage: python test_pictures.py"""
import json
import sys
import unittest
from pathlib import Path

import bpy
import numpy as np
from mathutils import Vector
from PIL import Image

import pictures
from sight import sight

sys.path.insert(0, str(Path(__file__).parent / "rooms"))
import storeroom  # noqa: E402

SHIPPED = Path(__file__).resolve().parents[2] / "titles/_fixtures/p68/assets/place"
BLUE, YELLOW = (45, 120, 245), (245, 205, 25)  # as they come out of the bake
LEAST = dict(still=60, round=12)  # pixels of that colour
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

    def test_every_spot_and_tape_point_is_in_a_still_and_in_a_round(self):
        things = self.place["things"]
        wanted = {thing["id"] for thing in things["spots"] + things["tape"]}
        for sort in SIZES:
            seen = {name for (_, kind), regions in self.shown.items() if kind == sort for name in regions}
            self.assertEqual(set(), wanted - seen, sort)

    def test_the_shelf_hides_what_stands_behind_it(self):
        self.assertNotIn("ledger", self.shown["a", "still"])
        self.assertNotIn("ledger", self.shown["a", "round"])
        self.assertIn("ledger", self.shown["c", "still"])

    def test_a_finger_finds_every_region(self):
        for (stand, kind), regions in self.shown.items():
            for name, (x, y, wide, high) in regions.items():
                self.assertGreaterEqual(wide, FINGER[kind] - 0.0002, (stand, kind, name))
                self.assertTrue(0 <= x and x + wide <= 1 and 0 <= y and y + high <= 1, (stand, kind, name))

    def test_the_pixels_agree_with_the_regions(self):
        """Every blue cross and every yellow plate lies inside the region of its name."""
        things = self.place["things"]
        colours = {thing["id"]: YELLOW for thing in things["spots"]} | {thing["id"]: BLUE for thing in things["tape"]}
        for (stand, kind), regions in self.shown.items():
            with Image.open(SHIPPED / f"storeroom-{stand}{'-round' * (kind == 'round')}.webp") as picture:
                pixels = np.asarray(picture.convert("RGB")).astype(int)
            for name in set(colours) & set(regions):
                x, y, wide, high = regions[name]
                (left, right), (top, bottom) = ((round(a * n), round((a + b) * n))
                                                for a, b, n in zip((x, y), (wide, high), SIZES[kind]))
                found = np.abs(pixels[top:bottom, left:right] - colours[name]).max(axis=2) < 60
                self.assertGreater(found.sum(), LEAST[kind], (stand, kind, name))

    def test_a_spot_is_touched_where_it_is(self):
        """If the point of a spot is in the picture and nothing stands before it, its region holds that point."""
        storeroom.build()
        look, point, held = sight(), lambda name: bpy.data.objects[name].matrix_world.translation, 0
        for stand in self.place["stands"]:
            eye = point(f"stand.{stand['id']}")
            for kind in SIZES:
                regions = self.shown[stand["id"], kind]
                for spot in (thing["id"] for thing in self.place["things"]["spots"] if thing["id"] in regions):
                    way = point(f"spot.{spot}") - eye
                    at = pictures.place_of(kind, stand["facing"], way)
                    part, met = look(eye, way.normalized())
                    own = part in (f"thing.{spot}", f"spot.{spot}")
                    if at and (own or (met - eye).length > way.length):
                        held += 1
                        inside = [a <= c <= a + b for a, b, c in zip(regions[spot][:2], regions[spot][2:], at)]
                        with self.subTest(stand=stand["id"], kind=kind, spot=spot, at=at):
                            self.assertEqual([True, True], inside, regions[spot])
        self.assertGreater(held, 12)

    def test_a_point_behind_another_thing_is_not_offered(self):
        """Three spots in a row, four metres ahead: one behind a foreign thing, one behind its own, one in the open."""
        bpy.ops.wm.read_factory_settings(use_empty=True)
        for name, x, y, half in (("thing.screen", -1, 2, 0.3), ("thing.own", 0, 2, 0.3), ("wall", 0, 6, 9)):
            mesh = bpy.data.meshes.new(name)
            mesh.from_pydata([(x - half, y, 0), (x + half, y, 0), (x + half, y, 3), (x - half, y, 3)], [], [range(4)])
            bpy.context.collection.objects.link(bpy.data.objects.new(name, mesh))
        spots = {"hidden": Vector((-2, 4, 1.5)), "own": Vector((0, 4, 1.5)), "open": Vector((2, 4, 1.5))}
        for kind in SIZES:
            found = pictures.points(sight(), Vector((0, 0, 1.5)), kind, 0, spots)
            self.assertEqual({"own", "open"}, set(found), kind)

    def test_the_way_to_a_place_leads_back_to_it(self):
        for kind in SIZES:
            for at in ((0.1, 0.2), (0.5, 1 / 3), (0.93, 0.97)):
                back = pictures.place_of(kind, 262, pictures.ways(kind, 262)(*at) * 3)
                self.assertLess(max(abs(a - b) for a, b in zip(at, back)), 1e-5, (kind, at))
        self.assertIsNone(pictures.place_of("still", 0, Vector((0, -1, 0))))

    def test_two_spots_share_less_than_a_third(self):
        spots = [thing["id"] for thing in self.place["things"]["spots"]]
        for picture, regions in self.shown.items():
            found = [name for name in spots if name in regions]
            for k, one in enumerate(found):
                for other in found[k + 1:]:
                    self.assertLess(shared(regions[one], regions[other]), 1 / 3, (picture, one, other))


if __name__ == "__main__":
    unittest.main()
