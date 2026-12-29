#!/usr/bin/env bash
set -euo pipefail
lib=$(realpath "${1:?Kotlin library directory}")
host=$(realpath "${2:?offline Android host directory}")
cd "$(dirname "$0")"
out=$(mktemp -d "${OUT:-${TMPDIR:-/tmp}}/loupe.XXXXXXXX")
trap 'rm -rf "$out"' EXIT
java=(java -Xmx512m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -XX:-UsePerfData
    -Djava.io.tmpdir="$out")
cp=$(printf '%s:' "$host"/lib/*.jar "$host"/plain/*.jar)
plugin="$host/kotlinc/kotlin-compose-compiler-plugin-embeddable-2.5.0.jar"
"${java[@]}" -version
"${java[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 \
    -Werror -Xexplicit-api=strict -Xplugin="$plugin" -classpath "${cp%:}" \
    ../src/main/kotlin src/main/kotlin src/test/kotlin -d "$out/test.jar"
"${java[@]}" -Drobolectric.offline=true -Drobolectric.dependency.dir="$host/sdk" -Drobolectric.graphicsMode=NATIVE \
    -cp "$out/test.jar:${cp%:}" org.junit.runner.JUnitCore studio.surfaces.LoupeShotsTest
