#!/usr/bin/env bash
set -euo pipefail
lib="$(realpath "${1:?compiler library directory}")"
core="$(realpath "${2:?serialization-core jar}")"
viewer="$(realpath "${3:?Book 1 DocViewer.kt}")"
cd "$(dirname "$0")"
model=../P31.02/src/main/kotlin
layout=../P31.05/src/main/kotlin
scan=../P31.07/src/main/kotlin
out="${OUT:-$PWD/build}"
mkdir -p "$out"
java=(java -Xmx300m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -XX:-UsePerfData -Djava.io.tmpdir="$out")
cp="$lib/kotlin-stdlib-2.5.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar:$core"
sha256sum "$viewer" "$model"/studio/script/model/ir/Document.kt "$layout"/studio/apps/files/doc/*.kt \
    "$scan"/studio/apps/files/scan/*.kt src/main/kotlin/studio/apps/files/doc/*.kt src/test/kotlin/studio/apps/files/*.kt
"${java[@]}" -version
compiler=("${java[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror)
"${compiler[@]}" -classpath "$cp" "$model" -d "$out/model.jar"
"${compiler[@]}" -classpath "$out/model.jar:$cp" "$viewer" "$layout" "$scan" src/main/kotlin src/test/kotlin -d "$out/test.jar"
"${java[@]}" -cp "$out/test.jar:$out/model.jar:$cp" org.junit.runner.JUnitCore studio.apps.files.ReaderViewTest
