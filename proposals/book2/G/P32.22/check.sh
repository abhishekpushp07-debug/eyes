#!/usr/bin/env bash
set -euo pipefail
lib="$(realpath "${1:?compiler library directory}")"
base="$(realpath "${2:-$(dirname "$0")/..}")"
g2="$(realpath "${3:-$(dirname "$0")/..}")"
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
sources=(
    src/main/kotlin
    "$base/P26.08/src/main/kotlin/studio/surfaces/cross/GatherBoard.kt"
    "$base/P26.23/src/main/kotlin/studio/surfaces/ReadingSemantics.kt"
    "$base/P32.03/surfaces/src/main/kotlin/studio/surfaces/tool/PictureRows.kt"
    "$base/P32.04/src/main/kotlin"
    "$base/P32.06/src/main/kotlin"
    "$base/P32.08/surfaces/src/main/kotlin"
    "$g2/P32.11/src/main/kotlin"
)
cp="$lib/kotlin-stdlib-2.5.0.jar"
java=(java -Xmx300m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -XX:-UsePerfData)
find "${sources[@]}" src/test/kotlin -name '*.kt' -print0 | sort -z | xargs -0 sha256sum > "$out/source.sha256"
compiler=("${java[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror -jvm-target 17)
"${compiler[@]}" -module-name surfaces -Xexplicit-api=strict -classpath "$cp" "${sources[@]}" -d "$out/surfaces.jar"
cp="$out/surfaces.jar:$cp:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
"${compiler[@]}" -Xfriend-paths="$out/surfaces.jar" -classpath "$cp" src/test/kotlin -d "$out/test.jar"
"${java[@]}" -cp "$out/test.jar:$cp" org.junit.runner.JUnitCore studio.surfaces.ForensicsA11yTest
sha256sum --check "$out/source.sha256"
