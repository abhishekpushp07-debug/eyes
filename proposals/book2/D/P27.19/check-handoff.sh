#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp=$(printf '%s:' "${LIB:?}"/*.jar)
jvm=(java -XX:-UsePerfData -XX:ActiveProcessorCount=1 -XX:TieredStopAtLevel=1 -XX:+UseSerialGC -Xmx192m)
"${jvm[@]}" -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror -jvm-target 17 \
    -cp "${cp%:}" -d "$out" ../P27.16/fixtures/KernelIds.kt ../P27.05/engine/src/main \
    ../P27.12/apps/recorder/src/main ../P27.16/apps/recorder/src/main apps live
"${jvm[@]}" -cp "$out:$cp" org.junit.runner.JUnitCore studio.apps.recorder.{RecordingPlayback,QueuedHurry,SpeakerHandoff,LostFade,SampleFade,LastPosition}Test
