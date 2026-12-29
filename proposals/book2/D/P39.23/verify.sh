#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp=$(printf '%s:' "${LIB:?}"/*.jar)
jvm=(java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -XX:+UseSerialGC -Xmx256m)
k=("${jvm[@]}" -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror)
"${k[@]}" -cp "${cp%:}" -d "$out/core" ../P39.0{2,4}/services/core/src/main
"${k[@]}" -cp "$out/core:${cp%:}" -d "$out/hub" ../P39.{10,11,21}/ui/hub/src/main ui/hub/src/main
"${k[@]}" -cp "${cp%:}" -d "$out/phone" ../P39.{12,18}/ui/phone/src/main ui/phone/src/main
"${k[@]}" -cp "$out/hub:$out/phone:$out/core:${cp%:}" -d "$out/test" ../P39.05/engine/src/main \
    ../P39.07/platform/src/main platform/src/main ui/hub/src/test
"${jvm[@]}" -cp "$out/test:$out/hub:$out/phone:$out/core:$cp" org.junit.runner.JUnitCore \
    studio.ui.hub.LiveA11yTest studio.ui.hub.LiveShotsTest
