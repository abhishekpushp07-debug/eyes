#!/usr/bin/env bash
# Select the app's benchmark APK and a physical phone via ANDROID_SERIAL.
set -euo pipefail
if [[ $# -lt 1 || $# -gt 2 || ! "$1" =~ ^(floor|reference)$ ]]; then
    echo 'usage: bench-effects.sh floor|reference [benchmarkData.json]' >&2
    exit 2
fi
tier=$1
report=${2:-}
if [[ -z "$report" ]]; then
    : "${ANDROID_SERIAL:?Select one device}"
    : "${EFFECTS_PACKAGE:?Set the package of the benchmark APK}"
    [[ "$(adb get-state)" == device ]]
    start=$(mktemp)
    trap 'unlink "$start"' EXIT
    ./gradlew :benchmark:connectedDebugAndroidTest \
        -Pandroid.testInstrumentationRunnerArguments.class=studio.benchmark.EffectsBenchmark \
        "-Pandroid.testInstrumentationRunnerArguments.effectsPackage=$EFFECTS_PACKAGE"
    mapfile -t fresh < <(find benchmark/build/outputs -name '*benchmarkData.json' -newer "$start")
    [[ ${#fresh[@]} == 1 ]] || { echo 'Expected exactly one fresh timing report' >&2; exit 2; }
    report=${fresh[0]}
    # Only the benchmark build accepts these extras. Keep the heat override out of measured runs.
    adb shell am start -S -W -n "$EFFECTS_PACKAGE/studio.app.StudioActivity" \
        --es studio.effects.scene photo --ez studio.effects.enabled true
    pid=$(adb shell pidof "$EFFECTS_PACKAGE" | tr -d '\r')
    if adb shell cmd thermalservice override-status 2; then
        trap 'adb shell cmd thermalservice reset; unlink "$start"' EXIT
        sleep 13
        adb logcat --pid="$pid" -d -s StudioGovernor:I > "${report%.json}-thermal.log"
        adb shell cmd thermalservice reset
        trap 'unlink "$start"' EXIT
        grep -q THERMAL "${report%.json}-thermal.log" || {
            echo 'Missing thermal steps. Check platform support for the override.' >&2
            exit 2
        }
    else
        echo 'Thermal test pending. Use developer thermal controls and save StudioGovernor logcat.' >&2
    fi
fi
python3 - "$tier" "$report" "$(dirname "$0")" <<'PY'
import json
import math
import sys
from pathlib import Path

sys.path.insert(0, sys.argv[3])
from chat_frames import BUDGETS, samples

limit, jank_limit = BUDGETS[sys.argv[1]]
report = json.loads(Path(sys.argv[2]).read_text(encoding="utf-8"))
results = {}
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
    if len(late) != len(times):
        raise ValueError("Frame/deadline counts differ")
    results[name] = times[math.ceil(len(times)*.95)-1], 100 * sum(t > 0 for t in late) / len(late)
for scene in ("chat", "photo"):
    (on, j_on), (off, j_off) = results[scene+"On"], results[scene+"Off"]
    print(f"{scene} P95 ms on={on:.3f} off={off:.3f} delta={on-off:+.3f}, jank % on={j_on:.3f} off={j_off:.3f}")
print(f"Chat targets {limit} ms, {jank_limit}% late frames")
sys.exit(int(any(results[key][0] > limit or results[key][1] > jank_limit for key in ("chatOn", "chatOff"))))
PY
