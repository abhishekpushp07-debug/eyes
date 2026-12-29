#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?Pass the directory of existing Kotlin and JUnit jars}" && pwd)
mkdir "${2:?Pass a fresh output directory}"
out=$(cd "$2" && pwd)
src=$root/apps/evidence/src
media=$root/../P48.03/media/video/src/main/kotlin/studio/media/video
jars=("$lib"/*.jar)
cp=$(IFS=:; echo "${jars[*]}")
jvm=(java -XX:-UsePerfData -Djava.io.tmpdir="$out" -XX:ActiveProcessorCount=2 -Xmx270m -XX:+UseSerialGC
     -XX:TieredStopAtLevel=1)
printf '%s\n' 'package android.view' 'class Surface' > "$out/Surface.kt"
printf '%s\n' 'package studio.kernel' '@JvmInline value class AssetId(val value: String)' > "$out/AssetId.kt"
"${jvm[@]}" -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect \
    -jvm-target 17 -classpath "$cp" -d "$out/classes" "$out"/{Surface,AssetId}.kt "$media"/{api,fake}/*.kt \
    "$src"/main/kotlin/studio/apps/evidence/clip/*.kt "$src"/test/kotlin/studio/apps/evidence/ClipViewerTest.kt
"${jvm[@]}" -cp "$out/classes:$cp" org.junit.runner.JUnitCore studio.apps.evidence.ClipViewerTest
