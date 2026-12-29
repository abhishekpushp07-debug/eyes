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
jvm=(java -XX:-UsePerfData -XX:ActiveProcessorCount=1 -XX:TieredStopAtLevel=1 -XX:+UseSerialGC -Xmx480m)
sed 's/^internal data class EpisodeKey(/public data class EpisodeKey(/' "$A20/fixture/World.kt" > "$out/World.kt"
k=("${jvm[@]}" -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror)
"${k[@]}" -cp "${cp%:}" -d "$out/core" ../P39.0{2,4,6}/services/core/src/main "$J"/P43.0{2,7}/services/core/src/main
"${k[@]}" -cp "$out/core:${cp%:}" -d "$out/hub" ../P39.10/ui/hub/src/main ui/hub/src/main
# The app consumer can see only the public UI API. Neither services nor engine is on its compile classpath.
"${k[@]}" -cp "$out/hub:${cp%:}" -d "$out/app" ../P39.14/app/src/main hour/src/main
cp="$out/app:$out/hub:$out/core:$cp"
"${k[@]}" -cp "${cp%:}" -Xfriend-paths="$out/app" -d "$out/tests.jar" \
    "$KERNEL"/{Ids,Outcome,Problem,SourceRef}.kt "$FACTS" "$A20/fixture/Journal.kt" "$out/World.kt" \
    "$A20/src/main" "$A21/handover/src/main" "$A21/handover/src/test" \
    ../P39.02/handover/src/main ../P39.05/engine/src/main \
    "$J"/P43.07/handover/src/main \
    ../P39.11/ui/hub/src/main ../P39.11/delivery/src ../P39.0{7,8}/platform/src/main \
    ../P39.20/platform/src/main ../P39.10/ui/hub/src/test ui/hub/src/test \
    ../P39.14/app/src/test ../P39.14/deadline/src hour/src/test \
    ../P39.06/services/core/src/test ../P39.08/platform/src/test ../P39.20/{platform/src/test,shift/src/test}
"${jvm[@]}" -cp "$out/tests.jar:$cp" org.junit.runner.JUnitCore \
    studio.app.live.{OpeningRecoveryTest,ArrivalCoordinatorTest,ArrivalRecoveryTest,RequestEpisodeTest} \
    studio.ui.hub.{DeliveryRowTest,LiveSettingsTest,LiveChoiceTest} \
    studio.platform.{MissedShiftTest,MissedArrivalTest,MissedRecoveryTest,ArrivalLinkTest,ArrivalAlarmsTest} \
    studio.services.core.NotificationBudgetTest
