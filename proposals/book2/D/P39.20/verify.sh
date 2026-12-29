#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp=$(printf '%s:' "${LIB:?}"/*.jar)
jvm=(java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -Xmx384m)
"${jvm[@]}" -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror \
    -cp "${cp%:}" -d "$out" ../P39.04/services/core/src/main ../P39.07/platform/src/main \
    ../P39.06/services/core/src/main ../P39.08/platform/src ../P39.14/app/src platform/src
suites=(studio.platform.{MissedArrivalTest,ArrivalLinkTest,ArrivalAlarmsTest} studio.app.live.ArrivalCoordinatorTest
        studio.app.live.ArrivalRecoveryTest studio.platform.MissedRecoveryTest)
if [[ -n ${MERGED_MANIFEST:-} ]]; then
    suites+=(studio.platform.MissedArrivalManifestTest)
else
    echo 'OPEN  Battery-exemption check requires MERGED_MANIFEST pointing to the merged release XML.'
fi
"${jvm[@]}" -cp "$out:$cp" org.junit.runner.JUnitCore "${suites[@]}"
