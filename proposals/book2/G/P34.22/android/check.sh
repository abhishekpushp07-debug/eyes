#!/usr/bin/env bash
set -euo pipefail
lib="$(realpath "${1:?compiler library directory}")"
host="$(realpath "${2:?offline Android host directory}")"
base="$(realpath "${3:-$(dirname "$0")/../..}")"
work="$(realpath "${4:-$base}")"
cd "$(dirname "$0")"
out=$(mktemp -d "${OUT:-${TMPDIR:-/tmp}}/case.XXXXXXXX")
trap 'rm -rf "$out"' EXIT
sources=(
    ../src/main/kotlin src/main/kotlin src/test/kotlin
    "$base/P26.08/src/main/kotlin/studio/surfaces/cross/GatherBoard.kt"
    "$base/P26.23/src/main/kotlin/studio/surfaces/ReadingSemantics.kt"
    "$base/P32.03/surfaces/src/main/kotlin/studio/surfaces/tool/PictureRows.kt"
    "$base/P32.04/src/main/kotlin"
    "$base/P32.06/src/main/kotlin"
    "$base/P32.08/surfaces/src/main/kotlin"
    "$work/P32.11/src/main/kotlin"
    "$work/P32.22/src/main/kotlin"
    "$work/P32.22/android/src/main/kotlin"
    "$work/P32.22/android/src/test/kotlin/studio/surfaces/MountedSemantics.kt"
    "$work"/{P34.01,P34.03,P34.05,P34.08}/src/main/kotlin
)
find "${sources[@]}" -name '*.kt' -print0 | sort -z | xargs -0 sha256sum > "$out/source.sha256"
java=(java -Xmx512m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -XX:-UsePerfData
    -Djava.io.tmpdir="$out")
cp=$(printf '%s:' "$host"/lib/*.jar "$host"/plain/*.jar)
plugin="$host/kotlinc/kotlin-compose-compiler-plugin-embeddable-2.5.0.jar"
"${java[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 \
    -Werror -Xexplicit-api=strict -Xplugin="$plugin" -classpath "${cp%:}" "${sources[@]}" -d "$out/test.jar"
"${java[@]}" -Drobolectric.offline=true -Drobolectric.dependency.dir="$host/sdk" \
    -cp "$out/test.jar:${cp%:}" org.junit.runner.JUnitCore studio.surfaces.CaseScreenTest
sha256sum --check "$out/source.sha256"
