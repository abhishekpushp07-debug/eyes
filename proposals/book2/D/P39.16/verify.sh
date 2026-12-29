#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp=$(printf '%s:' "${LIB:?}"/*.jar)
k=(java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -Xmx384m
   -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror)
"${k[@]}" -cp "${cp%:}" -d "$out/compiler" script/compiler/src/main
"${k[@]}" -cp "$out/compiler:${cp%:}" -Xfriend-paths="$out/compiler" -d "$out/test" script/compiler/src/test
java -cp "$out/test:$out/compiler:$cp" org.junit.runner.JUnitCore studio.script.compiler.LiveAnchorBindingTest
