import json
import os
import tempfile
import unittest
from pathlib import Path
from types import SimpleNamespace
from unittest.mock import patch

import bench_all
from bench_all import DRIVERS, finish, limits, result, valid

REVISION = '0123456789abcdef' * 2 + '01234567'
OTHER = 'a' * 40


class Benchmarks(unittest.TestCase):
    def test_unrounded_boundary_each_budget(self):
        for tier in ('floor', 'reference'):
            boundary = limits(tier)
            self.assertTrue(valid(boundary, tier))
            for key, limit in boundary.items():
                over = limit + 0.000000001
                self.assertFalse(valid({**boundary, key: over}, tier))
                self.assertIn('MISS', result(over, limit))

    def test_missing_or_corrupt_facts_rejected(self):
        with self.assertRaises(KeyError):
            valid({}, 'floor')
        for bad in (None, False, 0, -1, float('inf'), float('nan')):
            with self.assertRaises(ValueError):
                valid({**limits('floor'), 'coldMs': bad}, 'floor')

    def test_numeric_report_identifies_the_candidate_without_phone_or_trace_data(self):
        with tempfile.TemporaryDirectory() as tmp:
            for tier in ('floor', 'reference'):
                with self.subTest(tier=tier):
                    target = Path(tmp).resolve() / (tier + '.json')
                    data = dict(limits(tier), drivers=dict.fromkeys(DRIVERS, 0), tier=tier, revision=REVISION,
                                model='mock phone', android='mock OS', serial='mock serial', trace='mock trace')
                    self.assertEqual(finish(target, data, tier), 0)
                    expected = dict(limits(tier), tier=tier, revision=REVISION, driverFailures=0)
                    self.assertEqual(json.loads(target.read_text()), expected)

    def reject_before_collection(self, reports, failure=None):
        def output(*args):
            if args[:2] == ('git', 'status'):
                return ' M tracked.kt' if failure == 'dirty' else ''
            if args[:2] == ('git', 'rev-parse'):
                return 'bad' if failure == 'revision' else REVISION
            self.assertEqual(args[0], 'adb')
            return '1' if args[-1] == 'ro.kernel.qemu' and failure == 'emulator' else 'device'

        env = {} if failure == 'missing' else {'ANDROID_SERIAL': 'fake'}
        if failure == 'package':
            env['APP_ID'] = 'not a package'
        table = Path(self.enterContext(tempfile.TemporaryDirectory())).resolve() / 'table.md'
        if failure == 'table':
            table.symlink_to(table.with_suffix('.other'))
        with patch.multiple(bench_all, REPORTS=reports, REPORT=table, output=output, subprocess=SimpleNamespace()), \
                patch.object(os, 'environ', env), self.assertRaises(SystemExit):
            bench_all.collect('floor')

    def test_preflight_failure_neither_creates_nor_erases_a_result(self):
        with tempfile.TemporaryDirectory() as tmp:
            target = Path(tmp).resolve() / 'floor.json'
            data = dict(limits('floor'), revision=REVISION, tier='floor', drivers=dict.fromkeys(DRIVERS, 0))
            for failure in ('missing', 'emulator', 'dirty', 'revision', 'package', 'table'):
                with self.subTest(failure=failure):
                    self.reject_before_collection(target.parent, failure)
                    self.assertFalse(target.exists())
                    self.assertEqual(finish(target, data, 'floor'), 0)
                    previous = target.read_bytes()
                    self.reject_before_collection(target.parent, failure)
                    self.assertEqual(target.read_bytes(), previous)
                    target.unlink()

    def test_report_writes_do_not_follow_an_ancestor_symlink(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp).resolve()
            outside = root / 'other'
            link = root / 'build'
            link.symlink_to(outside, target_is_directory=True)
            reports = link / 'reports/device'
            self.reject_before_collection(reports)
            self.assertFalse(outside.exists())
            original = outside / 'reports/device/floor.json'
            original.parent.mkdir(parents=True)
            original.write_text('unchanged')
            self.reject_before_collection(reports)
            data = dict(limits('floor'), revision=REVISION, tier='floor', drivers=dict.fromkeys(DRIVERS, 0))
            with self.assertRaises(SystemExit):
                finish(reports / 'floor.json', data, 'floor')
            self.assertEqual(original.read_text(), 'unchanged')

    def test_invalid_identity_retires_the_previous_report(self):
        with tempfile.TemporaryDirectory() as tmp:
            target = Path(tmp).resolve() / 'floor.json'
            data = dict(limits('floor'), revision=REVISION, tier='floor', drivers=dict.fromkeys(DRIVERS, 0))
            for revision, tier in ((None, 'floor'), (REVISION[:-1], 'floor'), (REVISION.upper(), 'floor'),
                                   (REVISION, 'reference'), (REVISION, None)):
                with self.subTest(revision=revision, tier=tier):
                    self.assertEqual(finish(target, data, 'floor'), 0)
                    invalid = dict(data, revision=revision, tier=tier)
                    if tier is None:
                        del invalid['tier']
                    with self.assertRaises(SystemExit):
                        finish(target, invalid, 'floor')
                    self.assertEqual(json.loads(target.read_text()), {})

    def test_failed_driver_and_return_miss_reach_the_slice(self):
        with tempfile.TemporaryDirectory() as tmp:
            target = Path(tmp).resolve() / 'floor.json'
            drivers = dict.fromkeys(DRIVERS, 0)
            data = dict(limits('floor'), drivers=drivers, revision=REVISION, tier='floor')
            self.assertEqual(finish(target, data, 'floor'), 0)
            self.assertEqual(json.loads(target.read_text())['driverFailures'], 0)
            drivers['meminfo'] = 1
            data['returnMb'] = 10.000384
            with self.assertRaises(SystemExit):
                finish(target, data, 'floor')
            facts = json.loads(target.read_text())
            self.assertEqual((facts['tier'], facts['revision']), ('floor', REVISION))
            self.assertEqual(facts['driverFailures'], 1)
            self.assertEqual(facts['returnMb'], 10.000384)
            del data['lockMs']
            with self.assertRaises(SystemExit):
                finish(target, data, 'floor')
            self.assertIsNone(json.loads(target.read_text())['lockMs'])

    def test_reports_regression_even_when_under_budget(self):
        self.assertIn('+8%', result(108, 120, 100))
        self.assertIn('pass', result(108, 120, 100))


