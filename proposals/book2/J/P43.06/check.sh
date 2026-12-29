#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
lib=${JARS:?Set JARS to the existing jars}
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
cp="$lib/kotlin-stdlib-2.5.0.jar:$lib/kotlinx-coroutines-core-jvm-1.11.0.jar"
cp="$cp:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
jvm=(java -XX:-UsePerfData -Xmx384m -XX:ActiveProcessorCount=2 -XX:+UseSerialGC -XX:TieredStopAtLevel=1 "-Djava.io.tmpdir=$tmp")
kc=("${jvm[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror -jvm-target 17)
"${kc[@]}" -cp "$cp" -d "$tmp/tests.jar" services/play/src/{main,test} \
    ../P43.02/services/core/src/main/kotlin/studio/services/core/delivery
"${jvm[@]}" -cp "$tmp/tests.jar:$cp" org.junit.runner.JUnitCore studio.services.play.PlayAssetDeliveryTest
