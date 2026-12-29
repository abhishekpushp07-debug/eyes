#!/usr/bin/env bash
set -euo pipefail
lib=$(realpath "$1")
core=$(realpath "$2")
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp="$lib/kotlin-stdlib-2.5.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar:$core"
java -Xmx320m -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -cp "$lib/*" \
    org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror \
    -classpath "$cp" ../P26.11/script/{model,compiler}/src/main/kotlin \
    ../P31.{02,05,07,10,14}/src/main/kotlin surfaces/src script/compiler/src -d "$out/tests.jar"
java -cp "$out/tests.jar:$cp" org.junit.runner.JUnitCore studio.surfaces.PictureRowsTest studio.script.compiler.PinAimTest
