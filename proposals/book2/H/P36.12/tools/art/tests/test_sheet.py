import hashlib
import json
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest

from PIL import Image

SCRIPT = Path(__file__).resolve().parents[1] / 'sheet.py'


class Review(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name)
        stage = self.root / 'build/art/mini'
        folder = stage / 'assets/img/e1'
        folder.mkdir(parents=True)
        records = stage / 'provenance/img/e1'
        records.mkdir(parents=True)
        self.rows = []
        for name in 'cadbe':
            region = dict(id="window", shape="rect", coords=[.2, .2, .6, .6], altLabel="Centre")
            self.rows.append(dict(id=name, brief="<keep & print>", alt='Grey "tile"', regions=[region]))
            if name == 'e':
                continue
            image = Image.new('RGB', (64, 64), '#666666')
            if name == 'a':
                image.paste('white', (24, 24, 36, 36))
            path = folder / (name + '.webp')
            image.save(path, lossless=True)
            digest = hashlib.sha256(path.read_bytes()).hexdigest()
            (records / (name + '.asset.toml')).write_text(
                f'source="illustrated"\nmaker="Lab"\nlicence="local"\noutput_sha256="{digest}"')
        self.rows[0].update(pair='a', depth=True)
        Image.linear_gradient('L').resize((32, 32)).save(folder / 'c.depth.png')
        self.manifest = stage / 'e1.json'
        self.page = self.root / 'build/mini-e1.html'
        self.manifest.write_text(json.dumps(self.rows))

    def invoke(self, *args):
        return subprocess.run([sys.executable, '-B', SCRIPT, 'mini', '1', *args],
                              cwd=self.root, capture_output=True, text=True)

    def test_review(self):
        result = self.invoke()
        self.assertEqual(0, result.returncode, result.stderr)
        html = self.page.read_text()
        self.assertEqual(list('cadbe'), [x.split('</h2>')[0] for x in html.split('<h2>')[1:6]])
        for fragment in ['<article>', '<rect ', '<li>Centre', 'type="checkbox"', '&lt;keep &amp; print&gt;']:
            self.assertEqual(5, html.count(fragment), fragment)
        self.assertEqual(4, html.count('illustrated · Lab · local'))
        self.assertEqual(1, html.count('Pair with'))
        self.assertIn('Pair with a · pass', html)
        self.assertEqual(6, html.count('data:image/png'))
        self.assertIn('OWED', html)

    def test_invalid_picture_is_not_an_owed_placeholder(self):
        self.rows = [dict(self.rows[-1], id="tile-2_b")]
        self.manifest.write_text(json.dumps(self.rows))
        self.assertEqual(0, self.invoke().returncode)
        previous = self.page.read_bytes()
        self.assertIn(b"OWED", previous)
        for name in ("tile.depth", "Tile", "tile--b", "maker", "lock_sha256"):
            with self.subTest(name=name):
                self.rows[0]["id"] = name
                self.manifest.write_text(json.dumps(self.rows))
                result = self.invoke()
                self.assertEqual(2, result.returncode)
                self.assertIn("invalid picture id", result.stderr)
                self.assertEqual(previous, self.page.read_bytes())

    def test_only_build(self):
        for path in ['docs/page.html', 'titles/mini/page.html', '../page.html']:
            self.assertEqual(2, self.invoke('--output', path).returncode)
        self.assertFalse(self.page.exists())
        (self.root / 'build').rename(self.root / 'docs')
        (self.root / 'build').symlink_to('docs')
        self.assertEqual(2, self.invoke().returncode)
        self.assertFalse(self.page.exists())

    def test_bad_pair_preserves_previous_sheet(self):
        self.page.write_text('previous')
        self.rows[0]['pair'] = 'absent'
        self.manifest.write_text(json.dumps(self.rows))
        self.assertEqual(2, self.invoke().returncode)
        self.assertEqual('previous', self.page.read_text())

    def test_odd_size_cannot_match_depth(self):
        image = self.manifest.parent / 'assets/img/e1/c.webp'
        Image.new('RGB', (65, 65)).save(image)
        del self.rows[0]['pair']
        self.manifest.write_text(json.dumps(self.rows))
        self.assertIn("half-size", self.invoke().stderr)

    def stage_locked(self):
        base = SCRIPT.parents[3]
        pin = hashlib.sha256((base / 'P36.23/tools/art/tools.lock').read_bytes()).hexdigest()
        image = self.manifest.parent / 'assets/img/e1/c.webp'
        result = subprocess.run(
            [sys.executable, '-B', base / 'P36.02/tools/art/intake.py', self.manifest.parent, image,
             '--as', 'tile', '--by', 'A & B', '--source', 'illustrated', '--licence', 'local'],
            capture_output=True, text=True)
        self.assertEqual(0, result.returncode, result.stderr)
        self.rows = [dict(self.rows[1], id='tile'), self.rows[-1]]
        self.manifest.write_text(json.dumps(self.rows))
        return pin

    def test_locked_intake_and_owed(self):
        pin = self.stage_locked()
        result = self.invoke('--expected-lock', pin)
        self.assertEqual(0, result.returncode, result.stderr)
        html = self.page.read_text()
        self.assertIn('illustrated · A &amp; B · local', html)
        self.assertIn('OWED', html)
        self.assertNotIn(pin, html)

    def test_locked_batch_cannot_be_downgraded_or_mixed(self):
        pin = self.stage_locked()
        self.page.write_text('previous')
        for args in [[], ['--expected-lock', '0' * 64], ['--expected-lock', 'bad']]:
            self.assertEqual(2, self.invoke(*args).returncode)
        self.rows.append(dict(self.rows[0], id='a'))
        self.manifest.write_text(json.dumps(self.rows))
        self.assertIn('a: intake lock mismatch', self.invoke('--expected-lock', pin).stderr)
        self.assertEqual('previous', self.page.read_text())

    def test_locked_batch_requires_current_image_and_credits(self):
        pin = self.stage_locked()
        self.page.write_text('previous')
        record = self.manifest.parent / 'provenance/img/e1/tile.asset.toml'
        original = record.read_text()
        record.write_text(original.replace('A & B', ' '))
        self.assertEqual(2, self.invoke('--expected-lock', pin).returncode)
        record.write_text(original)
        Image.new('RGB', (4, 4)).save(self.manifest.parent / 'assets/img/e1/tile.webp')
        self.assertIn('image bytes', self.invoke('--expected-lock', pin).stderr)
        record.unlink()
        self.assertEqual(2, self.invoke('--expected-lock', pin).returncode)
        self.assertEqual('previous', self.page.read_text())

    def test_pair_diagnostics_follow_outline_order(self):
        self.rows[0]["regions"] = [
            dict(id="z", shape="rect", coords=[.6, .6, .2, .2], altLabel="Corner & edge"),
            dict(id="a", shape="rect", coords=[.3, .3, .3, .3], altLabel="Square"),
        ]
        self.manifest.write_text(json.dumps(self.rows))
        result = self.invoke()
        self.assertEqual(0, result.returncode, result.stderr)
        html = self.page.read_text()
        self.assertIn("Pair with a · mismatch", html)
        self.assertIn("Outside regions · clear · 0 px", html)
        self.assertIn("<li>Corner &amp; edge · no visible change · 0 px</li>"
                      "<li>Square · changed · 144 px at (24, 24)–(36, 36)</li>", html)

    def test_outside_change_and_missing_partner(self):
        self.rows[0]["regions"][0]["coords"] = [.6, .6, .2, .2]
        self.manifest.write_text(json.dumps(self.rows))
        result = self.invoke()
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertIn("Outside regions · unexpected change · 144 px at (24, 24)–(36, 36)", self.page.read_text())
        (self.manifest.parent / 'assets/img/e1/a.webp').unlink()
        result = self.invoke()
        self.assertEqual(0, result.returncode, result.stderr)
        html = self.page.read_text()
        self.assertIn("Pair with a · owed", html)
        self.assertNotIn("Outside regions", html)
        self.assertNotIn("no visible change", html)

    def test_budget_uses_original_dimensions_before_thumbnail(self):
        self.manifest.write_text(json.dumps([self.rows[2]]))
        path = self.manifest.parent / 'assets/img/e1/d.webp'
        for size, verdict in [((2048, 32), 'within'), ((2049, 32), 'over'), ((32, 2049), 'over')]:
            with self.subTest(size=size):
                Image.new('RGB', size).save(path, lossless=True)
                self.assertLess(path.stat().st_size, 450000)
                result = self.invoke()
                self.assertEqual(0, result.returncode, result.stderr)
                self.assertIn(f'{size[0]} × {size[1]} px (max side 2048) · {verdict} budget',
                              self.page.read_text())

    def test_byte_excess_still_fails_at_allowed_dimensions(self):
        self.manifest.write_text(json.dumps([self.rows[2]]))
        path = self.manifest.parent / 'assets/img/e1/d.webp'
        # Deterministic pixel noise keeps both dimensions under the cap.
        image = Image.frombytes('RGB', (512, 512), hashlib.shake_256(b'tile').digest(512 * 512 * 3))
        image.save(path, lossless=True)
        self.assertGreater(path.stat().st_size, 450000)
        result = self.invoke()
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertIn('512 × 512 px (max side 2048) · over budget', self.page.read_text())
