"""Check the typing budget against each run of the search benchmark."""
import json
import sys
from pathlib import Path

from chat_frames import samples

LIMIT_MS = 16.6
BUDGET = {"reference": 0, "floor": 2}


def measure(data, scenario):
    matches = [
        entry for entry in data["benchmarks"]
        if entry["className"] == "studio.benchmark.SearchBenchmark" and entry["name"] == scenario
    ]
    if len(matches) != 1:
        raise ValueError(f"Expected one search benchmark for {scenario}")
    metric = matches[0]["sampledMetrics"]["frameDurationCpuMs"]
    frames = samples(metric)
    if min(frames) < 0:
        raise ValueError("Negative frame duration")
    counts = [sum(frame > LIMIT_MS for frame in run) for run in metric["runs"]]
    return max(frames), counts


def main(tier, path):
    report = json.loads(Path(path).read_text(encoding="utf-8"))
    peak, typing = measure(report, "typing")
    result_peak, results = measure(report, "results")
    if len(typing) != len(results):
        raise ValueError("Expected paired typing and results iterations")
    print(f"{tier} typing_max_ms={peak:.3f} over_16_6_ms={typing} allowed_per_run={BUDGET[tier]}")
    print(f"{tier} results_max_ms={result_peak:.3f} over_16_6_ms={results}")
    return int(max(typing) > BUDGET[tier])


if __name__ == "__main__":
    sys.exit(main(*sys.argv[1:]))
