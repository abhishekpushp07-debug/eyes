#!/usr/bin/env python3
"""The checker says no, once for each way to be wrong. usage: python test_check.py"""
import json
import shutil
import struct
import tempfile
import unittest
from pathlib import Path

from PIL import Image

import check_place

SHIPPED = Path(__file__).resolve().parents[2] / "titles/_fixtures/p68/assets/place"
NAME = "storeroom"


class CheckTest(unittest.TestCase):
    def setUp(self):
        scratch = tempfile.TemporaryDirectory()
        self.addCleanup(scratch.cleanup)
        self.folder = Path(scratch.name) / "place"
        shutil.copytree(SHIPPED, self.folder)
        self.glb, self.json = (self.folder / f"{NAME}.{kind}" for kind in ("glb", "json"))

    def model(self, change):
        model, binary = check_place.opened(self.glb)
        change(model)
        text = json.dumps(model).encode()
        text += b" " * (-len(text) % 4)
        head = struct.pack("<4s4I", b"glTF", 2, 28 + len(text) + len(binary), len(text), 0x4E4F534A)
        self.glb.write_bytes(head + text + struct.pack("<II", len(binary), 0x004E4942) + binary)

    def place(self, change):
        place = json.loads(self.json.read_text())
        change(place)
        self.json.write_text(json.dumps(place))

    def refused(self, *words):
        """Exactly one sentence, and it has these words."""
        found = check_place.problems(self.folder, NAME)
        self.assertEqual(1, len(found), found)
        for word in words:
            self.assertIn(word, found[0])

    def test_the_store_room_passes_in_all_three_tiers(self):
        self.assertEqual([], check_place.problems(self.folder, NAME))
        self.assertLess(sum(file.stat().st_size for file in SHIPPED.iterdir()), 3_000_000)

    def test_too_many_triangles(self):
        def change(model):
            model["accessors"][model["meshes"][0]["primitives"][0]["indices"]]["count"] = 180_003
        self.model(change)
        self.refused("FULL", "60000 triangles", "Simplify")

    def test_too_many_draws(self):
        self.model(lambda model: model["meshes"][0].update(primitives=model["meshes"][0]["primitives"] * 40))
        found = check_place.problems(self.folder, NAME)
        self.assertTrue(any("41 of 40 draws" in text for text in found), found)

    def test_an_atlas_that_is_too_wide(self):
        data = self.glb.read_bytes()
        at = data.index(check_place.KTX) + 20
        self.glb.write_bytes(data[:at] + struct.pack("<I", 2052) + data[at + 4:])
        self.refused("2052 of 2048 pixels", "smaller atlas")

    def test_more_materials_and_textures_than_a_phone_holds(self):
        self.model(lambda model: model.update(materials=model["materials"] * 5))
        self.refused("5 of 4 materials", "Bake them")
        shutil.copy(SHIPPED / self.glb.name, self.glb)
        self.model(lambda model: model.update(images=model["images"] * 2))
        count, memory = check_place.problems(self.folder, NAME)
        self.assertIn("2 of 1 textures", count)
        self.assertIn("of 24000000 bytes of textures in memory", memory)

    def test_a_texture_the_app_cannot_read(self):
        self.model(lambda model: model["images"][0].update(mimeType="image/webp"))
        self.refused("without KTX2")

    def test_an_extension_the_app_does_not_read(self):
        self.model(lambda model: model["extensionsUsed"].append("KHR_draco_mesh_compression"))
        self.refused("KHR_draco_mesh_compression", "Export without it")

    def test_a_name_the_plan_does_not_know(self):
        self.model(lambda model: model["nodes"].append(dict(name="spot.nobody")))
        self.refused("unknown name 'spot.nobody'")

    def test_a_name_the_model_does_not_have(self):
        self.model(lambda model: next(n for n in model["nodes"] if n.get("name") == "spot.lamp").pop("name"))
        found = check_place.problems(self.folder, NAME)
        self.assertTrue(any("has no 'spot.lamp'" in text for text in found), found)

    def test_a_region_that_no_finger_can_use(self):
        """Each time one region of a picture is wrong: its name, its width on the phone, and where it lies."""
        for kind, change, words in (("still", dict(id="nobody"), "unknown name 'nobody'"),
                                    ("still", dict(wide=0.12), "too small for a finger"),
                                    ("round", dict(wide=0.02), "too small for a finger"),
                                    ("still", dict(left=0.95), "outside the picture"),
                                    ("still", dict(top=-0.01), "outside the picture")):
            def add(place):
                left, top, wide, high = 0.5, 0.5, 0.2, 0.2
                coords = [change.get("left", left), change.get("top", top), change.get("wide", wide), high]
                region = dict(id=change.get("id", "a"), shape="rect", coords=coords, altLabel=None)
                place["stands"][1]["pictures"][kind]["regions"].append(region)
            shutil.copy(SHIPPED / self.json.name, self.json)
            self.place(add)
            with self.subTest(kind=kind, change=change):
                self.refused(kind.upper(), words)

    def test_a_picture_of_another_size(self):
        Image.new("RGB", (1440, 1080)).save(self.folder / f"{NAME}-a.webp")
        self.refused("STILL", "1440 by 1080, not 1080 by 1440")

    def test_a_thing_that_no_picture_shows(self):
        for kind, name in (("still", "ledger"), ("round", "crate-c")):
            def change(place):
                for stand in place["stands"]:
                    picture = stand["pictures"][kind]
                    picture["regions"] = [region for region in picture["regions"] if region["id"] != name]
            shutil.copy(SHIPPED / self.json.name, self.json)
            self.place(change)
            self.refused(kind.upper(), f"no {kind} shows '{name}'")

    def test_two_spots_on_top_of_each_other(self):
        def change(place):
            still = {region["id"]: region for region in place["stands"][1]["pictures"]["still"]["regions"]}
            still["lamp"]["coords"] = still["crate"]["coords"]
        self.place(change)
        self.refused("'crate' and 'lamp' on top of each other", "Move a marker")

    def test_too_many_bytes(self):
        """The model alone would pass. The pictures travel with it."""
        self.glb.write_bytes(self.glb.read_bytes().ljust(2_900_000, b"\0"))
        self.refused("All tiers", "of 3000000 bytes")

    def test_a_picture_that_is_too_heavy(self):
        still = self.folder / f"{NAME}-a.webp"
        still.write_bytes(still.read_bytes().ljust(150_001, b"\0"))
        self.refused("STILL", "150001 of 150000 bytes")

    def test_a_stand_without_its_picture(self):
        (self.folder / f"{NAME}-b-round.webp").unlink()
        self.refused("ROUND", "stand b has no round")


if __name__ == "__main__":
    unittest.main()
