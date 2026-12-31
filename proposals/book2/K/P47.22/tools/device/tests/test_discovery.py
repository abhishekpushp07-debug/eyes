"""Run only the draft's dry plan, against inert copies of the two inventories."""
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest

DEVICE = Path(__file__).resolve().parents[1]
REFERENCE = Path(os.environ['BOOK1_REF']) / 'tools/device/bench_all.py'


class DiscoveryTest(unittest.TestCase):
    def test_reject_incomplete_or_unclaimed_sources_before_printing_any_stage(self):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            device = root / 'P47.22/tools/device'
            device.mkdir(parents=True)
            for name in ('bench-all.sh', 'bench_book2.py'):
                shutil.copyfile(DEVICE / name, device / name)
            source = root / 'ref/tools/device/bench_all.py'
            source.parent.mkdir(parents=True)
            original = 'raise SystemExit("never import the collector")\n' + REFERENCE.read_text()
            source.write_text(original)
            scripts = ('47.07/profiles.sh', '47.16/bench-stress.sh', '47.19/battery.sh', '48.24/bench-clips.sh')
            classes = ('47.07/BaselineProfileBook2.kt', '47.16/StressBenchmark.kt', '48.24/ClipBenchmark.kt')
            for item in scripts + classes:
                pocket, file = item.split('/')
                base = 'tools/device' if item in scripts else 'benchmark/src/androidTest/kotlin/studio/benchmark'
                path = root / ('P' + pocket) / base / file
                path.parent.mkdir(parents=True)
                path.write_text('exit 99\n')

            def dry():
                return subprocess.run(['bash', device / 'bench-all.sh', '--dry-run'], capture_output=True, text=True,
                                      env=dict(os.environ, BOOK1_REF=str(root / 'ref')))

            def reject():
                run = dry()
                self.assertNotEqual(run.returncode, 0)
                self.assertEqual(run.stdout, '')
                self.assertTrue(run.stderr.startswith('Inventory:'), run.stderr)

            run = dry()
            self.assertEqual(run.returncode, 0, run.stderr)
            self.assertIn('26 P48.24/bench-clips.sh', run.stdout)
            for old, new in (('DRIVERS = {', "DRIVERS = {'bench-new': 'new',"),
                             ('ROWS = {', "ROWS = {'newMs': 'new',"),
                             ('HOST = [', "HOST = [('new', '10', 'check'),"),
                             ('DRIVERS = {', "DRIVERS = {'bench-chat': 'duplicate',"),
                             ('HOST = [', 'HOST = bad(')):
                with self.subTest(change=new):
                    source.write_text(original.replace(old, new))
                    reject()
            source.unlink()
            with self.subTest(change='missing Book 1 inventory'):
                reject()
            source.write_text(original)
            for route in (root / 'P47.16/tools/device/bench-stress.sh', path):
                with self.subTest(missing=route.name):
                    route.rename(route.with_suffix('.absent'))
                    reject()
                route.with_suffix('.absent').rename(route)
                extra = route.with_name('bench-new.sh' if route.suffix == '.sh' else 'NewBenchmark.kt')
                with self.subTest(unknown=extra.name):
                    extra.write_text('exit 99\n')
                    reject()
                extra.unlink()

            duplicate = path.parent.parent / 'other' / path.name
            duplicate.parent.mkdir()
            duplicate.write_text('exit 99\n')
            with self.subTest(duplicate=path.name):
                reject()
