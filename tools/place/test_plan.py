#!/usr/bin/env python3
"""The plan says what the room's script says, to the centimetre. usage: python test_plan.py"""
import math
import sys
import unittest
from pathlib import Path

import bpy

import house
import plan

sys.path.insert(0, str(Path(__file__).parent / "rooms"))
import storeroom  # noqa: E402


def xy(points):
    return [(p["x"], p["y"]) for p in points]


class PlanTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        storeroom.build()
        cls.place = plan.place("storeroom")
        cls.ground, cls.loft = cls.place["floors"]

    def test_floors_and_walls_have_the_sizes_of_the_script(self):
        wide, deep = storeroom.ROOM
        self.assertEqual(dict(width=wide, depth=deep, north=0, base=0, height=250), self.ground["frame"])
        above = dict(base=storeroom.LOFT_BASE, height=200)
        self.assertEqual(self.ground["frame"] | above, self.loft["frame"])
        walls = {w["id"]: xy((w["from"], w["to"])) for f in self.place["floors"] for w in f["walls"]}
        self.assertEqual([(0, 0), (wide, 0)], walls["south"])
        self.assertEqual([(wide, deep), (0, deep)], walls["north"])
        self.assertEqual([(260, deep), (260, 0)], walls["loft-west"])
        self.assertEqual(8, len(walls))
        self.assertEqual([(260, 0), (wide, 0), (wide, deep), (260, deep)], xy(self.loft["areas"][0]["corners"]))

    def test_openings_are_the_holes_in_the_walls(self):
        found = {o["id"]: (w["id"], o["kind"], o["start"], o["width"])
                 for f in self.place["floors"] for w in f["walls"] for o in w["openings"]}
        self.assertEqual(dict(entry=("south", "door", 270, 90), yard=("north", "window", 290, 100),
                              gable=("loft-east", "window", 118, 60)), found)

    def test_things_are_seen_from_above(self):
        marks = {m["id"]: xy(m["outline"]) for f in self.place["floors"] for m in f["marks"]}
        (x, y), (w, d, _) = storeroom.CRATE_AT, storeroom.CRATE
        self.assertEqual({(x, y), (x + w, y), (x + w, y + d), (x, y + d)}, set(marks["crate"]))
        self.assertEqual(4, len(marks["chair"]))
        self.assertGreater(len(marks["lamp"]), 8)

    def test_the_tape_reads_what_the_script_built(self):
        points = {t["id"]: t["at"] for t in self.place["things"]["tape"]}
        base = {f["id"]: f["frame"]["base"] for f in self.place["floors"]}
        solid = lambda p: (p["at"]["x"], p["at"]["y"], p["up"] + base[p["floor"]])
        read = lambda a, b: round(math.dist(solid(points[a]), solid(points[b])))
        width, depth = storeroom.HATCH[1]
        self.assertEqual((width, depth), (read("hatch-a", "hatch-b"), read("hatch-b", "hatch-c")))
        self.assertEqual(storeroom.CRATE[1:], (read("crate-a", "crate-b"), read("crate-b", "crate-c")))
        deep, wide, _ = storeroom.CRATE
        self.assertEqual((wide, deep), (read("square-a", "square-b"), read("square-b", "square-c")))
        self.assertEqual(100, read("window-a", "window-b"))

    def test_stands_and_spots_keep_order_place_and_direction(self):
        stands = [(s["id"], s["eye"]["floor"], *xy([s["eye"]["at"]]), s["eye"]["up"], s["facing"])
                  for s in self.place["stands"]]
        self.assertEqual([("a", "ground", (315, 35), 160, 318), ("b", "ground", (45, 60), 160, 77),
                          ("c", "ground", (352, 336), 160, 262), ("d", "loft", (300, 45), 150, 27)], stands)
        self.assertEqual(["square", "crate", "ledger", "lamp", "ladder", "hatch", "trunk"],
                         [s["id"] for s in self.place["things"]["spots"]])

    def test_a_turned_arrow_turns_north(self):
        house.template()
        bpy.data.objects.remove(bpy.data.objects["north"])
        house.north(bpy.data.objects["level.ground"], (-20, -20, 0), 40)
        self.assertEqual(40, plan.place("small")["floors"][0]["frame"]["north"])
        storeroom.build()


if __name__ == "__main__":
    unittest.main()
