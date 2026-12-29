#!/usr/bin/env python3
"""The house style keeps its word. usage: python test_house.py"""
import math
import unittest

import bpy
from mathutils import Vector

import house
from sight import sight


def picture():
    """Every vertex and tint of the scene."""
    return {o.name: ([tuple(v.co) for v in o.data.vertices], [f.material_index for f in o.data.polygons])
            for o in bpy.context.scene.objects if o.type == "MESH"}


class HouseTest(unittest.TestCase):
    def setUp(self):
        house.template()

    def wall_at(self, name, along, up):
        """Is there wall for somebody who looks at it from inside the room? North runs from right to left."""
        place = Vector((4 - along / 100 if name == "north" else along / 100, 1.5, up / 100))
        return bpy.data.objects[f"wall.{name}"].ray_cast(place, (0, 1 if name == "north" else -1, 0))[0]

    def test_openings_stand_at_the_asked_centimetres(self):
        for wall, start, width, sill, top in (("south", 60, 90, 0, 205), ("north", 140, 120, 95, 205)):
            inside, high = start + 9, top - 1
            edges = [(start, high, 1, 0), (start + width, high, -1, 0), (inside, top, 0, -1)]
            for along, up, right, over in edges + ([(inside, sill, 0, 1)] if sill else []):
                for step, there in ((0.1, False), (-0.1, True)):
                    place = along + right * step, up + over * step
                    self.assertEqual(there, self.wall_at(wall, *place), (wall, *place))

    def test_a_wall_is_nothing_from_behind(self):
        faces, side = house.sheet_of(bpy.data.objects["wall.south"])
        self.assertEqual((0, 1, 0), tuple(round(c) for c in side))
        self.assertTrue(all(f.normal.dot(side) > 0.999 for f in faces))

    def test_nobody_inside_sees_through_the_room(self):
        look, eye = sight(), Vector((1.05, 0.4, 1.6))
        for turn in range(0, 360, 2):
            for up in range(-88, 90, 4):
                a, b = math.radians(turn), math.radians(up)
                way = Vector((math.sin(a) * math.cos(b), math.cos(a) * math.cos(b), math.sin(b)))
                self.assertIsNotNone(look(eye, way)[0], (turn, up))

    def test_a_wrong_name_is_refused_with_its_rule(self):
        room = bpy.data.objects["level.ground"]
        for id in ("Crate 1", "crate_1", "crate-", "", "kiste.001", "bücher"):
            with self.assertRaisesRegex(ValueError, "rule 1: .*small letters"):
                house.thing(room, id, [])
        with self.assertRaisesRegex(ValueError, "rule 1: 'chair' is no kind"):
            house.put("chair", "red", [])
        with self.assertRaisesRegex(ValueError, "rule 1: 'thing.box' is there already"):
            house.thing(room, "box", [])

    def test_a_scene_made_by_hand_is_told_every_rule_it_breaks(self):
        self.assertEqual([], house.faults())
        objects = bpy.data.objects
        objects["thing.box"].name = "Cube"
        objects["wall.east"].parent = None
        objects["wall.west"].scale.x = 2
        objects["spot.box"]["reach"] = 0
        objects["tape.box-a"].name = "tape.box"
        objects["stand.a"].name = "stand.a.001"
        objects["wall.south"].data.flip_normals()
        objects["floor.ground"].data.materials[0] = bpy.data.materials.new("mud")
        found = " / ".join(house.faults())
        for rule in ("rule 1: 'Cube' is no kind", "rule 1: 'a.001' is no name", "rule 1: 'box' names two",
                     "rule 2: wall.east", "rule 3: apply the scale of wall.west", "rule 4: wall.south",
                     "rule 5: spot.box", "rule 6: floor.ground"):
            self.assertIn(rule, found)

    def test_two_runs_give_equal_vertices(self):
        first = picture()
        house.template()
        self.assertEqual(first, picture())


if __name__ == "__main__":
    unittest.main()
