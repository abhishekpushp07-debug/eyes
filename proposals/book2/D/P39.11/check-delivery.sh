#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp=$(printf '%s:' "${LIB:?}"/*.jar)
jvm=(java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -XX:+UseSerialGC -Xmx320m)
k=("${jvm[@]}" -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror)
sed 's/^internal data class EpisodeKey(/public data class EpisodeKey(/' "$A20/fixture/World.kt" > "$out/World.kt"
"${k[@]}" -module-name engine -cp "${cp%:}" -d "$out/engine.jar" \
    "$KERNEL"/{Ids,Outcome,Problem,SourceRef}.kt "$FACTS" "$A20/fixture/Journal.kt" "$out/World.kt" \
    "$A20/src/main" "$A21/handover/src/main" "$A21/handover/src/test"
cp="$out/engine.jar:$cp"
"${k[@]}" -module-name services -cp "${cp%:}" -d "$out/services.jar" \
    ../P39.0{2,4}/services/core/src/main ../P39.02/handover/src/main \
    "$J"/P43.0{2,7}/services/core/src/main "$J"/P43.07/handover/src/main
cp="$out/services.jar:$cp"
"${k[@]}" -module-name hub -cp "${cp%:}" -d "$out/hub.jar" \
    ../P39.10/ui/hub/src/main ui/hub/src/main delivery/src/main
cp="$out/hub.jar:$cp"
"${k[@]}" -module-name tests -cp "${cp%:}" -d "$out/tests.jar" \
    ../P39.05/engine/src/main ui/hub/src/test delivery/src/test
"${jvm[@]}" -cp "$out/tests.jar:$cp" org.junit.runner.JUnitCore \
    studio.ui.hub.WaitingRowTest studio.ui.hub.DeliveryRowTest
