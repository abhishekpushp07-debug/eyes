#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp=$(printf '%s:' "${LIB:?}"/*.jar)
jvm=(java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -Xmx384m)
"${jvm[@]}" -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror -jvm-target 17 \
    -cp "${cp%:}" -d "$out" ../P27.02/fixtures/Kernel.kt ../P27.05/engine/src/main apps/recorder/src SelectorListTest.kt
"${jvm[@]}" -cp "$out:$cp" org.junit.runner.JUnitCore studio.apps.recorder.RecorderPluginTest review.d1.SelectorListTest
