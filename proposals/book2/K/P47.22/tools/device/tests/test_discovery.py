"""Run only the draft's dry plan, against inert copies of the two inventories."""
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest

from bench_book2 import check_inventory

DEVICE = Path(__file__).resolve().parents[1]
REFERENCE = Path(os.environ['BOOK1_REF']) / 'tools/device/bench_all.py'
SLICE = REFERENCE.parents[2] / 'docs/book1/slice.toml'


class DiscoveryTest(unittest.TestCase):
    def test_keep_book_one_row_labels_and_units_by_key(self):
        with tempfile.TemporaryDirectory() as folder:
            source = Path(folder) / 'tools/device/bench_all.py'
            source.parent.mkdir(parents=True)
            original = 'raise SystemExit("never import the collector")\n' + REFERENCE.read_text()
            first = "'coldMs': 'Hub cold start · ms'"
            second = "'lockMs': 'First title lock · ms'"
            pair = f'{first}, {second}'
            self.assertEqual(original.count(pair), 1)
            source.write_text(original.replace(pair, f'{second}, {first}'))
            self.assertEqual(check_inventory(folder), check_inventory(REFERENCE.parents[2]))
            for old, new in (('Absolute hub return delta · MB', 'Absolute hub return delta · ms'),
                             ('Chat frame P95 · ms', 'Chat frame P95 · s'),
                             ('Janky frames · %', 'Janky frames · frames'),
                             ('Touch response · frames', 'Touch response · %'),
                             (pair, "'coldMs': 'First title lock · ms', 'lockMs': 'Hub cold start · ms'")):
                with self.subTest(change=new):
                    self.assertEqual(original.count(old), 1)
                    source.write_text(original.replace(old, new))
                    with self.assertRaisesRegex(ValueError, 'Book 1 budget rows'):
                        check_inventory(folder)

    def test_check_book_one_tier_maxima_before_printing(self):
        with tempfile.TemporaryDirectory() as folder:
            source = Path(folder) / 'tools/device/bench_all.py'
            source.parent.mkdir(parents=True)
            source.write_text('raise SystemExit("never import the collector")\n' + REFERENCE.read_text())
            limits = Path(folder) / 'docs/book1/slice.toml'
            limits.parent.mkdir(parents=True)
            original = SLICE.read_text()
            for old, new in (('16.6', '10.0'), ('16.6', '16.6000000000000001'), ('16.6', 'nan'),
                             ('16.6', '1e99999999999999999999'), ('coldMs = 400', 'coldMs = 399'),
                             ('coldMs = 400', 'coldMs = "400"'), ('coldMs = 700', 'coldMs = 700.0'),
                             ('jankPercent = 1', 'jankPercent = true'), ('loadMs = 80, ', ''),
                             ('coldMs = 400', 'loadMs = 80, coldMs = 400'),
                             ('[budgets.floor]', 'bad ['), ('[budgets.reference]', '[budgets.other]'),
                             (original, 'budgets.floor.maximum = 1'), (original, None)):
                with self.subTest(change=new):
                    self.assertEqual(original.count(old), 1)
                    if new is None:
                        limits.unlink(missing_ok=True)
                    else:
                        limits.write_text(original.replace(old, new))
                    run = subprocess.run(['bash', DEVICE / 'bench-all.sh', '--dry-run'], capture_output=True,
                                         text=True, env=dict(os.environ, BOOK1_REF=folder))
                    self.assertNotEqual(run.returncode, 0)
                    self.assertEqual(run.stdout, '')
                    self.assertTrue(run.stderr.startswith('Inventory:'), run.stderr)
                    self.assertNotIn('Traceback', run.stderr)

    def test_keep_book_one_host_limits_and_evidence_sources(self):
        with tempfile.TemporaryDirectory() as folder:
            source = Path(folder) / 'tools/device/bench_all.py'
            source.parent.mkdir(parents=True)
            original = 'raise SystemExit("never import the collector")\n' + REFERENCE.read_text()
            for old, new in (("'15 MB'", "'18 MB'"), ("'60 KB'", "'60 MB'"), ('<90 s', '<=90 s'),
                             ("'baseBytes'", "'stackBytes'"), ("'P07 JVM timing'", "'P21 search timing'")):
                with self.subTest(change=new):
                    self.assertEqual(original.count(old), 1)
                    source.write_text(original.replace(old, new))
                    with self.assertRaisesRegex(ValueError, 'Book 1 host'):
                        check_inventory(folder)

    def test_one_literal_assignment_per_book_one_inventory(self):
        with tempfile.TemporaryDirectory() as folder:
            source = Path(folder) / 'tools/device/bench_all.py'
            source.parent.mkdir(parents=True)
            original = 'raise SystemExit("never import the collector")\n' + REFERENCE.read_text() + '\n'
            source.write_text(original)
            expected = check_inventory(folder)
            source.write_text(original + 'DRIVERS: dict\nlabel = ROWS["coldMs"]\nother = copy = HOST\n'
                                         'local = lambda: (ROWS := {})\n')
            self.assertEqual(check_inventory(folder), expected)
            for write in ('DRIVERS: dict = {"cold-start": "one", "cold-start": "two"}',
                          'copy = DRIVERS = {}', 'ROWS = copy = {}', 'HOST: list = []',
                          'DRIVERS |= {"cold-start": "new"}', 'ROWS["coldMs"] = "new"',
                          'DRIVERS, other = {}, 0', '(DRIVERS := {})', 'copy = (ROWS := {})'):
                with self.subTest(write=write), self.assertRaisesRegex(ValueError, 'Book 1'):
                    source.write_text(original + write)
                    check_inventory(folder)

    def test_reject_incomplete_or_unclaimed_sources_before_printing_any_stage(self):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            device = root / 'P47.22/tools/device'
            device.mkdir(parents=True)
            for name in ('bench-all.sh', 'bench_book2.py'):
                shutil.copyfile(DEVICE / name, device / name)
            limits = root / 'ref/docs/book1/slice.toml'
            limits.parent.mkdir(parents=True)
            shutil.copyfile(SLICE, limits)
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
                             ('ROWS = {', r"ROWS = {'cold\x4ds': 'duplicate',"),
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

            # Only filenames are inspected. No peer script or benchmark is invoked.
            duplicate.unlink()
            peer = root / 'P36.24'
            source_file = peer / 'src/androidTest/kotlin/studio/benchmark/ArtBenchmark.kt'
            source_file.parent.mkdir(parents=True)
            source_file.touch()
            canonical = peer / 'benchmark' / source_file.relative_to(peer)
            canonical.parent.mkdir(parents=True)
            script = peer / 'tools/device/bench-art.sh'
            script.parent.mkdir(parents=True)
            with self.subTest(change='reducer without script'):
                result = dry()
                self.assertEqual(result.returncode, 0, result.stderr)
                self.assertIn('Device route unverified · ArtBenchmark.kt present · script unstaged', result.stdout)
                self.assertIn('GuidanceBenchmark.kt unstaged · no script specified', result.stdout)
                self.assertEqual(18, result.stdout.count('Device route unverified'))
            with self.subTest(change='duplicate across source roots'):
                canonical.touch()
                reject()
            with self.subTest(change='script missing matching source'):
                canonical.unlink()
                source_file.unlink()
                script.touch()
                reject()
            with self.subTest(change='matching names provide no device evidence'):
                canonical.touch()
                result = dry()
                self.assertEqual(result.returncode, 0, result.stderr)
                self.assertIn('Device route unverified · ArtBenchmark.kt present · script present', result.stdout)
            with self.subTest(change='wrong pocket'):
                canonical.rename(canonical.with_name('AudioBenchmark.kt'))
                reject()
