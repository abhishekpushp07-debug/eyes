#!/usr/bin/env bash
set -euo pipefail
lib="$(realpath "${1:?compiler library directory}")"
geometry="$(realpath "${2:?ui-geometry jar}")"
cd "$(dirname "$0")"
out="${OUT:-$PWD/build}"
mkdir -p "$out"
java=(java -Xmx300m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -XX:-UsePerfData -Djava.io.tmpdir="$out")
cp="$lib/kotlin-stdlib-2.5.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar:$geometry"
sha256sum "$geometry" src/main/kotlin/studio/surfaces/tool/Loupe.kt src/test/kotlin/studio/surfaces/LoupeTest.kt
"${java[@]}" -version
"${java[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror \
    -classpath "$cp" src/main/kotlin src/test/kotlin -d "$out/test.jar"
"${java[@]}" -cp "$out/test.jar:$cp" org.junit.runner.JUnitCore studio.surfaces.LoupeTest
