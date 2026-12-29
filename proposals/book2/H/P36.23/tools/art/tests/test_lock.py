import hashlib
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

ART = Path(__file__).resolve().parents[1]


class LockTest(unittest.TestCase):
    pins = (ART / "tools.lock").read_bytes()

    def run_lock(self, raw):
        with tempfile.TemporaryDirectory() as tmp:
            script = Path(tmp) / "lock.py"
            script.write_bytes((ART / "lock.py").read_bytes())
            script.with_name("tools.lock").write_bytes(raw)
            return subprocess.run([sys.executable, str(script), "--verify"], capture_output=True, text=True)

    def test_verified_exact_bytes(self):
        result = self.run_lock(self.pins)
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(result.stdout.strip(), "image-only " + hashlib.sha256(self.pins).hexdigest())

    def test_encoder_version(self):
        result = self.run_lock(self.pins.replace(b'1.6.0', b'1.6.1'))
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("encoder differs", result.stderr)
        self.assertIn("restore", result.stderr)

    def test_wheel_content(self):
        first, last = self.pins.split(b"[pillow]")
        result = self.run_lock(first + b"[pillow]" + last.replace(b'sha256 = "', b'sha256 = "0'))
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("pillow differs", result.stderr)

    def test_no_implicit_depth_approval(self):
        result = self.run_lock(self.pins.replace(b'disabled', b'enabled'))
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("depth", result.stderr)