class MemoryCollection(unittest.TestCase):
    samples = {'hub': 10_000_000, 'title': 20_000_000, 'chat-2000': 120_000_000,
               'photo': 70_000_000, 'viewer-3d': 200_000_000, 'returned': 8_000_000}
    budgets = {'chatPssMb': 180, 'viewerPssMb': 260, 'returnMb': 10}

    def collect(self, publish, status=0, previous=False, success=False, measured=None, *,
                after=None, observations=None):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp).resolve()
            memory = root / 'floor-pss.json'
            measured_once = False
            env = {'ANDROID_SERIAL': 'fake'}
            if observations is not None:
                extra = root / 'observations.json'
                extra.write_text(observations)
                env['DEVICE_OBSERVATIONS'] = str(extra)
            if previous:
                memory.write_text(json.dumps(self.samples))

            def run(command, **kwargs):
                nonlocal measured_once
                if command[0] == './gradlew':
                    return SimpleNamespace(returncode=0)
                self.assertEqual(command, ['bash', 'tools/device/meminfo.sh', 'floor'])
                if previous:
                    self.assertTrue(memory.exists(), 'Previous PSS table removed before driver ran')
                publish(memory)
                points = self.samples if measured is None else measured
                for name, size in points.items():
                    kwargs['stdout'].write(f'{name} {size / 1_000_000} MB\n')
                delta = abs(points['returned'] - points['hub'])
                kwargs['stdout'].write(f'Absolute return delta {delta / 1_000_000} MB\n')
                # Even an old inode can have a timestamp newer than the driver's start.
                stamp = next(root.glob('floor-*/meminfo.start')).stat().st_mtime_ns + 1_000_000_000
                os.utime(memory, ns=(stamp, stamp))
                measured_once = True
                return SimpleNamespace(returncode=status)

            def output(*args):
                if args[:2] == ('git', 'status'):
                    if measured_once and after == 'untracked':
                        return '' if '--untracked-files=no' in args else '?? new.kt'
                    return ' M tracked.kt' if measured_once and after == 'tracked' else ''
                if args[:2] == ('git', 'rev-parse'):
                    return OTHER if measured_once and after == 'changed' else REVISION
                self.assertEqual(args[0], 'adb')
                return 'device'

            with patch.multiple(bench_all, REPORTS=root, REPORT=root / 'table.md', DRIVERS={'meminfo': ''},
                                limits=lambda tier: self.budgets, write_table=lambda *args: None,
                                output=output, subprocess=SimpleNamespace(run=run)), \
                    patch.object(os, 'environ', env), patch('builtins.print'):
                if success:
                    self.assertEqual(bench_all.collect('floor'), 0)
                else:
                    with self.assertRaises(SystemExit):
                        bench_all.collect('floor')
            return json.loads((root / 'floor.json').read_text())

    def test_driver_retires_old_table_and_failed_budget_keeps_new_measurements(self):
        measured = {**self.samples, 'chat-2000': 190_000_000}

        def publish(path):
            self.assertEqual(json.loads(path.read_text()), self.samples)
            path.rename(path.with_name('previous.json'))
            path.write_text(json.dumps(measured))

        facts = self.collect(publish, status=1, previous=True, measured=measured)
        self.assertEqual(facts, dict(chatPssMb=190, viewerPssMb=200, returnMb=2, driverFailures=1,
                                     tier='floor', revision=REVISION))

    def test_new_complete_table_reaches_slice(self):
        facts = self.collect(lambda path: path.write_text(json.dumps(self.samples)), success=True)
        self.assertEqual(facts, dict(chatPssMb=120, viewerPssMb=200, returnMb=2, driverFailures=0,
                                     tier='floor', revision=REVISION))

    def test_candidate_must_still_be_clean_and_unchanged_after_measurement(self):
        for change in ('changed', 'tracked', 'untracked'):
            with self.subTest(change=change):
                facts = self.collect(lambda path: path.write_text(json.dumps(self.samples)), after=change)
                self.assertEqual(facts, {})

    def test_observations_identify_the_same_device_tier_and_candidate_without_duplicate_fields(self):
        identity = dict(model='device', android='device', revision=REVISION, tier='floor')

        def publish(path):
            path.write_text(json.dumps(self.samples))

        valid_input = json.dumps(identity)
        facts = self.collect(publish, success=True, observations=valid_input)
        self.assertEqual(facts['driverFailures'], 0)
        duplicates = '{"lockMs":9000,"lockMs":5,' + valid_input[1:]
        self.assertEqual(self.collect(publish, observations=duplicates), {})
        for key, other in (('model', 'other'), ('android', 'other'), ('revision', OTHER), ('tier', 'reference')):
            for invalid in (json.dumps(dict(identity, **{key: other})),
                            json.dumps({key: other})[:-1] + ', ' + valid_input[1:]):
                with self.subTest(key=key, duplicate=invalid.count(f'"{key}"') > 1):
                    self.assertEqual(self.collect(publish, observations=invalid), {})

    def test_reused_and_redirected_tables_supply_no_readings(self):
        def redirect(path):
            target = path.with_name('other.json')
            target.write_text(json.dumps(self.samples))
            path.symlink_to(target)
        for publish, previous in ((lambda path: None, True), (redirect, False)):
            with self.subTest(previous=previous):
                facts = self.collect(publish, previous=previous)
                self.assertTrue(all(facts[key] is None for key in self.budgets))

    def test_every_checkpoint_must_be_a_positive_integer(self):
        incomplete = self.samples.copy()
        del incomplete['photo']
        invalid = [{**self.samples, 'title': bad} for bad in (True, 0, -1, 1.5)]
        for samples in [incomplete, {**self.samples, 'other': 1}, *invalid]:
            with self.subTest(samples=samples):
                facts = self.collect(lambda path: path.write_text(json.dumps(samples)), measured=samples)
                self.assertTrue(all(facts[key] is None for key in self.budgets))

    def test_duplicate_checkpoint_cannot_hide_an_over_budget_sample(self):
        duplicate = '{"chat-2000":190000000,' + json.dumps(self.samples)[1:]
        facts = self.collect(lambda path: path.write_text(duplicate))
        self.assertTrue(all(facts[key] is None for key in self.budgets))

    def test_competing_table_disagrees_with_the_failed_driver(self):
        competing = {**self.samples, 'photo': 80_000_000}
        facts = self.collect(lambda path: path.write_text(json.dumps(competing)), status=1)
        self.assertEqual(facts['driverFailures'], 1)
        self.assertTrue(all(facts[key] is None for key in self.budgets))


if __name__ == '__main__':
    unittest.main()
