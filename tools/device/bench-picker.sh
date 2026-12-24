#!/usr/bin/env bash
# Install the isolated fixture first with ./gradlew :app:installBenchmark.
# Set ANDROID_SERIAL and PICKER_PACKAGE to select the device and installed application ID.
# To validate an existing recording offline, pass the CSV after the device tier.
set -euo pipefail
if [[ $# -lt 1 || $# -gt 2 || ( "$1" != reference && "$1" != floor ) ]]; then
    echo "Usage: $0 reference|floor [samples.csv]" >&2
    exit 2
fi
tier=$1
report=${2:-}
if [[ -z "$report" ]]; then
    : "${ANDROID_SERIAL:?Select a physical Android 12 or newer device}"
    : "${PICKER_PACKAGE:?Select the installed benchmark fixture package}"
    [[ "$(adb get-state)" == device ]]
    [[ "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" != 1 ]]
    [[ "$(adb shell getprop ro.build.version.sdk | tr -d '\r')" -ge 31 ]]
    nonce="picker-$(date +%s)-$$"
    ./gradlew :benchmark:connectedDebugAndroidTest \
        -Pandroid.testInstrumentationRunnerArguments.class=studio.benchmark.PickerBenchmark \
        "-Pandroid.testInstrumentationRunnerArguments.pickerTarget=$PICKER_PACKAGE" \
        "-Pandroid.testInstrumentationRunnerArguments.pickerRun=$nonce" \
        "-Pandroid.testInstrumentationRunnerArguments.pickerTier=$tier"
    report=benchmark/build/outputs/"$nonce".csv
    mkdir -p "$(dirname "$report")"
    {
        echo 'iteration,tier,pins,typed,touch_to_draw_ms,janky_frames'
        adb logcat -d -v raw -s StudioPicker:I | sed -n "s/^$nonce,//p"
    } > "$report"
    echo "$report"
fi
python3 - "$tier" "$report" <<'PY'
import csv
import math
import sys
from pathlib import Path

tier, path = sys.argv[1:]
try:
    with Path(path).open(newline="", encoding="utf-8") as samples:
        rows = list(csv.DictReader(samples))
    if len(rows) != 10 or sorted(int(r["iteration"]) for r in rows) != list(range(1, 11)):
        sys.exit("Expected ten distinct iterations")
    for row in rows:
        ms = float(row["touch_to_draw_ms"])
        jank = int(row["janky_frames"])
        if row["tier"] != tier or int(row["pins"]) != 60 or int(row["typed"]) != 3:
            sys.exit("Unexpected device tier, pin count or query length")
        if not math.isfinite(ms) or not 0 < ms < 100 or not 0 <= jank <= int(tier == "floor"):
            sys.exit("Picker budget missed on iteration " + row["iteration"])
except (OSError, KeyError, ValueError, TypeError, csv.Error) as error:
    sys.exit(f"Invalid picker samples ({error})")
print(tier, "iterations", len(rows), "max_ms", max(float(r["touch_to_draw_ms"]) for r in rows),
      "max_jank", max(int(r["janky_frames"]) for r in rows))
PY
