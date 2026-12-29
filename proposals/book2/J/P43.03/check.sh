#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
lib=${JARS:?Set JARS to an absolute directory of existing Kotlin and JUnit jars}
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
cp="$lib/kotlin-stdlib-2.5.0.jar:$lib/kotlinx-coroutines-core-jvm-1.11.0.jar"
cp="$cp:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
jvm=(java -XX:-UsePerfData -Xmx256m -XX:ActiveProcessorCount=2 -XX:+UseSerialGC -XX:TieredStopAtLevel=1 "-Djava.io.tmpdir=$work")
src=script/compiler/src
"${jvm[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
    -Werror -classpath "$cp" -d "$work/classes" "${MEDIA_BUDGET:?point to H P36.16 MediaBudget.kt}" "$src/main/kotlin" "$src/test/kotlin"
"${jvm[@]}" -cp "$work/classes:$cp" org.junit.runner.JUnitCore studio.script.compiler.DeliveryUnitsTest
