#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?Pass the existing Kotlin, coroutines and JUnit jar directory}" && pwd)
mkdir "${2:?Pass a fresh output directory}"
out=$(cd "$2" && pwd)
model=$(cd "${3:?Pass the model output directory from P48.13}" && pwd)
media=$root/../P48.03/media/video/src/main/kotlin/studio/media/video
viewer=$root/../P48.11/apps/evidence/src/main/kotlin/studio/apps/evidence/clip
strip=$root/../P48.12/apps/evidence/src/main/kotlin/studio/apps/evidence/clip
jars=("$lib"/*.jar)
cp=$(IFS=:; echo "${jars[*]}")
jvm=(java -XX:-UsePerfData -Djava.io.tmpdir="$out" -XX:ActiveProcessorCount=2
     -Xmx270m -XX:+UseSerialGC -XX:TieredStopAtLevel=1)
compiler=("${jvm[@]}" -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler
          -Werror -no-stdlib -no-reflect -jvm-target 17)
printf '%s\n' 'package android.view' 'class Surface' > "$out/Surface.kt"
"${compiler[@]}" -classpath "$model:$cp" -d "$out/media" "$out/Surface.kt" "$media"/{api,fake}/*.kt
"${compiler[@]}" -classpath "$out/media:$model:$cp" -d "$out/classes" "$viewer"/*.kt \
    "$strip"/{FilmStrip,StepControls}.kt "$root/apps/evidence/src"
"${jvm[@]}" -cp "$out/classes:$out/media:$model:$cp" org.junit.runner.JUnitCore studio.apps.evidence.ClipAnswerTest
