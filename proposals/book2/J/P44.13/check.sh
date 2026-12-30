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
kernel=${KERNEL:?Point KERNEL at kernel/src/main/kotlin/studio/kernel}
"${jvm[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
    -jvm-target 17 -Werror -classpath "$cp" -d "$work/classes" "ui/hub/src/main/kotlin" "ui/hub/src/test/kotlin" "../P44.04/$src/main/kotlin" \
    ../P44.{10,11,12}/ui/hub/src/main/kotlin \
    "../P44.02/$src/main/kotlin" "$kernel"/{Ids,Outcome,Problem,SourceRef}.kt
"${jvm[@]}" -cp "$work/classes:$cp" org.junit.runner.JUnitCore studio.ui.hub.AccountSectionTest
