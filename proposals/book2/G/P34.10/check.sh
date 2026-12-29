#!/usr/bin/env bash
set -euo pipefail
lib=$(realpath "$1")
papers=$(realpath "${2:-$(dirname "$0")/../P31.17}")
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp="$lib/kotlin-stdlib-2.5.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
java -Xmx300m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -cp "$lib/*" \
    org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror \
    -classpath "$cp" "$papers/src/main/kotlin" ../P26.08/src/main/kotlin src host/src -d "$out/tests.jar"
java -cp "$out/tests.jar:$cp" org.junit.runner.JUnitCore \
    studio.apps.evidence.StackPinTest studio.apps.evidence.StackPinShotsTest studio.surfaces.StackBoardTest
