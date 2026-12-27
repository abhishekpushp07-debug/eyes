"""The first tier may defer profile generation but cannot skip benchmarking."""
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest


class TwoPhones(unittest.TestCase):
    def setUp(self):
        work = tempfile.TemporaryDirectory()
        self.addCleanup(work.cleanup)
        self.root = Path(work.name)
        source = Path(__file__).resolve().parents[2]
        self.device = self.root / 'tools/device'
        self.device.mkdir(parents=True)
        (self.root / 'docs/book1').mkdir(parents=True)
        for path in ['docs/ledger.csv', 'docs/book1/pending-device.md', 'tools/device/run-all.sh']:
            shutil.copy(source / path, self.root / path)
        for path in (source / 'docs/book1').glob('phase-??.md'):
            shutil.copy(path, self.root / 'docs/book1')
        for path in ['first-run.sh', 'kill-test.sh', 'test-3d.sh', 'bench-all.sh', 'make-profile.sh']:
            self.stub(self.device / path)
        self.stub(self.root / 'gradlew')

    def stub(self, path):
        path.write_text('''#!/bin/bash
echo "${0##*/} $1" >> actions
case ${0##*/} in
  first-run.sh) echo "$APP_ID" >> packages ;;
  bench-all.sh) echo "$APP_ID" >> packages; [[ ! -f changed && -z "$BENCH_FAIL" ]] ;;
  make-profile.sh) touch changed ;;
esac
''')
        path.chmod(0o755)

    def invoke(self, *args, fail='', route='stub', app='studio.release', benchmark=''):
        return subprocess.run(['bash', str(self.device / 'run-all.sh'), *args],
                              cwd=self.root, input='done\n' * 5, text=True, capture_output=True,
                              env=dict(os.environ, ANDROID_SERIAL='stub', PROFILE_ROUTE=route, BENCH_FAIL=fail,
                                       APP_ID=app, BENCHMARK_APP_ID=benchmark))

    def test_both_benchmarks_precede_profile_generation(self):
        first = self.invoke('floor', 'test.apk', '--defer-profile', route='')
        self.assertEqual(0, first.returncode, first.stderr)
        self.assertIn('P25.06 pending', first.stdout)
        self.assertIn('first-run.json', first.stdout)
        self.assertNotIn('owner decision', first.stdout)
        self.assertFalse((self.root / 'changed').exists())
        last = self.invoke('reference', 'test.apk')
        self.assertEqual(0, last.returncode, last.stderr)
        self.assertIn('owner decision', last.stdout)
        steps = (self.root / 'actions').read_text().splitlines()
        self.assertEqual(['bench-all.sh floor', 'bench-all.sh reference', 'make-profile.sh'],
                         [s.strip() for s in steps if s.startswith(('bench-', 'make-'))])

    def test_single_tier_still_generates(self):
        self.assertEqual(0, self.invoke('floor', 'test.apk', benchmark='studio.bench').returncode)
        self.assertEqual(['studio.release', 'studio.bench'], (self.root / 'packages').read_text().splitlines())
        self.assertTrue((self.root / 'changed').exists())

    def test_reject_invalid_flags_before_device_work(self):
        for args in [('floor', 'test.apk', '--skip'), ('reference', 'test.apk', '--defer-profile')]:
            self.assertEqual(2, self.invoke(*args).returncode)
        self.assertFalse((self.root / 'actions').exists())

    def test_package_collisions_stop_before_installation(self):
        collisions = [('studio.app.measurements', ''), ('studio.release', 'studio.release')]
        for package in ('studio.app.devicetest', 'studio.app.phonecheck'):
            collisions.extend([(package, ''), ('studio.release', package)])
        for app, benchmark in collisions:
            with self.subTest(app=app, benchmark=benchmark):
                result = self.invoke('floor', 'test.apk', '--defer-profile', app=app, benchmark=benchmark)
                self.assertEqual(2, result.returncode)
                self.assertFalse((self.root / 'actions').exists())

    def test_missing_profile_route_stops_standard_run(self):
        for tier in ('floor', 'reference'):
            self.assertNotEqual(0, self.invoke(tier, 'test.apk', route='').returncode)
        self.assertFalse((self.root / 'actions').exists())

    def test_failed_benchmark_stops_before_generation(self):
        self.assertNotEqual(0, self.invoke('reference', 'test.apk', fail='1').returncode)
        self.assertFalse((self.root / 'changed').exists())


if __name__ == '__main__':
    unittest.main()
