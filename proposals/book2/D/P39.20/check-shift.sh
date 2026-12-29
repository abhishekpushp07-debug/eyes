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
KERNEL=${KERNEL:-${BASE:?}/kernel/src/main/kotlin/studio/kernel}
FACTS=${FACTS:-${BASE:?}/SeasonFacts.kt}
A20=${A20:-${BASE:?}/notes/dispatch-A20/A1/P35.07}
A21=${A21:-${BASE:?}/notes/dispatch-A21/A1/P35.07}
J=${J:-${BASE:?}/notes/J41/proposals/book2/J}
jvm=(java -XX:-UsePerfData -XX:ActiveProcessorCount=1 -XX:TieredStopAtLevel=1 -XX:+UseSerialGC -Xmx430m)
sed 's/^internal data class EpisodeKey(/public data class EpisodeKey(/' "$A20/fixture/World.kt" > "$out/World.kt"
sources=(
    "$KERNEL"/{Ids,Outcome,Problem,SourceRef}.kt "$FACTS" "$A20/fixture/Journal.kt" "$out/World.kt"
    "$A20/src/main" "$A21/handover/src/main" "$A21/handover/src/test"
    "$J"/P43.0{2,7}/services/core/src/main "$J"/P43.07/handover/src/main
    ../P39.0{2,4}/services/core/src/main ../P39.02/handover/src/main ../P39.05/engine/src/main
    ../P39.06/services/core/src ../P39.07/platform/src/main ../P39.08/platform/src
    ../P39.10/ui/hub/src/main ../P39.11/ui/hub/src/main ../P39.11/delivery/src
    ../P39.14/app/src ../P39.14/deadline/src ../P39.21/ui/hub/src/main ../P39.21/hour/src
    platform/src shift/src
)
"${jvm[@]}" -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror \
    -cp "${cp%:}" -d "$out/tests.jar" "${sources[@]}"
suites=(studio.platform.{MissedShiftTest,MissedArrivalTest,MissedRecoveryTest,ArrivalLinkTest,ArrivalAlarmsTest}
        studio.app.live.{OpeningRecoveryTest,ArrivalCoordinatorTest,ArrivalRecoveryTest,RequestEpisodeTest}
        studio.services.core.NotificationBudgetTest)
if [[ -n ${MERGED_MANIFEST:-} ]]; then
    suites+=(studio.platform.MissedArrivalManifestTest)
else
    echo 'OPEN  Battery-exemption check requires MERGED_MANIFEST pointing to the merged release XML.'
fi
"${jvm[@]}" -cp "$out/tests.jar:$cp" org.junit.runner.JUnitCore "${suites[@]}"
