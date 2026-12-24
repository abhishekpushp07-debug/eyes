#!/usr/bin/env bash
# On a designated test phone, install the isolated activity with ./gradlew :app:installBenchmark.
# Set ANDROID_SERIAL to that device and SEARCH_PACKAGE to the installed benchmark application ID.
# From the repository root. Optional second argument evaluates a captured report without a phone.
set -euo pipefail
if [[ $# -lt 1 || $# -gt 2 || ! "$1" =~ ^(floor|reference)$ ]]; then
    echo "usage: bench-search.sh floor|reference [benchmarkData.json]" >&2
    exit 2
fi
tier=$1
report=${2:-}
if [[ -z "$report" ]]; then
    : "${ANDROID_SERIAL:?Select one physical device}"
    : "${SEARCH_PACKAGE:?Set the benchmark target package}"
    SEARCH_ACTION=${SEARCH_ACTION:-studio.benchmark.SEARCH}
    [[ "$(adb get-state)" == device ]] || exit 2
    if [[ "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]]; then
        echo "A physical device is required" >&2
        exit 2
    fi
    start=$(mktemp)
    trap 'unlink "$start"' EXIT
    ./gradlew :benchmark:connectedDebugAndroidTest \
        -Pandroid.testInstrumentationRunnerArguments.class=studio.benchmark.SearchBenchmark \
        "-Pandroid.testInstrumentationRunnerArguments.searchTargetPackage=$SEARCH_PACKAGE" \
        "-Pandroid.testInstrumentationRunnerArguments.searchAction=$SEARCH_ACTION"
    mapfile -t fresh < <(find benchmark/build/outputs -name '*benchmarkData.json' -newer "$start")
    if [[ ${#fresh[@]} != 1 ]]; then
        echo "Expected exactly one fresh benchmark report" >&2
        exit 2
    fi
    report=${fresh[0]}
fi
python3 -B "$(dirname "$0")/search_frames.py" "$tier" "$report"
