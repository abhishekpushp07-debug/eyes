#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp=$(printf '%s:' "${LIB:?}"/*.jar)
jvm=(java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -Xmx384m)
"${jvm[@]}" -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror \
    -cp "${cp%:}" -d "$out" ../P27.16/fixtures/KernelIds.kt ../P27.04/script/model/src/main \
    ../P27.05/engine/src/main fixtures engine/src
"${jvm[@]}" -cp "$out:$cp" org.junit.runner.JUnitCore studio.engine.SpeechRevealTest
