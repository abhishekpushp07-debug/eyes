#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?Pass the directory of existing Kotlin and JUnit jars}" && pwd)
mkdir "${2:?Pass a fresh output directory}"
out=$(cd "$2" && pwd)
src=$root/media/video/src
jars=("$lib"/*.jar)
cp=$(IFS=:; echo "${jars[*]}")
jvm=(java -XX:-UsePerfData -Djava.io.tmpdir="$out" -Xmx256m -XX:+UseSerialGC -XX:TieredStopAtLevel=1)
"${jvm[@]}" -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect \
    -jvm-target 17 -classpath "$cp" -d "$out/classes" \
    "$src"/main/kotlin/studio/media/video/host/*.kt "$src/test/kotlin/studio/media/video/FrameClockTest.kt"
"${jvm[@]}" -cp "$out/classes:$cp" org.junit.runner.JUnitCore studio.media.video.FrameClockTest
