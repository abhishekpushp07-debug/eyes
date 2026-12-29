#!/usr/bin/env python3
"""The house style keeps its word. usage: python test_house.py"""
import math
import unittest

import bpy
from mathutils import Vector

import house
import rules
from shapes import box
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
        faces, side = rules.sheet_of(bpy.data.objects["wall.south"])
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
        self.assertEqual([], rules.faults())
        objects = bpy.data.objects
        objects["thing.box"].name = "Cube"
        objects["wall.east"].parent = None
        objects["wall.west"].scale.x = 2
        objects["spot.box"]["reach"] = 0
        objects["tape.box-a"].name = "tape.box"
        objects["stand.a"].name = "stand.a.001"
        objects["wall.south"].data.flip_normals()
        objects["floor.ground"].data.materials[0] = bpy.data.materials.new("mud")
        found = " / ".join(rules.faults())
        for rule in ("rule 1: 'Cube' is no kind", "rule 1: 'a.001' is no name", "rule 1: 'box' names two",
                     "rule 2: wall.east", "rule 3: apply the scale of wall.west", "rule 4: wall.south",
                     "rule 5: spot.box", "rule 6: floor.ground"):
            self.assertIn(rule, found)

    def test_an_opening_must_fit_into_its_wall_beside_the_others(self):
        room, long = bpy.data.objects["level.ground"], ((0, 0), (400, 0))
        for wrong in (house.door("far", 380, 90), house.door("near", -50, 90), house.door("tall", 60, 90, 400),
                      house.window("low", 60, 90, -5, 120), house.gap("none", 60, 0)):
            with self.assertRaisesRegex(ValueError, f"rule 4: {wrong.kind}.{wrong.id} .*wall.new, 400 by 250 cm"):
                house.wall(room, "new", *long, wrong)
        with self.assertRaisesRegex(ValueError, "rule 4: door.a and window.b overlap"):
            house.wall(room, "new", *long, house.door("a", 60, 90), house.window("b", 140, 90, 95, 205))
        self.assertNotIn("wall.new", bpy.data.objects)
        house.wall(room, "new", *long, house.door("a", 0, 90, 250), house.window("b", 90, 310, 95, 205))
        self.assertEqual([], rules.faults())

    def test_what_is_missing_or_lies_wrong_in_a_scene_made_by_hand_is_said_in_a_sentence(self):
        objects, room = bpy.data.objects, bpy.data.objects["level.ground"]
        objects.remove(objects["north"])
        del room["height"]
        objects["thing.box"].data.materials.clear()
        objects["door.entry"].location.x += 3
        second = objects["window.yard"].copy()
        second.name = "window.twin"
        bpy.context.scene.collection.objects.link(second)
        house.put("wall", "flat", box((0, 0, 0), (90, 90, 0), "wall")[-1:], room)
        for name in ("wall.air", "thing.air"):
            empty = objects.new(name, None)
            empty.parent = room
            bpy.context.scene.collection.objects.link(empty)
        found = " / ".join(rules.faults())
        for rule in ("rule 1: a place needs its north", "rule 1: wall.air has no shape",
                     "rule 1: thing.air has no shape", "rule 3: level.ground needs a height",
                     "rule 4: wall.flat must stand", "rule 4: door.entry does not fit",
                     "rule 4: window.twin and window.yard overlap", "rule 6: thing.box has no tint"):
            self.assertIn(rule, found)
        objects.remove(objects["floor.ground"])
        self.assertIn("rule 4: wall.south must stand", " / ".join(rules.faults()))

    def test_origins_and_facings_are_the_asked_ones(self):
        room = bpy.data.objects["level.ground"]
        house.spot(room, "lid", (100, 200, 90), 40, (150, 120, 0), 250)
        bpy.context.view_layer.update()
        where = dict((part, bpy.data.objects[part].matrix_world) for part in ("stand.a", "spot.lid", "tape.box-a"))
        for part, at in {"stand.a": (105, 40, 160), "spot.lid": (100, 200, 90), "tape.box-a": (280, 200, 50)}.items():
            self.assertEqual(at, tuple(round(c * 100, 2) for c in where[part].translation), part)
        ahead = lambda degrees: Vector((math.sin(math.radians(degrees)), math.cos(math.radians(degrees)), 0))
        self.assertLess((where["stand.a"].col[1].to_3d() - ahead(30)).length, 1e-5)
        tip = max((where["stand.a"] @ v.co for v in bpy.data.objects["stand.a"].data.vertices),
                  key=lambda p: (p.xy - Vector((1.05, 0.4))).length)
        self.assertLess((tip.xy - Vector((1.05, 0.4)) - ahead(30).xy * 0.34).length, 1e-4)
        sides = [f.normal for f in bpy.data.objects["spot.lid"].data.polygons if f.area > 0.015]
        self.assertEqual(2, len(sides))
        self.assertGreater(max(n.xy.normalized().dot(ahead(250).xy) for n in sides), 0.999)

    def test_two_runs_give_equal_vertices(self):
        first = picture()
        house.template()
        self.assertEqual(first, picture())


if __name__ == "__main__":
    unittest.main()
