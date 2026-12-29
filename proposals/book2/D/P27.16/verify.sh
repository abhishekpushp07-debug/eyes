#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp=$(printf '%s:' "${LIB:?}"/*.jar)
jvm=(java -XX:-UsePerfData -XX:ActiveProcessorCount=1 -XX:TieredStopAtLevel=1 -XX:+UseSerialGC -Xmx208m)
"${jvm[@]}" -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror -jvm-target 17 \
    -cp "${cp%:}" -d "$out" fixtures/KernelIds.kt ../P27.05/engine/src/main apps ../P27.19/apps
"${jvm[@]}" -cp "$out:$cp" org.junit.runner.JUnitCore \
    studio.apps.recorder.RecordingViewTest studio.apps.recorder.RecordingPlaybackTest studio.apps.recorder.QueuedHurryTest
