#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?Pass the existing Kotlin, coroutines and JUnit jar directory}" && pwd)
mkdir "${2:?Pass a fresh output directory}"
out=$(cd "$2" && pwd)
model=$(cd "${3:?Pass the model output directory from P48.13}" && pwd)
k=$root/..
tier=$k/P47.02/platform/src/main/kotlin/studio/platform/device/DeviceTierProbe.kt
memory=$k/P47.05/platform/src/main/kotlin/studio/platform/memory
viewer=apps/evidence/src/main/kotlin/studio/apps/evidence/clip
jars=("$lib"/*.jar)
cp=$(IFS=:; echo "${jars[*]}")
jvm=(java -XX:-UsePerfData -Djava.io.tmpdir="$out" -XX:ActiveProcessorCount=2
     -Xmx270m -XX:+UseSerialGC -XX:TieredStopAtLevel=1)
compiler=("${jvm[@]}" -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler
          -Werror -no-stdlib -no-reflect -jvm-target 17)
printf '%s\n' 'package android.view' 'class Surface' > "$out/Surface.kt"
sed -n -e '/^package /p' -e '/^public enum class DeviceTier/,/^}/p' "$tier" > "$out/DeviceTier.kt"
"${compiler[@]}" -classpath "$model:$cp" -d "$out/media" "$out"/*.kt "$memory"/*.kt \
    "$k"/P48.{03,04}/media/video/src/main "$root/media/video/src/main"
# Cross-pocket fixtures stay outside the media production compilation.
"${compiler[@]}" -classpath "$out/media:$model:$cp" -Xfriend-paths="$out/media" -d "$out/tests" \
    "$k"/P48.{03,04}/media/video/src/test "$root/media/video/src/test" \
    "$k/P48.11/$viewer" "$k/P48.12/$viewer"/{FilmStrip,StepControls}.kt \
    "$k/P48.15/apps/evidence/src" "$k/P48.13/engine/src/main/kotlin/studio/engine/vm/Targets.kt" \
    "$k/P48.14/script/compiler/src/main/kotlin/studio/script/compiler/bind/TimeBinding.kt"
"${jvm[@]}" -cp "$out/tests:$out/media:$model:$cp" org.junit.runner.JUnitCore \
    studio.media.video.{ClipPolicyTest,ClipFaultsTest,FakeVideoEngineTest,DecoderLeaseTest} \
    studio.apps.evidence.ClipAnswerTest
