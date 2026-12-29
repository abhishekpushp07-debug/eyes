#!/usr/bin/env python3
"""The three facts of the test room are true in its geometry. usage: python test_storeroom.py"""
import math
import os
import subprocess
import sys
import tempfile
import time
import unittest
from pathlib import Path

import bpy
from mathutils import Vector

import rules
from sight import sight

ROOMS = Path(__file__).parent / "rooms"
sys.path.insert(0, str(ROOMS))
import storeroom  # noqa: E402

DOWN = Vector((0, 0, -1))


def corners(name):
    """Lowest and highest corner of a part, in centimetres of the plan."""
    part = bpy.data.objects[name]
    points = [part.matrix_world @ v.co * 100 for v in part.data.vertices]
    return [[round(end(p[k] for p in points)) for k in range(3)] for end in (min, max)]


def size(name):
    low, high = corners(name)
    return [b - a for a, b in zip(low, high)]


def point(name):
    return tuple(round(c * 100) for c in bpy.data.objects[name].matrix_world.translation)


def between(first, second):
    return round(math.dist(point(f"tape.{first}"), point(f"tape.{second}")))


class StoreroomTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        begun = time.monotonic()
        storeroom.build()
        cls.seconds = time.monotonic() - begun
        cls.look = staticmethod(sight())

    def test_it_is_quick_whole_and_keeps_the_rules(self):
        self.assertLess(self.seconds, 10)
        self.assertEqual([], rules.faults())
        self.assertGreaterEqual(len(rules.parts("spot")), 6)
        self.assertEqual(4, len(rules.parts("stand")))
        self.assertGreaterEqual(len(rules.parts("tape")), 8)
        self.assertEqual(2, len(rules.parts("level")))

    def test_it_starts_the_way_its_own_line_says(self):
        with tempfile.TemporaryDirectory() as folder:
            alone = {name: value for name, value in os.environ.items() if name != "PYTHONPATH"}
            room = Path(folder, "room.blend")
            command = [sys.executable, ROOMS / "storeroom.py", room]
            run = subprocess.run(command, env=alone, capture_output=True, text=True)
            self.assertEqual((0, True), (run.returncode, room.exists()), run.stderr)

    def test_the_loft_lies_over_half_the_room_and_light_comes_from_two_sides(self):
        self.assertEqual([[0, 0], [520, 380]], [c[:2] for c in corners("ceiling.ground")])
        self.assertEqual([[260, 0], [520, 380]], [c[:2] for c in corners("ceiling.loft")])
        self.assertEqual([[130, 380, 95], [230, 384, 205]], corners("window.yard"))
        self.assertEqual([[520, 118, 340], [524, 178, 410]], corners("window.gable"))

    def test_nobody_inside_sees_through_the_room(self):
        for stand in rules.parts("stand"):
            eye = stand.matrix_world.translation
            for turn in range(0, 360, 3):
                for up in range(-87, 90, 6):
                    a, b = math.radians(turn), math.radians(up)
                    way = Vector((math.sin(a) * math.cos(b), math.cos(a) * math.cos(b), math.sin(b)))
                    self.assertIsNotNone(self.look(eye, way)[0], (stand.name, turn, up))

    def test_touch_the_clean_square_is_as_large_as_the_crate_and_nothing_stands_on_it(self):
        self.assertEqual(sorted(size("thing.crate")[:2]), sorted(size("thing.square")[:2]))
        (x, y, _), (right, top, _) = corners("thing.square")
        for spot in ("square", "crate", "ledger"):
            low, high = corners(f"thing.{spot}")
            self.assertTrue(all(a <= c <= b for a, c, b in zip(low, point(f"spot.{spot}"), high)), spot)
        for u in range(x + 2, right, 4):
            for v in range(y + 2, top, 4):
                self.assertEqual("thing.square", self.look(Vector((u / 100, v / 100, 2.4)), DOWN)[0], (u, v))

    def test_stand_only_one_stand_sees_behind_the_shelf(self):
        hidden = [o.matrix_world @ v.co for o in map(bpy.data.objects.get, ("thing.ledger", "spot.ledger"))
                  for v in o.data.vertices]
        seeing = {}
        for stand in rules.parts("stand"):
            eye = stand.matrix_world.translation
            met = [self.look(eye, (point - eye).normalized())[0] for point in hidden]
            seeing[rules.id_of(stand)] = sum(name in ("thing.ledger", "spot.ledger") for name in met)
        self.assertEqual(["c"], [name for name, count in seeing.items() if count])

    def test_measure_the_tape_holds_at_the_corners_of_the_thing_it_measures(self):
        (left, low, foot), (right, back, top) = corners("thing.crate")
        self.assertEqual([(left, back, top), (left, low, top), (left, low, foot)],
                         [point(f"tape.crate-{n}") for n in "abc"])
        (left, low, _), (right, back, _) = corners("thing.square")
        self.assertEqual([(left, low, 0), (right, low, 0), (right, back, 0)],
                         [point(f"tape.square-{n}") for n in "abc"])
        (left, low, _), (right, back, top) = corners("thing.hatch")
        rim = 7
        self.assertEqual([(right - rim, low + rim, top), (left + rim, low + rim, top), (left + rim, back - rim, top)],
                         [point(f"tape.hatch-{n}") for n in "abc"])
        (left, face, low), (right, _, _) = corners("window.yard")
        self.assertEqual([(left, face, low), (right, face, low)], [point(f"tape.window-{n}") for n in "ab"])

    def test_measure_the_crate_passes_the_door_and_not_the_hatch(self):
        self.assertEqual([80, 100, 75], size("thing.crate"))
        self.assertEqual((100, 75), (between("crate-a", "crate-b"), between("crate-b", "crate-c")))
        self.assertEqual((60, 70), (between("hatch-a", "hatch-b"), between("hatch-b", "hatch-c")))
        self.assertEqual((100, 80), (between("square-a", "square-b"), between("square-b", "square-c")))
        # Its narrowest side is wider than the narrow side of the hole, so no way of turning it helps.
        self.assertGreater(min(size("thing.crate")), 60)
        self.assertLess(sorted(size("thing.crate"))[1], size("door.entry")[0])
        for x, y, free in ((401, 251, True), (459, 319, True), (399, 285, False), (461, 285, False), (430, 321, False)):
            met = self.look(Vector((x / 100, y / 100, 4)), DOWN)[0]
            self.assertEqual(free, met not in ("thing.hatch", "floor.loft"), (x, y, met))
        for x, y in ((402, 252), (458, 252), (402, 318), (458, 318)):
            met = self.look(Vector((x / 100, y / 100, 1)), Vector((0, 0, 1)))[0]
            self.assertIn(met, ("ceiling.loft", "thing.ladder"), (x, y))


if __name__ == "__main__":
    unittest.main()
