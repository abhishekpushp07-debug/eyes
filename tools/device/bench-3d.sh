#!/usr/bin/env bash
# Run from the repository root. Repeat for each physical device class.
set -euo pipefail
tier=${1:-}
[[ "$tier" == mid || "$tier" == reference ]] || { echo "usage: bench-3d.sh mid|reference" >&2; exit 2; }
: "${ANDROID_SERIAL:?Select one physical device with ANDROID_SERIAL}"
state=$(adb get-state)
[[ "$state" == device ]]
emulator=$(adb shell getprop ro.kernel.qemu | tr -d '\r')
[[ "$emulator" != 1 ]] || { echo "A phone is required" >&2; exit 2; }
target=${VIEWER_PACKAGE:-$(sed -n 's/^studio.applicationId=//p' gradle.properties)}
models=titles/_fixtures/mini/assets/models
./gradlew :app:installBenchmark "-Pstudio.applicationId=$target"
for model in "$models"/*.glb; do
    id=$(basename "$model" .glb)
    [[ -f "$models/$id-front.webp" && -f "$models/$id-back.webp" ]]
    run="viewer-$(date +%s)-$$-$id"
    output="build/reports/device/scene3d/$tier-$id"
    mkdir -p "$output"
    : > "$output/result.txt"
    adb shell getprop ro.product.model > "$output/device.txt"
    grep -q '[^[:space:]]' "$output/device.txt" || { echo "Missing device model" >&2; exit 2; }
    # Collect throughout the run. The Android log ring can wrap in less than one trial.
    adb logcat -T 1 -s ViewerMetrics:I > "$output/metrics.txt" &
    reader=$!
    trap 'kill "$reader" 2>/dev/null || true' EXIT
    adb shell dumpsys thermalservice > "$output/before.txt"
    ./gradlew :benchmark:connectedDebugAndroidTest "-Pstudio.applicationId=$target" \
        -Pandroid.testInstrumentationRunnerArguments.class=studio.benchmark.ViewerBenchmark \
        "-Pandroid.testInstrumentationRunnerArguments.viewerPackage=$target" \
        "-Pandroid.testInstrumentationRunnerArguments.viewerRun=$run" \
        "-Pandroid.testInstrumentationRunnerArguments.viewerModel=$id" \
        "-Pandroid.testInstrumentationRunnerArguments.viewerTier=$tier"
    adb shell dumpsys thermalservice > "$output/after.txt"
    kill "$reader"
    wait "$reader" || true
    trap - EXIT
    python3 - "$output" "$run" "$tier" <<'PY' | tee "$output/result.txt"
import re
import sys
from pathlib import Path

folder, key, tier = Path(sys.argv[1]), sys.argv[2], sys.argv[3]
data = (folder / "metrics.txt").read_text()
records = {}
for match in re.finditer(r"(ready|end) " + re.escape(key) + r"-(\d+) ([01]) ([\d -]+)", data):
    stage, index, opening, values = match.groups()
    if int(index) == 0:
        continue  # Macrobenchmark compilation warmups have no iteration number.
    identity = int(index), int(opening), stage
    if identity in records:
        sys.exit("Duplicate viewer measurement.")
    records[identity] = list(map(int, values.split()))
runs = [(index, opening) for index in range(1, 11) for opening in (0, 1)]
if len(records) != 2 * len(runs) or any(
    len(records.get((*run, stage), [])) != size for run in runs for stage, size in (("ready", 1), ("end", 6))
):
    sys.exit("Incomplete trials. Keep the device awake and check logcat retention.")
if any(records[(*run, "ready")][0] < 0 for run in runs):
    sys.exit("Invalid opening duration.")
cold, warm = [max(records[i, n, "ready"][0] for i in range(1, 11)) for n in (0, 1)]
idle, added, p95, late, count, skipped = zip(*(records[(*run, "end")] for run in runs))
if min(count) < 1 or min(p95) < 1:
    sys.exit("No orbit frames captured.")
if min(idle + skipped) < 0 or any(not 0 <= n <= total for n, total in zip(late, count)):
    sys.exit("Invalid frame counts.")
# A skipped attempt has no cost sample. Count it as missed, never as a fast frame.
limit = 8_300_000 if tier == "reference" else 16_700_000
if any((cost > limit) != (100 * n > 5 * total) for cost, n, total in zip(p95, late, count)):
    sys.exit("Inconsistent frame costs.")
misses = [n + lost for n, lost in zip(late, skipped)]
attempts = [n + lost for n, lost in zip(count, skipped)]
over = 100 * sum(misses) / sum(attempts)
duration = max(p95) / 1_000_000
if tier == "reference":
    budget = max(p95) <= limit and all(100 * n <= 5 * total for n, total in zip(misses, attempts))
else:
    budget = 100 * sum(misses) <= 5 * sum(attempts)
memory = max(added) * 1024
print((folder / "device.txt").read_text().strip(), tier, "10 cold/warm pairs")
print(f"Slowest open cold {cold}/900 ms, warm {warm}/400 ms")
print(f"Orbit worst rendered P95 {duration} ms, over {limit / 1_000_000} ms or skipped {over:.2f}% (5%)")
print(f"Orbit attempts {sum(attempts)}, skipped {sum(skipped)}, bottleneck of frontend, backend and GPU")
print(f"Rest frames {max(idle)}/0, largest sampled PSS added {memory}/80000000 bytes")


def skin(name):
    text = (folder / name).read_text()
    values = re.findall(r"mValue=([0-9.]+),\s*mType=3\b", text)
    return max(map(float, values)) if values else None


before, after = skin("before.txt"), skin("after.txt")
print("Skin change unavailable" if None in (before, after) else f"Skin change {after - before:+.1f} C")
if cold > 900 or warm > 400 or not budget or max(idle) or memory > 80_000_000:
    sys.exit("A viewer budget was missed.")
PY
done
