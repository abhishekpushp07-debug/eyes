#!/usr/bin/env bash
# On a designated test phone, install the isolated activity with ./gradlew :app:installBenchmark.
# Set ANDROID_SERIAL to that device and TIMELINE_PACKAGE to the installed benchmark application ID.
# From the repository root. Optional second argument evaluates a captured report without a phone.
set -euo pipefail
if [[ $# -lt 1 || $# -gt 2 || ! "$1" =~ ^(floor|reference)$ ]]; then
    echo "usage: bench-timeline.sh floor|reference [benchmarkData.json]" >&2
    exit 2
fi
tier=$1
report=${2:-}
if [[ -z "$report" ]]; then
    : "${ANDROID_SERIAL:?Select one physical device}"
    : "${TIMELINE_PACKAGE:?Set the benchmark target package}"
    TIMELINE_ACTION=${TIMELINE_ACTION:-studio.benchmark.TIMELINE}
    [[ "$(adb get-state)" == device ]] || exit 2
    if [[ "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]]; then
        echo "A physical device is required" >&2
        exit 2
    fi
    start=$(mktemp)
    trap 'unlink "$start"' EXIT
    ./gradlew :benchmark:connectedDebugAndroidTest \
        -Pandroid.testInstrumentationRunnerArguments.class=studio.benchmark.TimelineBenchmark \
        "-Pandroid.testInstrumentationRunnerArguments.timelinePackage=$TIMELINE_PACKAGE" \
        "-Pandroid.testInstrumentationRunnerArguments.timelineAction=$TIMELINE_ACTION"
    mapfile -t fresh < <(find benchmark/build/outputs -name '*benchmarkData.json' -newer "$start")
    if [[ ${#fresh[@]} != 1 ]]; then
        echo "Expected exactly one fresh benchmark report" >&2
        exit 2
    fi
    report=${fresh[0]}
fi
python3 -B "$(dirname "$0")/chat_frames.py" "$tier" "$report" TimelineBenchmark
