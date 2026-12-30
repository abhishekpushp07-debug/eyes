import json
import random
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest

from PIL import Image, ImageChops

ART = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ART))
import pair_check as pair


class PairCheck(unittest.TestCase):
    def setUp(self):
        self.a = Image.frombytes("L", (128, 64), random.Random(72).randbytes(8192)).convert("RGB")
        self.b = self.a.copy()
        self.regions = [
            dict(id="one", shape="rect", coords=[0, 0, .25, .5]),
            dict(id="two", shape="circle", coords=[.75, .25, .12]),
            dict(id="three", shape="polygon", coords=[0, .5, .25, .5, .25, 1, 0, 1]),
            dict(id="four", shape="rect", coords=[.5, .5, .5, .5])
        ]
        for x, y in [(16, 16), (96, 16), (16, 48), (96, 48)]:
            self.b.paste("red", (x-2, y-2, x+2, y+2))

    def test_require_single_frame_and_normalized_grayscale(self):
        with tempfile.TemporaryDirectory() as folder:
            path = Path(folder) / "pair.png"
            # A direct RGBA conversion makes both mid-gray and white look white.
            image = Image.new("I;16", (64, 32))
            image.putdata(([32768] * 32 + [65535] * 32) * 32)
            image.save(path)
            with self.assertRaisesRegex(ValueError, "intake"):
                pair.read_image(path)
            self.a.save(path, save_all=True, append_images=[self.b])
            with self.assertRaisesRegex(ValueError, "single frame"):
                pair.read_image(path)
            self.a.save(path)
            self.assertEqual(pair.read_image(path).tobytes(), self.a.tobytes())

    def test_four_changes(self):
        report, diff = pair.compare(self.a, self.b, self.regions)
        self.assertTrue(report["passed"])
        self.assertEqual(report["outside"]["area"], 0)
        self.assertEqual(diff.histogram()[255], 64)

    def test_fifth_named_in_cli_and_map(self):
        self.b.paste("blue", (40, 30, 43, 33))
        self.b.paste("blue", (50, 30, 52, 34))
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            self.a.save(root / "a.png")
            self.b.save(root / "b.png")
            block = "[[art]]\n" + "".join(
                "[[art.regions]]\n" + "".join(f"{k} = {json.dumps(v)}\n" for k, v in r.items())
                for r in self.regions)
            (root / "block.toml").write_text(block)
            result = subprocess.run([sys.executable, str(ART / "pair_check.py"), "a.png", "b.png", "block.toml"],
                                    cwd=root, capture_output=True, text=True)
            self.assertEqual(result.returncode, 1, result.stderr)
            report = json.loads(result.stdout)
            self.assertFalse(report["passed"])
            self.assertEqual(report["outside"], dict(area=9, box=[40, 30, 43, 33]))
            with Image.open(root / "build/pair-diff.png") as diff:
                self.assertEqual(diff.getpixel((40, 30)), 255)

    def test_missing_third(self):
        self.b.paste(self.a.crop((0, 32, 32, 64)), (0, 32))
        report, _ = pair.compare(self.a, self.b, self.regions)
        self.assertFalse(report["passed"])
        self.assertEqual(report["regions"], dict(one=True, two=True, three=False, four=True))

    def test_drift(self):
        shifted = ImageChops.offset(self.b, 3, -2)
        shapes = [dict(id="inside", shape="rect", coords=[.05, .1, .85, .8])]
        report, _ = pair.compare(self.a, shifted, shapes)
        self.assertEqual(report["offset"], [3, -2])
        self.assertTrue(report["passed"])
        with self.assertRaisesRegex(ValueError, "cropped"):
            pair.compare(self.a, shifted, self.regions)

    def test_texture_and_noise(self):
        a = Image.new("RGB", (32, 32), (128,)*3)
        b = Image.new("RGB", a.size, (133,)*3)
        for x in range(10, 15):
            for y in range(10, 15):
                b.putpixel((x, y), (128 + (-1)**(x+y)*24,)*3)
        self.assertEqual(pair.largest(pair.difference(a, b))["area"], 25)

    def test_duplicate_and_bad_coords(self):
        with self.assertRaisesRegex(ValueError, "repeated"):
            pair.compare(self.a, self.b, self.regions * 2)
        with self.assertRaises(ValueError):
            pair.mask(self.a.size, dict(shape="rect", coords=[0, 0, True, 1]))

    def test_flat_background_cannot_hide_an_edge_change(self):
        a = Image.new("RGB", (64, 64), "gray")
        b = a.copy()
        b.paste("red", (30, 30, 33, 33))
        b.paste("red", (0, 30, 5, 32))
        report, _ = pair.compare(a, b, [dict(id="a", shape="rect", coords=[.25, .25, .5, .5])])
        self.assertFalse(report["passed"])
        self.assertEqual(report["offset"], [0, 0])
        self.assertEqual(report["outside"]["area"], 10)

    def test_tiny_region_is_distinct_from_a_missing_edit(self):
        tiny = dict(id="tiny", shape="rect", coords=[14/128, 14/64, 2/128, 2/64])
        blank = dict(id="blank", shape="rect", coords=[.25, 0, .25, .25])
        report, _ = pair.compare(self.a, self.b, [tiny, blank])
        self.assertFalse(report["passed"])
        self.assertEqual(report["minArea"], 9)
        self.assertEqual(report["details"]["tiny"], dict(
            pixels=4, largest=dict(area=4, box=[14, 14, 16, 16]), reason="region too small"))
        self.assertEqual(report["details"]["blank"]["reason"], "no visible change")
        self.assertIsNone(report["details"]["blank"]["largest"]["box"])

    def test_disconnected_changes_cannot_pool_pixels(self):
        later = self.a.copy()
        later.paste("red", (1, 1, 3, 5))
        later.paste("red", (9, 6, 11, 9))
        report, _ = pair.compare(self.a, later, self.regions[:1])
        self.assertFalse(report["passed"])
        detail = report["details"]["one"]
        self.assertEqual(detail["reason"], "change below threshold")
        self.assertEqual(detail["largest"], dict(area=8, box=[1, 1, 3, 5]))
        later.paste("red", (3, 5, 4, 6))
        report, _ = pair.compare(self.a, later, self.regions[:1])
        self.assertTrue(report["passed"])
        self.assertNotIn("reason", report["details"]["one"])
        self.assertEqual(report["details"]["one"]["largest"], dict(area=9, box=[1, 1, 4, 6]))
