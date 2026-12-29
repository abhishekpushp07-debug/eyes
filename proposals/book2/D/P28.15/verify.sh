#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp=$(printf '%s:' "${LIB:?}"/*.jar)
compile=(java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -Xmx384m -cp "${cp%:}" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect)
"${compile[@]}" -cp "${cp%:}" -d "$out/engine" ../P28.04/engine/src/main
"${compile[@]}" -cp "$out/engine:${cp%:}" -d "$out/chat" apps/chat/src
java -XX:-UsePerfData -cp "$out/chat:$out/engine:${cp%:}" org.junit.runner.JUnitCore studio.apps.chat.CallEntryTest
