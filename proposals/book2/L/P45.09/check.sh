#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
: "${JARS:?set JARS to existing Kotlin and coroutine jars}"
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$JARS/kotlin-stdlib-2.5.0.jar:$JARS/kotlinx-coroutines-core-jvm-1.11.0.jar"
vm=(-Xmx192m -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=1 -XX:-UsePerfData)
java "${vm[@]}" -Djava.io.tmpdir="$out" -cp "$JARS/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
  -no-reflect -no-stdlib -Werror -cp "$cp" P45.0{3,4}/services/core/src/main P45.08/ui/hub/src/main P45.09/ui/hub/src -d "$out/progress.jar"
java "${vm[@]}" -Djava.io.tmpdir="$out" -cp "$out/progress.jar:$cp" studio.ui.hub.BuyProgressTest
