#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?Pass the directory of existing Kotlin and JUnit jars}" && pwd)
mkdir "${2:?Pass a fresh output directory}"
out=$(cd "$2" && pwd)
other=${3:-"$root/.."}
src=$root/media/video/src
clip=$other/P48.03/media/video/src/main/kotlin/studio/media/video
memory=$other/P47.05/platform/src/main/kotlin/studio/platform/memory
jars=("$lib"/*.jar)
cp=$(IFS=:; echo "${jars[*]}")
jvm=(java -XX:-UsePerfData -Djava.io.tmpdir="$out" -Xmx256m -XX:+UseSerialGC -XX:TieredStopAtLevel=1)
printf '%s\n' 'package android.view' 'class Surface' > "$out/Surface.kt"
printf '%s\n' 'package studio.kernel' '@JvmInline value class AssetId(val value: String)' > "$out/AssetId.kt"
printf '%s\n' 'package studio.platform.device' \
    'enum class DeviceTier { Lite, Floor, Mid, Reference }' > "$out/DeviceTier.kt"
"${jvm[@]}" -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect \
    -jvm-target 17 -classpath "$cp" -d "$out/classes" "$out"/*.kt "$clip"/{api,fake}/*.kt "$memory"/*.kt \
    "$src"/main/kotlin/studio/media/video/host/*.kt "$src/test/kotlin/studio/media/video/DecoderLeaseTest.kt"
"${jvm[@]}" -cp "$out/classes:$cp" org.junit.runner.JUnitCore studio.media.video.DecoderLeaseTest
