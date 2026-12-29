#!/usr/bin/env bash
set -euo pipefail
lib=$(realpath "$1")
base=$(realpath "${2:-$(dirname "$0")/..}")
linker=$(realpath "${3:-$base/P32.06}")
binding=$(realpath "${4:-$base/P32.07}")
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp="$lib/kotlin-stdlib-2.5.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
java -Xmx320m -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -cp "$lib/*" \
    org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror \
    -classpath "$cp" "$base/P26.08/src/main/kotlin/studio/surfaces/cross/GatherBoard.kt" \
    "$base/P32.03/surfaces/src/main/kotlin/studio/surfaces/tool/PictureRows.kt" \
    "$base/P26.11/script/model/src/main/kotlin" "$base/P26.11/script/compiler/src/main/kotlin" \
    "$linker/src/main/kotlin" "$binding/src/main/kotlin" \
    surfaces/src script/compiler/src -d "$out/tests.jar"
java -cp "$out/tests.jar:$cp" org.junit.runner.JUnitCore \
    studio.surfaces.LinkerCarryTest studio.script.compiler.ContinuesBindingTest
