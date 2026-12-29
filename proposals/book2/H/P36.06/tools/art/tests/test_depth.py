import unittest
from pathlib import Path
from tempfile import TemporaryDirectory

from PIL import Image, PngImagePlugin

from depth import export


class DepthTest(unittest.TestCase):
    def setUp(self):
        tmp = TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        base = Path(tmp.name)
        self.photo, self.plane, self.out = base / "image.png", base / "plane.png", base / "out"
        self.gradient = Image.frombytes("L", (256, 64), bytes(range(256)) * 64)
        meta = PngImagePlugin.PngInfo()
        meta.add_text("note", "exclude")
        self.gradient.convert("RGB").save(self.photo, pnginfo=meta)
        self.gradient.save(self.plane, pnginfo=meta)

    def test_near_white_range_and_bundle(self):
        export(self.photo, self.plane, self.out)
        with Image.open(self.out / "depth.png") as result:
            self.assertEqual((result.size, result.mode, result.format), ((128, 32), "L", "PNG"))
            low, high = result.getextrema()
            self.assertGreaterEqual(high - low, 0.6 * 255)
            self.assertGreater(result.getpixel((120, 10)), result.getpixel((7, 10)))
            self.assertNotIn("note", result.info)
        page = (self.out / "preview.html").read_text()
        self.assertEqual(2, page.count("data:image/png;base64,iVBOR"))
        self.assertNotIn("@MAP@", page)
        self.assertNotIn("@PHOTO@", page)
        with self.assertRaises(FileExistsError):
            export(self.photo, self.plane, self.out)

    def test_blur_preserves_planes(self):
        self.gradient.point(lambda n: 255 if n >= 128 else 0).save(self.plane)
        export(self.photo, self.plane, self.out)
        with Image.open(self.out / "depth.png") as result:
            self.assertEqual((0, 255), result.getextrema())
            self.assertTrue(0 < result.getpixel((63, 8)) < result.getpixel((64, 8)) < 255)

    def test_reject_before_writing(self):
        for size, mode in [((256, 64), "RGB"), ((128, 32), "L"), ((255, 64), "L")]:
            Image.new(mode, size).save(self.plane)
            if size[0] == 255:
                Image.new("RGB", size).save(self.photo)
            with self.assertRaises(ValueError):
                export(self.photo, self.plane, self.out)
            self.assertFalse(self.out.exists())
