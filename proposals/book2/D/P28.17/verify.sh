#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/.." && pwd)
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp=$(printf '%s:' "${LIB:?}"/*.jar)
cp=${cp%:}
jvm=(java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -Xmx384m)
compile=("${jvm[@]}" -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect)
"${compile[@]}" -cp "$cp" -d "$out" "$root"/P28.04/engine/src/main "$root"/P28.{11,17}/ui/phone/src \
    "$root"/P28.13/apps/calls/src "$root"/P28.17/AgreementTest.kt
"${jvm[@]}" -cp "$out:$cp" org.junit.runner.JUnitCore \
    studio.ui.phone.{MissedCallsTest,CallLayerTest,AgreementTest} studio.apps.calls.CallLogScreenTest
