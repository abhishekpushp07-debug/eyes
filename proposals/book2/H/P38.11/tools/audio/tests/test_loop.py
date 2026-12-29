import random
import struct
import subprocess
import sys
import tempfile
import tomllib
import unittest
import wave
from pathlib import Path

import loop


class LoopTest(unittest.TestCase):
    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.source = Path(folder.name) / "take.wav"
        self.output = self.source.with_suffix(".loop.wav")

    def run_tool(self, data):
        with wave.open(str(self.source), "wb") as wav:
            wav.setparams((1, 2, loop.RATE, 0, "NONE", ""))
            wav.writeframes(data)
        return subprocess.run([sys.executable, loop.__file__, str(self.source)], text=True, capture_output=True)

    def test_filtered_noise(self):
        noise = random.Random(52)
        value = 0
        data = bytearray()
        for _ in range(30 * loop.RATE):
            value = round(0.96 * value + noise.uniform(-220, 220))
            data.extend(struct.pack("<h", value))
        result = self.run_tool(data)
        self.assertEqual(result.returncode, 0, result.stderr)
        fields = tomllib.loads(result.stdout)
        start, end = fields["loopStartMs"] * 48, fields["loopEndMs"] * 48
        self.assertGreaterEqual(end - start, 8 * 48000)
        for i in start, end:
            before, after = struct.unpack_from("<hh", data, (i - 1) * 2)
            self.assertLess(before, 0)
            self.assertGreaterEqual(after, 0)
        with wave.open(str(self.output), "rb") as wav:
            self.assertEqual(wav.getnframes(), end)
            rendered = wav.readframes(end)
        first = struct.unpack_from("<h", rendered, start * 2)[0]
        last = struct.unpack_from("<h", rendered, -2)[0]
        self.assertLessEqual(abs(first - last) / 32768, loop.MAX_JUMP)
        self.assertEqual(rendered[-2:], data[2*start-2:2*start])
        self.assertNotEqual(rendered[-100:], data[2*end-100:2*end])
        self.assertEqual(rendered[:2*(end-loop.FADE)], data[:2*(end-loop.FADE)])

    def test_short(self):
        result = self.run_tool(bytes(3 * 96000))
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("eight seconds", result.stderr)
        self.assertFalse(self.output.exists())

    def test_no_rising_crossings(self):
        result = self.run_tool(bytes(10 * 96000))
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("record a longer take", result.stderr)
        self.assertFalse(self.output.exists())
