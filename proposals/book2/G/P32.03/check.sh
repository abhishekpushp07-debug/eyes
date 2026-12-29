#!/usr/bin/env bash
set -euo pipefail
lib=$(realpath "$1")
core=$(realpath "$2")
base=$(realpath "${3:-$(dirname "$0")/..}")
cd "$(dirname "$0")"
out=$(mktemp -d "${OUT:-${TMPDIR:-/tmp}}/picture-rows.XXXXXXXX")
trap 'rm -rf "$out"' EXIT
java=(java -Xmx300m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1
    -XX:-UsePerfData -Djava.io.tmpdir="$out")
compiler=("${java[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect
    -jvm-target 17 -Werror -Xexplicit-api=strict)
std="$lib/kotlin-stdlib-2.5.0.jar"
tests="$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
"${compiler[@]}" -module-name surfaces -classpath "$std" surfaces/src/main/kotlin \
    "$base/P26.08/src/main/kotlin/studio/surfaces/cross/GatherBoard.kt" \
    "$base/P32.04/src/main/kotlin/studio/surfaces/clock/ClockModel.kt" \
    "$base/P32.06/src/main/kotlin" -d "$out/surfaces.jar"
"${compiler[@]}" -module-name fixtures -classpath "$out/surfaces.jar:$std:$core:$tests" \
    -Xfriend-paths="$out/surfaces.jar" "$base"/P31.{02,05,07,10}/src/main/kotlin surfaces/src/test/kotlin \
    -d "$out/fixtures.jar"
"${java[@]}" -cp "$out/fixtures.jar:$out/surfaces.jar:$std:$core:$tests" \
    org.junit.runner.JUnitCore studio.surfaces.PictureRowsTest
"${compiler[@]}" -module-name compiler -classpath "$std:$core:$tests" \
    "$base/P26.11/script/model/src/main/kotlin" \
    "$base/P26.11/script/compiler/src/main/kotlin/studio/script/compiler/bind/ForeseenBinding.kt" \
    "$base/P31.14/src/main/kotlin/studio/script/compiler/bind/AimBinding.kt" \
    script/compiler/src -d "$out/compiler.jar"
"${java[@]}" -cp "$out/compiler.jar:$std:$core:$tests" org.junit.runner.JUnitCore studio.script.compiler.PinAimTest
