#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
lib=${JARS:?Set JARS to the existing jar directory}
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
cp="$lib/kotlin-stdlib-2.5.0.jar"
cp="$cp:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
jvm=(java -XX:-UsePerfData -Xmx256m -XX:ActiveProcessorCount=2 -XX:+UseSerialGC -XX:TieredStopAtLevel=1 "-Djava.io.tmpdir=$work")
"${jvm[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror \
    -jvm-target 17 -classpath "$cp" -d "$work/classes" \
    "${PREVIEW_FIRST:?Set PREVIEW_FIRST to H PreviewFirst.kt}" apps/chat/src/{main,test}/kotlin
"${jvm[@]}" -cp "$work/classes:$cp" org.junit.runner.JUnitCore studio.apps.chat.AwayMediaTest
