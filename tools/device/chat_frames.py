"""Check raw AndroidX frame samples without averaging per-run percentiles."""
import json
import math
import sys
from pathlib import Path

BUDGETS = {"floor": (16.6, 1.0), "reference": (8.3, 0.5)}


def samples(metric):
    runs = metric["runs"]
    if not isinstance(runs, list) or any(not isinstance(run, list) or not run for run in runs):
        raise ValueError("Every iteration needs raw frame samples")
    values = [value for run in runs for value in run]
    if not values or any(type(value) not in (int, float) or not math.isfinite(value) for value in values):
        raise ValueError("Expected nonempty finite frame samples")
    return values


def measure(report, scenario="ChatScrollBenchmark"):
    matches = [
        item for item in report["benchmarks"]
        if item["className"] == f"studio.benchmark.{scenario}"
    ]
    if len(matches) != 1:
        raise ValueError(f"Expected one {scenario} scenario")
    metrics = matches[0]["sampledMetrics"]
    durations = samples(metrics["frameDurationCpuMs"])
    overruns = samples(metrics["frameOverrunMs"])
    duration_counts = [len(run) for run in metrics["frameDurationCpuMs"]["runs"]]
    overrun_counts = [len(run) for run in metrics["frameOverrunMs"]["runs"]]
    if min(durations) < 0 or duration_counts != overrun_counts:
        raise ValueError("Frame durations and deadlines must cover the same frames")
    p95 = sorted(durations)[math.ceil(len(durations) * 0.95) - 1]
    jank = sum(overrun > 0 for overrun in overruns) * 100 / len(overruns)
    return p95, jank


def main(tier, path, scenario="ChatScrollBenchmark"):
    frame_limit, jank_limit = BUDGETS[tier]
    p95, jank = measure(json.loads(Path(path).read_text(encoding="utf-8")), scenario)
    print(f"{tier} p95_ms={p95:.3f} budget_ms={frame_limit} jank_pct={jank:.3f} budget_pct={jank_limit}")
    return int(p95 > frame_limit or jank > jank_limit)


if __name__ == "__main__":
    sys.exit(main(*sys.argv[1:]))
