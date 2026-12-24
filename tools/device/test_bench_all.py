import unittest

from bench_all import limits, result, valid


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

    def test_reports_regression_even_when_under_budget(self):
        self.assertIn('+8%', result(108, 120, 100))
        self.assertIn('pass', result(108, 120, 100))


if __name__ == '__main__':
    unittest.main()
