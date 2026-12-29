#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/.." && pwd)
if (($#)); then
    out=$1
    mkdir -- "$out"
else
    out=$(mktemp -d)
    trap 'rm -rf -- "$out"' EXIT
fi
cp=$(printf '%s:' "${LIB:?}"/*.jar)
cp=${cp%:}
jvm=(java -XX:-UsePerfData -XX:ActiveProcessorCount=1 -XX:TieredStopAtLevel=1 -XX:+UseSerialGC -Xmx384m)
compile=("${jvm[@]}" -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -jvm-target 17 -no-stdlib -no-reflect)
"${compile[@]}" -cp "$cp" -d "$out/engine" "$root"/P28.0{4,5}/engine/src/main
"${compile[@]}" -cp "$out/engine:$cp" -d "$out/calls" "$root"/P28.{06,07,08,10,13,21,23}/apps/calls/src
"${compile[@]}" -cp "$out/engine:$out/calls:$cp" -Xfriend-paths="$out/calls" -d "$out/probe" \
    "$root"/P27.04/script/model/src/main "$root"/P28.0{3,9}/script/compiler/src/main "$root"/P28.12/media/src \
    "$root"/P28.07/ConnectedReturn{,Test}.kt "$root"/P28.{10/BoundReplies,21/BoundRecovery,23/BoundSemantics}Test.kt
"${jvm[@]}" -cp "$out/probe:$out/calls:$out/engine:$cp" org.junit.runner.JUnitCore \
    studio.apps.calls.{IncomingCallTest,ConnectedCallTest,CallLapseTest,CallRepliesTest,CallLogScreenTest} \
    studio.apps.calls.{RealInterruptionsTest,CallsA11yTest,BoundRepliesTest,BoundRecoveryTest,BoundSemanticsTest} \
    studio.apps.calls.ConnectedReturnTest studio.media.CallAudioTest
