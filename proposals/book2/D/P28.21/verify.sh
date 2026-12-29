#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/.." && pwd)
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp=$(printf '%s:' "${LIB:?}"/*.jar)
cp=${cp%:}
jvm=(java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -Xmx384m)
"${jvm[@]}" -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -jvm-target 17 -no-stdlib -no-reflect \
    -cp "$cp" -d "$out" "$root"/P28.0{4,5}/engine/src/main "$root"/P28.{06,07,08,10,21,23}/apps/calls/src \
    "$root"/P28.12/media/src/main "$root"/P27.04/script/model/src/main "$root"/P28.0{3,9}/script/compiler/src/main \
    "$root"/P28.21/BoundRecoveryTest.kt
"${jvm[@]}" -cp "$out:$cp" org.junit.runner.JUnitCore studio.apps.calls.{IncomingCallTest,ConnectedCallTest,CallLapseTest,CallRepliesTest,RealInterruptionsTest,BoundRecoveryTest,CallsA11yTest}
