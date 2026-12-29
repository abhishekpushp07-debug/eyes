#!/usr/bin/env python3
"""The bake is steady, uses its atlas and leaves one mesh a level. usage: python test_bake.py"""
import json
import struct
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

import bpy  # noqa: F401  bake needs it loaded first
import numpy as np
from PIL import Image

import bake

HERE, SIDE = Path(__file__).parent, 512


def run(*words):
    done = subprocess.run([sys.executable, *map(str, words)], capture_output=True, text=True)
    return done.returncode, done.stdout + done.stderr


class BakeTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.scratch = tempfile.TemporaryDirectory()
        cls.addClassCleanup(cls.scratch.cleanup)
        cls.folder = Path(cls.scratch.name)
        cls.room = cls.folder / "room.blend"
        assert run(HERE / "house.py", cls.room)[0] == 0
        cls.first, cls.second = (run(HERE / "bake.py", cls.room, cls.folder / name, SIDE) for name in "ab")

    def test_two_bakes_are_the_same_picture(self):
        a, b = (np.asarray(Image.open(self.folder / name / "atlas.png"), int) for name in "ab")
        self.assertEqual((SIDE, SIDE, 3), a.shape)
        self.assertLess(np.abs(a - b).mean() / 255, 0.01)
        self.assertGreater(a.std(), 20, "a flat picture would be equal too")

    def test_most_of_the_atlas_is_used(self):
        self.assertEqual(0, self.first[0], self.first[1][-2000:])
        self.assertGreater(int(self.first[1].rsplit("px, ")[1].split("%")[0]), 60)

    def test_a_level_is_one_unlit_mesh_that_keeps_its_names(self):
        data = (self.folder / "a" / "raw.glb").read_bytes()
        model = json.loads(data[20:20 + struct.unpack_from("<I", data, 12)[0]])
        names = {node["name"]: node for node in model["nodes"]}
        self.assertEqual({"level.ground", "spot.box", "stand.a", "tape.box-a", "tape.box-b"}, set(names))
        self.assertEqual([1.05, 1.6, -0.4], [round(v, 3) for v in names["stand.a"]["translation"]])
        self.assertEqual(1, len(model["meshes"]))
        self.assertIn("mesh", names["level.ground"])
        self.assertNotIn("children", names["level.ground"], "packing would take the mesh out of the named node")
        (material,), (part,) = model["materials"], model["meshes"][0]["primitives"]
        self.assertIn("KHR_materials_unlit", material["extensions"])
        self.assertFalse(material.get("doubleSided"), "a wall must be nothing from behind")
        self.assertEqual({"POSITION", "TEXCOORD_0"}, set(part["attributes"]))

    def test_grey_paint_has_one_hue_and_colours_stay(self):
        grey, green = (np.tile(np.float32(paint), (1, 4, 1)) for paint in ((0.6, 0.58, 0.52), (0.27, 0.35, 0.24)))
        lit = np.uint8([[(190, 186, 174), (181, 180, 170), (90, 88, 80), (250, 190, 120)]])  # the last under a lamp
        calm = bake.quieted(lit, grey).astype(int)
        for red, middle, blue in calm[0, :3]:
            self.assertTrue(abs(red - middle - 8) <= 1 and abs(middle - blue - 16) <= 1, calm)
        self.assertLessEqual(np.abs(calm.mean(axis=2) - lit.mean(axis=2)).max(), 1, "light must stay as bright")
        self.assertEqual(lit[0, 3].tolist(), calm[0, 3].tolist())
        self.assertEqual(lit.tolist(), bake.quieted(lit, green).tolist())

    def test_a_room_that_breaks_a_rule_is_not_baked(self):
        code, said = run("-c", f"import bpy; bpy.ops.wm.open_mainfile(filepath={str(self.room)!r});"
                               "bpy.data.objects['thing.box'].name = 'Cube';"
                               f"bpy.ops.wm.save_as_mainfile(filepath={str(self.folder / 'bad.blend')!r})")
        self.assertEqual(0, code, said[-500:])
        code, said = run(HERE / "bake.py", self.folder / "bad.blend", self.folder / "c", SIDE)
        self.assertNotEqual(0, code)
        self.assertIn("rule 1: 'Cube'", said)


if __name__ == "__main__":
    unittest.main()
