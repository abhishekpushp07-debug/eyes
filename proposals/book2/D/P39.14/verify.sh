#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp=$(printf '%s:' "${LIB:?}"/*.jar)
k=(java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -Xmx384m
   -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror)
"${k[@]}" -cp "${cp%:}" -d "$out/app" app/src/main
"${k[@]}" -cp "$out/app:${cp%:}" -Xfriend-paths="$out/app" -d "$out/test" app/src/test
java -cp "$out/test:$out/app:$cp" org.junit.runner.JUnitCore \
    studio.app.live.ArrivalCoordinatorTest studio.app.live.ArrivalRecoveryTest
