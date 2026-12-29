#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
lib=${JARS:?Set JARS to an absolute directory of existing Kotlin and JUnit jars}
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
cp="$lib/kotlin-stdlib-2.5.0.jar:$lib/kotlinx-coroutines-core-jvm-1.11.0.jar"
cp="$cp:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
jvm=(java -XX:-UsePerfData -Xmx256m -XX:ActiveProcessorCount=2 -XX:+UseSerialGC -XX:TieredStopAtLevel=1 "-Djava.io.tmpdir=$work")
src=services/core/src
compile() {
    "${jvm[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror "$@"
}
compile -classpath "$cp" -d "$work/platform" ../P43.05/platform/src/main/kotlin
compile -classpath "$cp" -d "$work/core" "$src/main/kotlin" \
    ../P43.02/services/core/src/main/kotlin/studio/services/core/delivery/DeliveryState.kt
cp="$work/platform:$work/core:$cp"
compile -classpath "$cp" -d "$work/tests" "$src/test/kotlin"
"${jvm[@]}" -cp "$work/tests:$cp" org.junit.runner.JUnitCore studio.services.core.UnitVerifyTest
