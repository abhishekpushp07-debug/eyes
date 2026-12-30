#!/usr/bin/env bash
# Run bash check-lines.sh LIB with P31.02 alongside. Tests typed binding only, without the wire codec.
# A decoded newline in the middle cell of a three-cell row must fail at its original page and block.
set -euo pipefail
lib=$(realpath "$1")
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
model=../P31.02/src/main/kotlin/studio/script/model/ir/Document.kt
sed -e '/^import kotlinx.serialization.Serializable$/d' -e '/^@Serializable$/d' "$model" > "$out/Document.kt"
cp="$lib/kotlin-stdlib-2.5.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
java -Xmx320m -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -cp "$lib/*" \
    org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror \
    -classpath "$cp" "$out/Document.kt" src/main/kotlin src/test/kotlin -d "$out/tests.jar"
java -cp "$out/tests.jar:$cp" org.junit.runner.JUnitCore studio.script.compiler.DocBindingV2Test
