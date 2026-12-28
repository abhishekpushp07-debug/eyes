#!/usr/bin/env bash
set -euo pipefail
lib="$(realpath "$1")"
cd "$(dirname "$0")"
build="${OUT:-build}"
mkdir -p "$build"
build="$(realpath "$build")"
compiler=(java -Xmx270m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -XX:-UsePerfData -Djava.io.tmpdir="$build")
std="$lib/kotlin-stdlib-2.5.0.jar"
junit="$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
find src -name '*.kt' -print0 | sort -z | xargs -0 sha256sum
"${compiler[@]}" -version
"${compiler[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17 -classpath "$std:$junit" -d "$build/paper.jar" src/main/kotlin src/test/kotlin
"${compiler[@]}" -cp "$build/paper.jar:$std:$junit" org.junit.runner.JUnitCore studio.apps.evidence.PaperPinTest
