import json
import tempfile
import unittest
from pathlib import Path

from bench_all import DRIVERS, finish, limits, result, valid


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

    def test_failed_driver_and_return_miss_reach_the_slice(self):
        with tempfile.TemporaryDirectory() as tmp:
            target = Path(tmp) / 'floor.json'
            drivers = dict.fromkeys(DRIVERS, 0)
            data = dict(limits('floor'), drivers=drivers)
            self.assertEqual(finish(target, data, 'floor'), 0)
            self.assertEqual(json.loads(target.read_text())['driverFailures'], 0)
            drivers['meminfo'] = 1
            data['returnMb'] = 10.000384
            with self.assertRaises(SystemExit):
                finish(target, data, 'floor')
            facts = json.loads(target.read_text())
            self.assertEqual(facts['driverFailures'], 1)
            self.assertEqual(facts['returnMb'], 10.000384)
            del data['lockMs']
            with self.assertRaises(SystemExit):
                finish(target, data, 'floor')
            self.assertIsNone(json.loads(target.read_text())['lockMs'])

    def test_reports_regression_even_when_under_budget(self):
        self.assertIn('+8%', result(108, 120, 100))
        self.assertIn('pass', result(108, 120, 100))


if __name__ == '__main__':
    unittest.main()
