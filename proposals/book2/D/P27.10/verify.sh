#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp=$(printf '%s:' "${LIB:?}"/*.jar)
jvm=(java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -Xmx384m)
"${jvm[@]}" -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror -jvm-target 17 \
    -cp "${cp%:}" -d "$out" ../P27.02/fixtures/Kernel.kt ../P27.04/script/model/src/main \
    ../P27.05/engine/src/main ../P27.06/{fixtures,engine/src/main} ../P27.{16,19}/apps/recorder/src/main \
    ui/phone/src CaptionPlaybackTest.kt
"${jvm[@]}" -cp "$out:$cp" org.junit.runner.JUnitCore studio.ui.phone.SpeechCaptionsTest review.d1.CaptionPlaybackTest
