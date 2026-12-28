#!/usr/bin/env bash
set -euo pipefail
lib=$(realpath "$1")
cd "$(dirname "$0")"
build="${OUT:-build}"
mkdir -p "$build"
build="$(cd "$build" && pwd)"
cp="$lib/kotlin-stdlib-2.5.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
opts=(-Djava.io.tmpdir="$build" -Duser.home="$build" -XX:-UsePerfData -XX:TieredStopAtLevel=1 -Xmx280m -XX:+UseSerialGC -XX:ActiveProcessorCount=2)
find src -name '*.kt' -print0 | sort -z | xargs -0 sha256sum > "$build/source.sha256"
cat "$build/source.sha256"
java "${opts[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17 \
    -classpath "$cp" -d "$build/test.jar" src/main/kotlin src/test/kotlin
java "${opts[@]}" -cp "$build/test.jar:$cp" org.junit.runner.JUnitCore studio.apps.files.PapersA11yTest
sha256sum --check "$build/source.sha256"
