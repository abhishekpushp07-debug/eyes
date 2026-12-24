#!/usr/bin/env bash
set -euo pipefail
if [[ $# -lt 1 || $# -gt 2 || ! "$1" =~ ^(floor|reference)$ ]]; then
    echo "usage: bench-compare.sh floor|reference [benchmarkData.json]" >&2
    exit 2
fi
tier=$1
report=${2:-}
if [[ -z "$report" ]]; then
    : "${ANDROID_SERIAL:?Select one physical device}"
    : "${COMPARE_PACKAGE:?Set the app package for the benchmark build}"
    COMPARE_ACTION=${COMPARE_ACTION:-studio.app.COMPARE_BENCHMARK}
    [[ "$(adb get-state)" == device ]] || exit 2
    [[ "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" != 1 ]] || exit 2
    began=$(adb shell "date '+%m-%d %H:%M:%S.000'" | tr -d '\r')
    start=$(mktemp)
    trap 'unlink "$start"' EXIT
    ./gradlew :benchmark:connectedDebugAndroidTest \
        -Pandroid.testInstrumentationRunnerArguments.class=studio.benchmark.CompareBenchmark \
        "-Pandroid.testInstrumentationRunnerArguments.comparePackage=$COMPARE_PACKAGE" \
        "-Pandroid.testInstrumentationRunnerArguments.compareAction=$COMPARE_ACTION"
    mapfile -t fresh < <(find benchmark/build/outputs -name '*benchmarkData.json' -newer "$start")
    [[ ${#fresh[@]} == 1 ]] || exit 2
    report=${fresh[0]}
    # Collect only allocation totals emitted by the comparison fixture during this run.
    measurements=$(adb logcat -d -v raw -T "$began" CompareFrames:I '*:S' | tr -d '\r' |
        sed -nE 's/^bytes=([0-9]+) window=([0-9]+)$/\1 \2/p')
    [[ -n "$measurements" ]] || { echo "No decoded frame measurement" >&2; exit 2; }
    read -r PEAK_DECODED_BYTES WINDOW_FRAME_BYTES < <(
        awk '($1 > peak) {peak = $1; window = $2} END {print peak, window}' <<<"$measurements"
    )
fi
: "${PEAK_DECODED_BYTES:?Record the peak decoded bytes for the two comparison layers}"
: "${WINDOW_FRAME_BYTES:?Record one decoded frame at the display window size}"
python3 - "$tier" "$report" "$PEAK_DECODED_BYTES" "$WINDOW_FRAME_BYTES" <<'PY'
import json, math, sys
from pathlib import Path
tier, path, peak, window = sys.argv[1:]
peak, window = int(peak), int(window)
data = json.loads(Path(path).read_text(encoding="utf-8"))
case, = [item for item in data["benchmarks"] if item["className"] == "studio.benchmark.CompareBenchmark"]
runs = case["sampledMetrics"]["frameOverrunMs"]["runs"]
if not runs or not all(isinstance(r, list) and r for r in runs):
    raise ValueError("Missing frame samples")
frames = [f for run in runs for f in run]
if not all(type(f) in (float, int) and math.isfinite(f) for f in frames):
    raise ValueError("Bad frame samples")
late = sum(f > 0 for f in frames)
limit = {"reference": 0, "floor": 2}[tier]
print(f"{tier} frames={len(frames)} over={late} limit={limit} peak={peak} budget={window * 2}")
sys.exit(int(late > limit or not 0 < peak <= window * 2))
PY
