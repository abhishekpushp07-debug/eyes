#!/usr/bin/env bash
set -euo pipefail
lib=$(realpath "$1")
core=$(realpath "$2")
fold=$(realpath "$3")
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp="$core:$lib/kotlin-stdlib-2.5.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
java -XX:-UsePerfData -XX:+UseSerialGC -Xmx320m -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -cp "$lib/*" \
    org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror \
    -classpath "$cp" "$fold" "$(dirname "$fold")"/{Ids,Problem,Outcome,SourceRef}.kt ../P31.02/src/main/kotlin ../P31.03/src/main/kotlin ../P31.04/src/main/kotlin src/main/kotlin src/test/kotlin -d "$out/tests.jar"
java -cp "$out/tests.jar:$cp" org.junit.runner.JUnitCore studio.script.compiler.PinSourcesBindingTest
