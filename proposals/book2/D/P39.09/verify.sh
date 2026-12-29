#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
if [[ -n ${RESULT_DIR:-} ]]; then
    out=$RESULT_DIR
    mkdir "$out"
else
    out=$(mktemp -d)
    trap 'rm -rf -- "$out"' EXIT
fi
cp=$(printf '%s:' "${LIB:?}"/*.jar)
jvm=(java -XX:-UsePerfData -XX:ActiveProcessorCount=1 -XX:TieredStopAtLevel=1 -XX:+UseSerialGC -Xmx320m)
"${jvm[@]}" -cp "${cp%:}" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
    -jvm-target 17 -Werror -cp "${cp%:}" -d "$out" build-logic/convention/src
"${jvm[@]}" -cp "$out:${cp%:}" org.junit.runner.JUnitCore CheckPermissionsTest
