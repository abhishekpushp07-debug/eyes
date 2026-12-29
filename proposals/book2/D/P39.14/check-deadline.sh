#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp=$(printf '%s:' "${LIB:?}"/*.jar)
jvm=(java -XX:-UsePerfData -XX:ActiveProcessorCount=1 -XX:TieredStopAtLevel=1 -XX:+UseSerialGC -Xmx250m)
sed 's/^internal data class EpisodeKey(/public data class EpisodeKey(/' "$A20/fixture/World.kt" > "$out/World.kt"
"${jvm[@]}" -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror \
    -cp "${cp%:}" -d "$out/tests.jar" \
    "$KERNEL"/{Ids,Outcome,Problem,SourceRef}.kt "$FACTS" "$A20/fixture/Journal.kt" "$out/World.kt" \
    "$A20/src/main" "$A21/handover/src/main" "$A21/handover/src/test" \
    ../P39.0{2,4}/services/core/src/main ../P39.02/handover/src/main ../P39.05/engine/src/main \
    "$J"/P43.0{2,7}/services/core/src/main "$J"/P43.07/handover/src/main \
    ../P39.10/ui/hub/src/main ../P39.11/ui/hub/src/main ../P39.11/delivery/src \
    app/src deadline/src
"${jvm[@]}" -cp "$out/tests.jar:$cp" org.junit.runner.JUnitCore \
    studio.app.live.{ArrivalCoordinatorTest,ArrivalRecoveryTest,RequestEpisodeTest} studio.ui.hub.DeliveryRowTest
