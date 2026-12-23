#!/usr/bin/env bash
# Run from the repository root with a physical device selected by ANDROID_SERIAL.
set -euo pipefail
if [[ $# -lt 1 || ! "$1" =~ ^(floor|reference)$ ]]; then
    echo "usage: bench-chat.sh floor|reference [benchmarkData.json]" >&2
    exit 2
fi
tier=$1
report=${2:-}
if [[ -z "$report" ]]; then
    : "${ANDROID_SERIAL:?Select one physical device in ANDROID_SERIAL}"
    : "${CHAT_PACKAGE:?Set the benchmark app package}"
    : "${CHAT_ACTION:?Set the benchmark-only synthetic thread action}"
    : "${CHAT_LIST_ID:?Set the list resource ID exposed by the benchmark target}"
    [[ "$(adb get-state)" == device ]] || exit 2
    if [[ "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]]; then
        echo "A physical device is required" >&2
        exit 2
    fi
    start=$(mktemp)
    trap 'unlink "$start"' EXIT
    ./gradlew :benchmark:connectedDebugAndroidTest \
        -Pandroid.testInstrumentationRunnerArguments.class=studio.benchmark.ChatScrollBenchmark \
        "-Pandroid.testInstrumentationRunnerArguments.chatTargetPackage=$CHAT_PACKAGE" \
        "-Pandroid.testInstrumentationRunnerArguments.threadAction=$CHAT_ACTION" \
        "-Pandroid.testInstrumentationRunnerArguments.listId=$CHAT_LIST_ID"
    mapfile -t fresh < <(find benchmark/build/outputs -name '*benchmarkData.json' -newer "$start")
    if [[ ${#fresh[@]} != 1 ]]; then
        echo "Expected exactly one fresh benchmark report" >&2
        exit 2
    fi
    report=${fresh[0]}
fi
python3 "$(dirname "$0")/chat_frames.py" "$tier" "$report"
