import json
import hashlib
import subprocess
import sys
import tempfile
import tomllib
import unittest
from pathlib import Path

from PIL import Image, ImageCms, PngImagePlugin

SCRIPT = Path(__file__).resolve().parents[1] / "intake.py"


class IntakeTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.original = self.root / "source.png"
        self.target = self.root / "assets/img/e2/sample.webp"
        self.sidecar = self.root / "provenance/img/e2/sample.asset.toml"
        self.args = [sys.executable, str(SCRIPT), str(self.root), str(self.original), "--episode", "2",
                     "--as", "sample", "--source", "illustrated", "--by", 'x "α"', "--date", "2026-01-01"]

    def invoke(self, *extra):
        return json.loads(subprocess.check_output(self.args + ["--licence", "internal", *extra]))

    def test_resize_orient_strip_and_repeat(self):
        meta = PngImagePlugin.PngInfo()
        meta.add_text("location", "marker")
        exif = Image.Exif()
        exif[274] = 6
        profile = ImageCms.ImageCmsProfile(ImageCms.createProfile("sRGB")).tobytes()
        Image.new("RGB", (4000, 500), "red").save(self.original, pnginfo=meta, exif=exif, icc_profile=profile)
        facts = self.invoke()
        data = self.target.read_bytes()
        self.assertEqual(facts["size"], len(data))
        self.assertEqual(facts["sha256"], hashlib.sha256(data).hexdigest())
        self.assertEqual(facts["path"], "assets/img/e2/sample.webp")
        self.assertGreater(facts["nextStepBytes"], 0)
        self.assertLessEqual(len(data), 450_000)
        with Image.open(self.target) as result:
            self.assertEqual(result.format, "WEBP")
            self.assertEqual(result.size, (256, 2048))
        index = 12
        while index < len(data):
            self.assertIn(data[index:index + 4], (b"VP8 ", b"VP8L", b"VP8X", b"ALPH"))
            length = int.from_bytes(data[index + 4:index + 8], "little")
            index += 8 + length + length % 2
        self.assertEqual(index, len(data))
        proof = self.sidecar.read_bytes()
        fields = tomllib.loads(proof.decode())
        self.assertEqual(fields["maker"], 'x "α"')
        self.assertEqual(fields["date"], "2026-01-01")
        self.assertEqual(fields["input_sha256"], hashlib.sha256(self.original.read_bytes()).hexdigest())
        self.assertEqual(fields["output_sha256"], hashlib.sha256(data).hexdigest())
        self.invoke()
        self.assertEqual(self.target.read_bytes(), data)
        self.assertEqual(self.sidecar.read_bytes(), proof)

    def test_refuse_incomplete_or_invalid_intake_before_writing(self):
        Image.new("L", (1, 1)).save(self.original)
        for extra in ([], ["--licence", " "], ["--licence", "ok", "--by", " "],
                      ["--licence", "ok", "--source", "generated"], ["--licence", "ok", "--as", "../bad"]):
            self.assertNotEqual(subprocess.run(self.args + extra, capture_output=True).returncode, 0)
        self.assertFalse(self.target.exists())
        self.assertFalse(self.sidecar.exists())

    def test_alpha_and_generation_record(self):
        Image.new("RGBA", (40, 20), (10, 10, 10, 128)).save(self.original)
        self.invoke("--source", "generated", "--tool", "local", "--model", "sample")
        with Image.open(self.target) as result:
            self.assertEqual(result.getpixel((0, 0))[3], 128)
        self.assertEqual(tomllib.loads(self.sidecar.read_text())["model"], "sample")
