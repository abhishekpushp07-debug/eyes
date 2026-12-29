#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
: "${D:?set D to D44 P39.02}" "${J:?set J to J50 proposals/book2/J}" "${JARS:?set JARS to existing jars}"
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$JARS/kotlin-stdlib-2.5.0.jar:$JARS/kotlinx-coroutines-core-jvm-1.11.0.jar"
cp="$cp:$JARS/junit-4.13.2.jar:$JARS/hamcrest-core-1.3.jar"
vm=(-Xmx192m -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -XX:-UsePerfData)
java "${vm[@]}" -Djava.io.tmpdir="$out" -cp "$JARS/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
  -no-reflect -no-stdlib -Werror -cp "$cp" "$D/services/core/src" "$J"/P43.02/services/core/src/main \
  "$J"/P43.0{7,8}/services/core/src P45.0{3,4}/services/core/src/main P45.{07,11}/services/core/src \
  P46.18/services/core/src/main P46.19/services/core/src -d "$out/access.jar"
java "${vm[@]}" -Djava.io.tmpdir="$out" -cp "$out/access.jar:$cp" studio.services.core.AccessPassTest
java "${vm[@]}" -Djava.io.tmpdir="$out" -cp "$out/access.jar:$cp" studio.services.core.RevokePolicyTest
java "${vm[@]}" -Djava.io.tmpdir="$out" -cp "$out/access.jar:$cp" org.junit.runner.JUnitCore \
  studio.services.core.{AccessPolicy,AccessDelivery,PrefetchPolicy,AccessConfig}Test
