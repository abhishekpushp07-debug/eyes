import hashlib
import importlib.util
import json
import random
import struct
import subprocess
import sys
import tempfile
import unittest
import wave
from pathlib import Path

SCRIPT = Path(__file__).resolve().parents[1] / "intake.py"


spec = importlib.util.spec_from_file_location("audio_intake", SCRIPT)
intake_module = importlib.util.module_from_spec(spec)
spec.loader.exec_module(intake_module)


class Intake(unittest.TestCase):
    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.root = Path(directory.name)
        self.wav = self.root / "take.wav"

    def noise(self, level, duration=1):
        # Seeded moving average, then difference at 24 kHz to remove DC.
        rng = random.Random(9)
        n = int(24000 * duration)
        signal = [rng.uniform(-1, 1) for _ in range(n + 16)]
        frames = bytearray(2400 * 4)
        for i in range(n):
            v = int(level * (sum(signal[i:i+8]) - sum(signal[i+8:i+16])) / 16)
            frames.extend(struct.pack("<hh", v, v // 2))
        with wave.open(str(self.wav), "wb") as out:
            out.setparams((2, 2, 24000, 0, "NONE", ""))
            out.writeframes(frames + bytes(2400 * 4))

    def intake(self, asset, kind="voice", by=True, ok=True, fit=None, author="fixture"):
        cmd = [sys.executable, str(SCRIPT), str(self.root), str(self.wav), "--as", asset,
               "--kind", kind, "--source", "generated", "--licence", "test"]
        if fit is not None:
            cmd.extend(["--fit", fit])
        result = subprocess.run(cmd + (["--by", author] if by else []), capture_output=True)
        self.assertEqual(result.returncode, 0 if ok else 2, result.stderr)
        if not ok:
            self.assertFalse((self.root / asset).exists())
            return
        folder = self.root / asset
        data = json.loads((folder / "sidecar.json").read_text())
        media = (folder / f"{asset}.ogg").read_bytes()
        self.assertEqual(data["input_sha256"], hashlib.sha256(self.wav.read_bytes()).hexdigest())
        self.assertEqual(data["output_sha256"], hashlib.sha256(media).hexdigest())
        self.assertEqual([data[k] for k in ("source", "performer", "licence")], ["generated", "fixture", "test"])
        self.assertIn(b"vorbis" if kind == "cue" else b"OpusHead", media[:64])
        decoded = subprocess.run(["ffmpeg", "-v", "error", "-f", "ogg", "-i", "pipe:0",
                                  "-f", "s16le", "pipe:1"], input=media, capture_output=True, check=True).stdout
        self.assertAlmostEqual(float(data["seconds"]), len(decoded) / 96000, places=8)
        return media, data

    def test_three_levels_and_repeat(self):
        for level in (1200, 8000, 30000):
            self.noise(level)
            pair = self.intake(f"a{level}")
            data = pair[1]
            self.assertAlmostEqual(float(data["seconds"]), 1.04, delta=0.005)
            self.assertAlmostEqual(float(data["lufs"]), -19, delta=0.5)
            self.assertLess(float(data["peak"]), -2)
        self.assertEqual(pair, self.intake("again"))

    def test_other_buses(self):
        self.noise(18000)
        for kind, target in (("bed", -29), ("tension", -32)):
            self.assertAlmostEqual(float(self.intake(kind, kind)[1]["lufs"]), target, delta=0.5)
        self.noise(18000, 0.2)
        self.assertAlmostEqual(float(self.intake("cue", "cue")[1]["peak"]), -6, delta=0.25)

    def test_refusals(self):
        self.noise(12000)
        self.intake("absent", by=False, ok=False)
        self.intake("long", "cue", ok=False)
        self.noise(0)
        self.intake("mute", ok=False)
        self.wav.write_bytes(b"invalid")
        self.intake("broken", ok=False)
        self.wav.write_bytes(b"RIFF" + struct.pack("<I", 12) + b"WAVEJUNK" + struct.pack("<I", 1024))
        self.intake("oversize", ok=False)

    def test_fit_limits_to_the_frame(self):
        tempo = intake_module.fit_tempo
        rate, margin = 48000, 960
        upper = (39 * rate - 2 * margin) * 103 // 100
        lower = ((37 * rate - 2 * margin) * 97 + 99) // 100
        self.assertEqual(tempo(upper, 38, margin), 1.03)
        self.assertEqual(tempo(lower, 38, margin), 0.97)
        for frames in (lower - 1, upper + 1):
            with self.assertRaises(ValueError):
                tempo(frames, 38, margin)
        self.assertEqual(intake_module.note_seconds("1.02"), 62)

    def test_fit_pass_through_and_bad_tags(self):
        self.noise(8000)
        self.assertEqual(self.intake("plain"), self.intake("same", fit="0.01"))
        for tag in ("0.00", "0.60", "0.1", "1", "nan", "-0.01"):
            self.intake("bad", fit=tag, ok=False)
        self.intake("bed", kind="bed", fit="0.01", ok=False)

    def test_fit_decoded_voice_in_both_directions(self):
        for name, duration in (("slow", 33.5), ("fast", 36.5)):
            self.noise(8000, duration)
            _, data = self.intake(name, fit="0.35")
            self.assertLessEqual(abs(float(data["seconds"]) - 35), 1)
            self.assertAlmostEqual(float(data["lufs"]), -19, delta=0.5)
            self.assertLess(float(data["peak"]), -2)
        self.intake("retake", fit="0.30", ok=False)

    def test_container_budget_uses_decoded_time_not_a_minimum_length(self):
        self.noise(8000, 0.19)
        media, data = self.intake("short")
        self.assertLessEqual(len(media), float(data["seconds"]) * 6000)
        self.noise(8000, 0.20)
        self.intake("over", ok=False)

    def test_compiler_reserved_name_and_escaped_metadata_limit(self):
        self.noise(8000)
        self.intake("consent", ok=False)
        self.intake("long", author="अ" * 11000, ok=False)
