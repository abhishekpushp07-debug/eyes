#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/.." && pwd)
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp=$(printf '%s:' "${LIB:?}"/*.jar)
cp=${cp%:}
jvm=(java -XX:-UsePerfData -XX:ActiveProcessorCount=1 -XX:TieredStopAtLevel=1 -XX:+UseSerialGC -Xmx224m)
compile=("${jvm[@]}" -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -jvm-target 17 -no-stdlib -no-reflect)
"${compile[@]}" -cp "$cp" -d "$out/engine" "$root"/P28.0{4,5}/engine/src/main
"${compile[@]}" -cp "$out/engine:$cp" -d "$out/calls" \
    "$root"/P28.{06,07,08,10,21}/apps/calls/src/main "$root"/P28.23/apps/calls/src \
    "$root"/P27.04/script/model/src/main "$root"/P28.0{3,9}/script/compiler/src/main \
    "$root"/P28.23/BoundSemanticsTest.kt
"${jvm[@]}" -cp "$out/calls:$out/engine:$cp" org.junit.runner.JUnitCore \
    studio.apps.calls.{CallsA11yTest,BoundSemanticsTest}
