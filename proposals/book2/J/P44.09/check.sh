#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
lib=${JARS:?Point JARS at the existing Kotlin and JUnit jars}
kernel=${KERNEL:?Point KERNEL at kernel/src/main/kotlin/studio/kernel}
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
cp="$lib/kotlin-stdlib-2.5.0.jar:$lib/kotlinx-coroutines-core-jvm-1.11.0.jar"
cp="$cp:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
jvm=(java -XX:-UsePerfData -Xmx256m -XX:ActiveProcessorCount=2 -XX:+UseSerialGC -XX:TieredStopAtLevel=1 "-Djava.io.tmpdir=$work")
src=src/main/kotlin
"${jvm[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
    -jvm-target 17 -Werror -classpath "$cp" -d "$work/classes" "$kernel"/{Ids,Outcome,Problem,SourceRef}.kt \
    "../P43.09/platform/$src" "../P44.03/engine/$src" ../P44.0{2,4,5}/services/core/"$src" \
    "app/$src" app/src/test/kotlin
"${jvm[@]}" -cp "$work/classes:$cp" org.junit.runner.JUnitCore studio.app.SyncCoordinatorTest
