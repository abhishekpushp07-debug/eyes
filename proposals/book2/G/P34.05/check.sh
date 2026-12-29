#!/usr/bin/env bash
set -euo pipefail
lib=$(realpath "${1:?compiler library directory}")
base=$(realpath "${2:-$(dirname "$0")/..}")
here=$(realpath "${3:-$(dirname "$0")/..}")
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp="$lib/kotlin-stdlib-2.5.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
java=(java -Xmx300m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -XX:-UsePerfData)
"${java[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror \
    -classpath "$cp" "$base/P26.08/src/main/kotlin/studio/surfaces/cross/GatherBoard.kt" \
    "$here/P32.11/src/main/kotlin" src -d "$out/tests.jar"
"${java[@]}" -cp "$out/tests.jar:$cp" org.junit.runner.JUnitCore studio.surfaces.{CaseBoardTest,CaseBoardShotsTest}
