#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp=$(printf '%s:' "${LIB:?}"/*.jar)
jvm=(java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -XX:+UseSerialGC -Xmx256m)
k=("${jvm[@]}" -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror)
"${k[@]}" -cp "${cp%:}" -d "$out/core" ../P39.0{2,4,6}/services/core/src/main
"${k[@]}" -cp "$out/core:${cp%:}" -d "$out/ui" ../P39.10/ui/hub/src/main ui/hub/src/main
"${k[@]}" -cp "$out/core:$out/ui:${cp%:}" -d "$out/test" ../P39.0{7,8}/platform/src/main \
    ../P39.14/app/src/main ../P39.20/platform/src/main ui/hub/src/test ../P39.10/ui/hub/src/test
"${jvm[@]}" -cp "$out/test:$out/ui:$out/core:$cp" org.junit.runner.JUnitCore \
    studio.ui.hub.LiveSettingsTest studio.ui.hub.LiveChoiceTest
