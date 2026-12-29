#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp=$(printf '%s:' "${LIB:?}"/*.jar)
java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -Xmx384m \
    -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror \
    -cp "${cp%:}" -d "$out" ../P39.05/engine/src ../P39.17/engine/src ui/phone/src
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.ui.phone.AnchorOfferTest studio.engine.AnchorWaitTest \
    studio.engine.GateControlTest
