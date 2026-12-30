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

    def test_sidecar_keys_cannot_become_pack_asset_ids(self):
        Image.new("L", (1, 1)).save(self.original)
        for key in ("source", "maker", "licence", "date", "tool", "model",
                    "input_sha256", "output_sha256", "lock_sha256"):
            with self.subTest(key=key):
                result = subprocess.run(self.args + ["--licence", "ok", "--as", key], capture_output=True)
                self.assertEqual(result.returncode, 2)
                self.assertIn(b"reserved", result.stderr)
        self.assertFalse((self.root / "assets").exists())
        self.assertFalse((self.root / "provenance").exists())
        self.assertEqual(self.invoke("--as", "model-2")["path"], "assets/img/e2/model-2.webp")

    def test_16_bit_grayscale_preserves_midtones(self):
        image = Image.new("I;16", (96, 32))
        image.putdata(([0] * 32 + [32768] * 32 + [65535] * 32) * 32)
        image.save(self.original)
        facts = self.invoke()
        with Image.open(self.target) as encoded:
            for x, expected in enumerate((0, 128, 255)):
                for channel in encoded.convert("RGB").getpixel((32 * x + 16, 16)):
                    self.assertAlmostEqual(channel, expected, delta=2)
        self.assertEqual(facts, self.invoke())

    def test_16_bit_key_or_profile_never_silently_clips(self):
        image = Image.new("I;16", (2, 1))
        image.putdata([0, 32768])
        profile = ImageCms.ImageCmsProfile(ImageCms.createProfile("sRGB")).tobytes()
        for options, reason in ((dict(transparency=32768), b"keyed"),
                                (dict(icc_profile=profile), b"profiled"),
                                (dict(transparency=32768, icc_profile=profile), b"keyed")):
            image.save(self.original, **options)
            result = subprocess.run(self.args + ["--licence", "ok"], capture_output=True)
            self.assertEqual(result.returncode, 2)
            self.assertIn(reason, result.stderr)
            self.assertFalse(self.target.exists())
            self.assertFalse(self.sidecar.exists())

    def test_alpha_and_generation_record(self):
        Image.new("RGBA", (40, 20), (10, 10, 10, 128)).save(self.original)
        self.invoke("--source", "generated", "--tool", "local", "--model", "sample")
        with Image.open(self.target) as result:
            self.assertEqual(result.getpixel((0, 0))[3], 128)
        self.assertEqual(tomllib.loads(self.sidecar.read_text())["model"], "sample")

    def test_verified_wheel_bound_to_sidecar(self):
        Image.new("RGB", (8, 8)).save(self.original)
        self.invoke()
        pins = SCRIPT.parents[3] / "P36.23/tools/art/tools.lock"
        proof = tomllib.loads(self.sidecar.read_text())
        self.assertEqual(proof["lock_sha256"], hashlib.sha256(pins.read_bytes()).hexdigest())

    def test_encoder_mismatch_before_writing(self):
        Image.new("RGB", (8, 8)).save(self.original)
        for path in ("P36.02/tools/art/intake.py", "P36.23/tools/art/lock.py", "P36.23/tools/art/tools.lock"):
            copy = self.root / path
            copy.parent.mkdir(parents=True, exist_ok=True)
            data = (SCRIPT.parents[3] / path).read_bytes()
            copy.write_bytes(data.replace(b"1.6.0", b"1.6.1") if path.endswith(".lock") else data)
        self.args[1] = str(self.root / "P36.02/tools/art/intake.py")
        result = subprocess.run(self.args + ["--licence", "internal"], capture_output=True)
        self.assertNotEqual(result.returncode, 0)
        self.assertIn(b"encoder differs", result.stderr)
        self.assertFalse(self.sidecar.exists())
        self.assertFalse(self.target.exists())

    def test_failed_image_replace_restores_previous_credit_or_absence(self):
        import os
        import runpy
        from unittest.mock import patch

        Image.new("RGB", (8, 8), "blue").save(self.original)
        original_replace = os.replace

        def replace(source, destination):
            if destination == self.target:
                raise OSError("image busy")
            original_replace(source, destination)

        for existing in (False, True):
            if existing:
                self.invoke()
            previous = {p: p.read_bytes() if p.exists() else None for p in (self.target, self.sidecar)}
            args = self.args[1:] + ["--licence", "revised"]
            with patch.object(sys, "argv", args), patch.object(os, "replace", replace), patch("sys.stderr"):
                with self.assertRaises(SystemExit) as stopped:
                    runpy.run_path(str(SCRIPT), run_name="__main__")
            self.assertEqual(stopped.exception.code, 2)
            for path, expected in previous.items():
                self.assertEqual(path.read_bytes() if path.exists() else None, expected)
            self.invoke("--licence", "revised")
            self.assertEqual(tomllib.loads(self.sidecar.read_text())["licence"], "revised")
