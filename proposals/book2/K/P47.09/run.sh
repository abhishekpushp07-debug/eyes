#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?Pass the folder with Kotlin and JUnit jars}" && pwd)
mkdir "${2:?Pass a fresh output directory}"
out=$(cd "$2" && pwd)
src="$root/apps/chat/src"
printf '%s\n' 'package studio.apps.chat.timeline' \
    'internal data class TimelinePosition(val index: Int, val offsetPx: Int)' > "$out/TimelinePosition.kt"
jars=$(printf '%s:' "$lib"/*.jar)
jvm=(java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:+UseSerialGC -XX:TieredStopAtLevel=1
    -Xmx280m -Djava.io.tmpdir="$out")
"${jvm[@]}" -cp "${jars%:}" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect \
    -jvm-target 17 -classpath "${jars%:}" -d "$out/classes" "$out/TimelinePosition.kt" \
    "$src/main/kotlin/studio/apps/chat/live/HistoryWindow.kt" "$src/test/kotlin/studio/apps/chat/HistoryWindowTest.kt"
"${jvm[@]}" -cp "$out/classes:${jars%:}" org.junit.runner.JUnitCore studio.apps.chat.HistoryWindowTest
