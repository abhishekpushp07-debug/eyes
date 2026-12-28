#!/usr/bin/env bash
set -euo pipefail
here="$(realpath "$(dirname "$0")")"
lib="$(realpath "${1:-$here/../../lib}")"
cd "$here"
out="${OUT:-$PWD/build}"
mkdir -p "$out"
java=(java -Xmx300m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -XX:-UsePerfData -Djava.io.tmpdir="$out")
cp="$lib/kotlin-stdlib-2.5.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
sha256sum src/main/kotlin/studio/apps/chat/answer/DetailsAnswer.kt src/test/kotlin/studio/apps/chat/DetailsAnswerTest.kt
"${java[@]}" -version
"${java[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror \
    -classpath "$cp" src/main/kotlin src/test/kotlin -d "$out/test.jar"
"${java[@]}" -cp "$out/test.jar:$cp" org.junit.runner.JUnitCore studio.apps.chat.DetailsAnswerTest
