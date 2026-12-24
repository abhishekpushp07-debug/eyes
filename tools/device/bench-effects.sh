#!/usr/bin/env bash
# Select the app's benchmark APK and a physical phone via ANDROID_SERIAL.
set -euo pipefail
if [[ $# -lt 1 || $# -gt 2 || ! "$1" =~ ^(floor|reference)$ ]]; then
    echo 'usage: bench-effects.sh floor|reference [benchmarkData.json]' >&2
    exit 2
fi
tier=$1
report=${2:-}
thermal_log=
if [[ -z "$report" ]]; then
    : "${ANDROID_SERIAL:?Select one device}"
    : "${EFFECTS_PACKAGE:?Set the package of the benchmark APK}"
    state=$(adb get-state)
    [[ "$state" == device ]] || { echo 'Device is offline' >&2; exit 2; }
    start=$(mktemp)
    trap 'unlink "$start"' EXIT
    ./gradlew :benchmark:connectedDebugAndroidTest \
        -Pandroid.testInstrumentationRunnerArguments.class=studio.benchmark.EffectsBenchmark \
        "-Pstudio.applicationId=$EFFECTS_PACKAGE" \
        "-Pandroid.testInstrumentationRunnerArguments.effectsPackage=$EFFECTS_PACKAGE"
    report=$(find benchmark/build/outputs -type f -name '*benchmarkData.json' -newer "$start")
    [[ -n "$report" && "$report" != *$'\n'* ]] || {
        echo 'Expected exactly one fresh timing report' >&2
        exit 2
    }
    # Only the benchmark build accepts these extras. Keep the heat override out of measured runs.
    adb shell am start -S -W -n "$EFFECTS_PACKAGE/studio.app.StudioActivity" \
        --es studio.effects.scene photo --ez studio.effects.enabled true
    pid=$(adb shell pidof "$EFFECTS_PACKAGE" | tr -d '\r')
    [[ "$pid" =~ ^[1-9][0-9]*$ ]] || { echo 'Expected one benchmark app process' >&2; exit 2; }
    if ! adb shell cmd thermalservice override-status 2; then
        echo 'Thermal test pending. Use developer thermal controls and save StudioGovernor logcat.' >&2
        exit 2
    fi
    trap 'adb shell cmd thermalservice reset || echo "Thermal reset failed" >&2; unlink "$start"' EXIT
    sleep 13
    thermal_log="${report%.json}-thermal.log"
    adb logcat --pid="$pid" -d -s StudioGovernor:I > "$thermal_log"
    adb shell cmd thermalservice reset
    trap 'unlink "$start"' EXIT
fi
python3 - "$tier" "$report" "$(dirname "$0")" "$thermal_log" <<'PY'
import json
import math
import re
import sys
from pathlib import Path

sys.path.insert(0, sys.argv[3])
from chat_frames import BUDGETS, samples

limit, jank_limit = BUDGETS[sys.argv[1]]
report = json.loads(Path(sys.argv[2]).read_text(encoding="utf-8"))
results = {}
expected = {"chatOn", "chatOff", "photoOn", "photoOff"}
for entry in report["benchmarks"]:
    if entry["className"] != "studio.benchmark.EffectsBenchmark":
        continue
    name = entry["name"]
    if name in results:
        raise ValueError("Duplicate scenario")
    frames = entry["sampledMetrics"]
    times = sorted(samples(frames["frameDurationCpuMs"]))
    if min(times) <= 0:
        raise ValueError("Frame timing must be positive")
    late = samples(frames["frameOverrunMs"])
    counts = [len(run) for run in frames["frameDurationCpuMs"]["runs"]]
    if len(counts) != 5 or counts != [len(run) for run in frames["frameOverrunMs"]["runs"]]:
        raise ValueError(f"{name} needs five complete iterations with paired frame and deadline counts")
    results[name] = times[math.ceil(len(times)*.95)-1], 100 * sum(t > 0 for t in late) / len(late)
if results.keys() != expected:
    raise ValueError(f"Missing or unexpected scenarios: {sorted(results.keys() ^ expected)}")
for scene in ("chat", "photo"):
    (on, j_on), (off, j_off) = results[scene+"On"], results[scene+"Off"]
    print(f"{scene} P95 ms on={on:.3f} off={off:.3f} delta={on-off:+.3f}, "
          f"jank % on={j_on:.3f} off={j_off:.3f} delta_pp={j_on-j_off:+.3f}")
print(f"Chat targets {limit} ms, {jank_limit}% late frames")
if sys.argv[4]:
    log = Path(sys.argv[4]).read_text(encoding="utf-8")
    steps = re.findall(r"\ballowance=(\d+) reason=THERMAL\b", log)
    required = ["0"] if sys.argv[1] == "floor" else ["3", "2", "1", "0"]
    if steps != required:
        sys.exit(f"Expected thermal steps {required}, recorded {steps}. Check {sys.argv[4]}")
sys.exit(int(any(results[key][0] > limit or results[key][1] > jank_limit for key in ("chatOn", "chatOff"))))
PY
