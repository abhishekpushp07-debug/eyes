#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
compile=(java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -Xmx384m
  -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror)
sed 's/^internal data class EpisodeKey(/public data class EpisodeKey(/' "$A20/fixture/World.kt" > "$out/World.kt"
"${compile[@]}" -module-name engine -cp "$cp" -d "$out/engine.jar" \
  "$KERNEL"/{Ids,Outcome,Problem,SourceRef}.kt "$FACTS" "$A20/fixture/Journal.kt" "$out/World.kt" \
  "$A20/src/main" "$A21/handover/src/main" "$A21/handover/src/test"
"${compile[@]}" -module-name services -cp "$cp:$out/engine.jar" -d "$out/services.jar" \
  services/core/src/main handover/src/main
cp="$cp:$out/engine.jar:$out/services.jar"
"${compile[@]}" -module-name consumer -cp "$cp" -d "$out/test.jar" services/core/src/test handover/src/test
java -XX:-UsePerfData -cp "$cp:$out/test.jar" org.junit.runner.JUnitCore \
  studio.services.core.AccessPolicyTest studio.services.core.HandoverAccessTest
