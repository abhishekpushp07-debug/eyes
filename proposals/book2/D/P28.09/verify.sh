#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/.." && pwd)
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp=$(printf '%s:' "${LIB:?}"/*.jar)
cp=${cp%:}
jvm=(java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -Xmx384m)
compile=("${jvm[@]}" -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -jvm-target 17 -no-stdlib -no-reflect)
"${compile[@]}" -cp "$cp" -d "$out" "$root"/P28.09/script/compiler/src \
    "$root"/P27.04/script/model/src/main "$root"/P28.03/script/compiler/src \
    "$root"/P28.0{4,5}/engine/src/main "$root"/P28.06/apps/calls/src/main "$root"/P28.09/IncomingOfferTest.kt
"${jvm[@]}" -cp "$out:$cp" org.junit.runner.JUnitCore \
    studio.script.compiler.CallResolverTest studio.script.compiler.CallChoiceBindingTest studio.apps.calls.screen.IncomingOfferTest
