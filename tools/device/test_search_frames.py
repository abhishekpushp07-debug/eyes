import unittest

from search_frames import measure


def report(runs):
    return {"benchmarks": [{
        "className": "studio.benchmark.SearchBenchmark",
        "name": "typing",
        "sampledMetrics": {"frameDurationCpuMs": {"runs": runs}},
    }]}


class SearchFrameReportTest(unittest.TestCase):
    def test_boundary_and_each_iteration_are_preserved(self):
        data = report([[16.6, 16.61, 17.0], [16.0, 1]])
        self.assertEqual((17.0, [2, 0]), measure(data, "typing"))

    def test_wrong_scenario_or_missing_raw_samples_fail(self):
        with self.assertRaises(ValueError):
            measure(report([[1]]), "results")
        for runs in ([], [[1], []], [[float("nan")]], [[-1]]):
            with self.assertRaises(ValueError):
                measure(report(runs), "typing")
