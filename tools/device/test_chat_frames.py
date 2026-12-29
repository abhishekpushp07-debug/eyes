import unittest

from chat_frames import measure


def report(durations, overruns):
    return {"benchmarks": [{
        "className": "studio.benchmark.ChatScrollBenchmark",
        "sampledMetrics": {
            "frameDurationCpuMs": {"runs": durations},
            "frameOverrunMs": {"runs": overruns},
        },
    }]}


class FrameReportTest(unittest.TestCase):
    def test_nearest_rank_and_positive_overruns(self):
        data = report([[8] * 18, [9, 30]], [[-1] * 18, [0, 3]])
        self.assertEqual((9, 5.0), measure(data))

    def test_another_scenario_is_read_only_by_its_own_name(self):
        data = report([[8, 9]], [[-1, 1]])
        with self.assertRaises(ValueError):
            measure(data, "TimelineBenchmark")
        data["benchmarks"][0]["className"] = "studio.benchmark.TimelineBenchmark"
        self.assertEqual((9, 50.0), measure(data, "TimelineBenchmark"))
        with self.assertRaises(ValueError):
            measure(data)

    def test_missing_unpaired_or_nonfinite_frames_are_not_a_pass(self):
        for values in ([], [[2, 3]], [[float("nan")]], [[-1]]):
            with self.assertRaises(ValueError):
                measure(report(values, [[1]]))

    def test_equal_totals_cannot_conceal_misaligned_iterations(self):
        with self.assertRaises(ValueError):
            measure(report([[3, 4], [5]], [[0], [1, 0]]))

    def test_empty_iterations_cannot_disappear_in_the_pool(self):
        with self.assertRaises(ValueError):
            measure(report([[3, 4], []], [[0, 1], []]))

    def test_other_scenario_is_rejected(self):
        with self.assertRaises(ValueError):
            measure({"benchmarks": []})


if __name__ == "__main__":
    unittest.main()
