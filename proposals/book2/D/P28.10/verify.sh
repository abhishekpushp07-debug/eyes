#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/.." && pwd)
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp=$(printf '%s:' "${LIB:?}"/*.jar)
cp=${cp%:}
jvm=(java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -Xmx384m)
compile=("${jvm[@]}" -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect)
"${compile[@]}" -cp "$cp" -d "$out/engine" "$root"/P28.0{4,5}/engine/src/main
"${compile[@]}" -cp "$out/engine:$cp" -d "$out/calls" "$root"/P28.{06,07,10,21}/apps/calls/src
"${jvm[@]}" -cp "$out/calls:$out/engine:$cp" org.junit.runner.JUnitCore \
    studio.apps.calls.{IncomingCallTest,ConnectedCallTest,RealInterruptionsTest,CallRepliesTest}
