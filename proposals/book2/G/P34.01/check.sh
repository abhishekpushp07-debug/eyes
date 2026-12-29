#!/usr/bin/env bash
set -euo pipefail
lib=$(realpath "${1:?compiler library directory}")
base=$(realpath "${2:-$(dirname "$0")/..}")
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp="$lib/kotlin-stdlib-2.5.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
java=(java -Xmx300m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -XX:-UsePerfData)
"${java[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror \
    -classpath "$cp" "$base/P32.03/surfaces/src/main/kotlin/studio/surfaces/tool/PictureRows.kt" \
    "$base/P32.04/src/main/kotlin" src -d "$out/tests.jar"
"${java[@]}" -cp "$out/tests.jar:$cp" org.junit.runner.JUnitCore studio.surfaces.{RangeBarsTest,RangeBarsShotsTest}
