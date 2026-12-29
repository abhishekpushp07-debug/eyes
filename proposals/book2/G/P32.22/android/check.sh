#!/usr/bin/env bash
set -euo pipefail
lib="$(realpath "${1:?compiler library directory}")"
host="$(realpath "${2:?offline Android host directory}")"
base="$(realpath "${3:-$(dirname "$0")/../..}")"
g2="$(realpath "${4:-$base}")"
cd "$(dirname "$0")"
out=$(mktemp -d "${OUT:-${TMPDIR:-/tmp}}/forensics.XXXXXXXX")
trap 'rm -rf "$out"' EXIT
sources=(
    ../src/main/kotlin src/main/kotlin src/test/kotlin
    "$base/P26.08/src/main/kotlin/studio/surfaces/cross/GatherBoard.kt"
    "$base/P26.23/src/main/kotlin/studio/surfaces/ReadingSemantics.kt"
    "$base/P32.03/surfaces/src/main/kotlin/studio/surfaces/tool/PictureRows.kt"
    "$base/P32.04/src/main/kotlin"
    "$base/P32.06/src/main/kotlin"
    "$base/P32.08/surfaces/src/main/kotlin"
    "$g2/P32.11/src/main/kotlin"
)
find "${sources[@]}" -name '*.kt' -print0 | sort -z | xargs -0 sha256sum > "$out/source.sha256"
java=(java -Xmx512m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -XX:-UsePerfData
    -Djava.io.tmpdir="$out")
cp=$(printf '%s:' "$host"/lib/*.jar "$host"/plain/*.jar)
plugin="$host/kotlinc/kotlin-compose-compiler-plugin-embeddable-2.5.0.jar"
"${java[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 \
    -Werror -Xexplicit-api=strict -Xplugin="$plugin" -classpath "${cp%:}" "${sources[@]}" -d "$out/test.jar"
"${java[@]}" -Drobolectric.offline=true -Drobolectric.dependency.dir="$host/sdk" \
    -cp "$out/test.jar:${cp%:}" org.junit.runner.JUnitCore studio.surfaces.ForensicsScreenTest
sha256sum --check "$out/source.sha256"
