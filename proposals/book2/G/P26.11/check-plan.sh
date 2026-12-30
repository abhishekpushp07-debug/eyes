#!/usr/bin/env bash
# Run with bash check-plan.sh DIR containing the Kotlin 2.5.0 compiler jars, JUnit 4.13.2 and Hamcrest 1.3.
set -euo pipefail
lib=$(realpath "$1")
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp="$lib/kotlin-stdlib-2.5.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
java -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
    -no-stdlib -no-reflect -jvm-target 17 -Werror -classpath "$cp" \
    script/model/src/main/kotlin/studio/script/model/ir/ForeseenIssue.kt \
    script/compiler/src/main/kotlin/studio/script/compiler/bind/ForeseenBinding.kt \
    engine/src/main/kotlin/studio/engine/vm/Foreseen.kt \
    engine/src/test/kotlin/studio/engine/ForeseenTest.kt -d "$out/classes"
java -cp "$out/classes:$cp" org.junit.runner.JUnitCore studio.engine.ForeseenTest
