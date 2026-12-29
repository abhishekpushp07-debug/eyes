#!/usr/bin/env bash
set -euo pipefail
lib="$(realpath "${1:?compiler library directory}")"
core="$(realpath "${2:?serialization-core jar}")"
kernel="$(realpath "${3:?kernel source directory}")"
cd "$(dirname "$0")"
model=../P31.02/src/main/kotlin
scan=../P31.07/src/main/kotlin/studio/apps/files/scan/ScanLines.kt
out="${OUT:-$PWD/build}"
mkdir -p "$out"
java=(java -Xmx300m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -XX:-UsePerfData -Djava.io.tmpdir="$out")
cp="$lib/kotlin-stdlib-2.5.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar:$core"
refs=("$kernel"/{StoryTime,Outcome,Problem,SourceRef}.kt)
sha256sum "${refs[@]}" "$model"/studio/script/model/ir/Document.kt "$scan" \
    src/main/kotlin/studio/apps/files/log/*.kt src/test/kotlin/studio/apps/files/*.kt
"${java[@]}" -version
compiler=("${java[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror)
"${compiler[@]}" -classpath "$cp" "${refs[@]}" "$model" -d "$out/input.jar"
"${compiler[@]}" -classpath "$out/input.jar:$cp" "$scan" src/main/kotlin src/test/kotlin -d "$out/test.jar"
"${java[@]}" -cp "$out/test.jar:$out/input.jar:$cp" org.junit.runner.JUnitCore studio.apps.files.TimeParseTest
