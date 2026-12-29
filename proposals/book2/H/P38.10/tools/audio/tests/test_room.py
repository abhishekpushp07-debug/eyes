import hashlib
import json
import math
import shutil
import struct
import subprocess
import unittest
from pathlib import Path

from room import treat, room_filter

FFMPEG = Path(shutil.which("ffmpeg")).resolve()
PIN = hashlib.sha256(FFMPEG.read_bytes()).hexdigest()
PCM = ["-f", "s16le", "-ar", "48000", "-ac", "1"]


def tone(hz):
    period = [round(4096 * math.sin(math.tau * hz * i / 48000)) for i in range(480)]
    return struct.pack("<480h", *period) * 400


def rms(data):
    samples = data[48000:-48000]
    return math.sqrt(sum(x*x for x, in struct.iter_unpack("<h", samples)) / (len(samples) // 2))


def render(data, name):
    return treat(data, name, encoder=FFMPEG, expected_sha256=PIN)


def normalize_and_measure(data):
    # Re-measure the actual resampled bytes, including the reflection tail.
    def run(source, output):
        return subprocess.run([str(FFMPEG), "-nostdin", "-filter_threads", "1", *PCM, "-i", "pipe:0",
                               "-af", "loudnorm=I=-19:TP=-2.5:LRA=7:print_format=json", *output, "pipe:1"],
                              input=source, check=True, capture_output=True, timeout=30)

    wet = run(data, PCM).stdout
    report = run(wet, ["-f", "null"]).stderr.decode()
    return json.loads(report[report.rindex("{"):report.rindex("}") + 1])


class RoomTest(unittest.TestCase):
    def test_band(self):
        for hz in (100, 8000, 1000):
            dry = tone(hz)
            gain = 20 * math.log10(rms(render(dry, "call")) / rms(dry))
            with self.subTest(hz=hz):
                if hz == 1000:
                    self.assertLessEqual(abs(gain), 3)
                else:
                    self.assertLessEqual(gain, -20)

    def test_repeatability_and_target(self):
        dry = tone(1000)
        outputs = set()
        for name in ("call", "speaker", "hall", "car"):
            with self.subTest(room=name):
                wet = render(dry, name)
                self.assertEqual(wet, render(dry, name))
                self.assertEqual(len(wet) - len(dry), 2 * 5184 if name == "hall" else 0)
                outputs.add(wet)
                report = normalize_and_measure(wet)
                self.assertAlmostEqual(float(report["input_i"]), -19, delta=0.5)
                self.assertLess(float(report["input_tp"]), -2)
        self.assertEqual(len(outputs), 4)

    def test_additions(self):
        valid = dict(highpass=100, lowpass=12000)
        self.assertEqual(room_filter("booth", {"booth": valid}), "highpass=f=100,lowpass=f=12000")
        for table in ({"call": valid}, {"booth": dict(valid, highpass="20,volume=2")},
                      {"booth": dict(valid, lowpass=90)}, {"booth": dict(valid, lowpass=True)}):
            with self.assertRaises(ValueError):
                room_filter("call", table)
        with self.assertRaises(ValueError):
            room_filter("booth")

    def test_pin_and_input(self):
        with self.assertRaisesRegex(ValueError, "pin"):
            treat(tone(100), "hall", encoder=FFMPEG, expected_sha256="0" * 64)
        for data in [b"", b"x"]:
            with self.assertRaises(ValueError):
                render(data, "car")
