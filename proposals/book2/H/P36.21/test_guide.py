"""Run the printed example against the sibling draft tools in a disposable stage."""
import hashlib
import json
import os
from pathlib import Path
import subprocess
import tempfile
import unittest

from PIL import Image

HERE = Path(__file__).resolve().parent


class GuideTest(unittest.TestCase):
    def test_review_coordinates(self):
        # Exercise the sheet's actual wording with the example's ideal change mask, before compression.
        import sys
        from unittest.mock import patch
        paths = [str(HERE.parent / pocket / "tools/art") for pocket in ("P36.11", "P36.12")]
        with patch.object(sys, "path", paths + sys.path):
            from pair_check import largest
            from sheet import patch_text

        class Centre:
            size = (128, 128)

            def tobytes(self):
                row = bytes(48) + bytes([255]) * 32 + bytes(48)
                return bytes(48 * 128) + row * 32 + bytes(48 * 128)

        change = largest(Centre())
        self.assertEqual({"area": 1024, "box": [48, 48, 80, 80]}, change)
        for guide in ("art-guide.md", "owner-guide-hinglish.md"):
            with self.subTest(guide=guide):
                self.assertIn(patch_text(change), (HERE / "docs/handbook" / guide).read_text(encoding="utf-8"))

    def test_printed_commands(self):
        guide = (HERE / "docs/handbook/art-guide.md").read_text()
        rows = guide.split("```json\n")[1].split("```")[0]
        script = guide.split("```sh\n")[1].split("```")[0]
        region = json.loads(rows)[0]["regions"][0]
        block = "[[art.regions]]\n" + "".join(f"{k} = {json.dumps(v)}\n" for k, v in region.items())
        pin = "cac6f6bd4929e3b7f63d2e4208377fc685eb12ec7a807f35c63186f7f177fccd"
        self.assertEqual(pin, hashlib.sha256((HERE.parent / "P36.23/tools/art/tools.lock").read_bytes()).hexdigest())
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            image = Image.new("RGB", (128, 128), "gray")
            image.save(root / "tilea.png")
            image.paste("white", (48, 48, 80, 80))
            image.save(root / "tileb.png")
            (root / "block.toml").write_text(block)
            (root / "e1.json").write_text(rows)
            result = subprocess.run(["sh", "-c", script], cwd=root, capture_output=True, text=True,
                                    env=dict(os.environ, H=str(HERE.parent), PIN=pin))
            self.assertEqual(0, result.returncode, result.stderr + result.stdout)
            page = (root / "build/tiles-e1.html").read_text()
            self.assertIn("Pair with tileb · pass", page)
            self.assertEqual(2, page.count("illustrated · Workshop · internal"))
            self.assertNotIn("OWED", page)
            self.assertTrue((root / "change.png").is_file())


if __name__ == "__main__":
    unittest.main()
