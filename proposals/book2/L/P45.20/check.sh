#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
: "${JARS:?set JARS to the Kotlin and test jars}"
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$JARS/kotlin-stdlib-2.5.0.jar:$JARS/kotlinx-coroutines-core-jvm-1.11.0.jar"
cp="$cp:$JARS/junit-4.13.2.jar:$JARS/hamcrest-core-1.3.jar"
java -Xmx192m -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -XX:-UsePerfData \
  -cp "$JARS/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-reflect -no-stdlib -Werror -cp "$cp" \
  P45.{03,04,12}/services/core/src/main P45.{08,09,14}/ui/hub/src/main P45.20/ui/hub/src/test \
  -d "$out/purchases.jar"
java -XX:-UsePerfData -Djava.io.tmpdir="$out" -cp "$out/purchases.jar:$cp" org.junit.runner.JUnitCore \
  studio.ui.hub.PurchaseA11yTest studio.ui.hub.PurchaseShotPlanTest
