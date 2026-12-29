#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
: "${JARS:?existing Kotlin and JUnit jars}" "${J_TASK:?absolute J39 P43.15 CheckStoryPathTask.kt path}"
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$JARS/kotlin-stdlib-2.5.0.jar:$JARS/junit-4.13.2.jar:$JARS/hamcrest-core-1.3.jar"
compile() {
    java -Xmx192m -XX:TieredStopAtLevel=1 -XX:+UseSerialGC -XX:ActiveProcessorCount=1 -XX:-UsePerfData \
      -cp "$JARS/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-reflect -no-stdlib -Werror -cp "$cp" "$@"
}
compile P45.02/script/compiler/src P45.13/script/compiler/src -d "$out/compiler.jar"
java -cp "$out/compiler.jar:$cp" org.junit.runner.JUnitCore studio.script.compiler.NothingElseForSaleTest
java -cp "$out/compiler.jar:$cp" studio.script.compiler.AccessBindingTest
compile "$J_TASK" P45.13/build-logic/convention/src/main P45.13/fixtures -d "$out/boundary.jar"
java -cp "$out/boundary.jar:$cp" PayBoundaryTest
java -Djava.io.tmpdir="$out" -cp "$out/boundary.jar:$cp" org.junit.runner.JUnitCore StoryPathComparison
