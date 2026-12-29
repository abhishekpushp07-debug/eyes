#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
: "${JARS:?set JARS to existing Kotlin 2.5 jars}"
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$JARS/kotlin-stdlib-2.5.0.jar:$JARS/kotlinx-coroutines-core-jvm-1.11.0.jar"
java -Xmx192m -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=1 -XX:-UsePerfData \
  -cp "$JARS/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-reflect -no-stdlib -Werror -cp "$cp" \
  P45.{03,04,12}/services/core/src/main P45.0{8,9}/ui/hub/src/main P45.14/ui/hub/src -d "$out/ui.jar"
java -XX:-UsePerfData -Djava.io.tmpdir="$out" -cp "$out/ui.jar:$cp" studio.ui.hub.PurchasesSectionTest
