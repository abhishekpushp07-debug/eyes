#!/usr/bin/env bash
set -euo pipefail
lib=$(realpath "$1")
kernel=$(realpath "$2")
index=$(realpath "$3")
serialization=$(realpath "$4")
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp="$lib/kotlin-stdlib-2.5.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar:$serialization"
java -Xmx320m -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -cp "$lib/*" \
    org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror \
    -classpath "$cp" "$kernel"/{StoryTime,SourceRef,Problem,Outcome,Ids,Fold}.kt "$index" \
    script/model/src/main/kotlin engine/src/main/kotlin engine/src/test/kotlin -d "$out/tests.jar"
java -cp "$out/tests.jar:$cp" org.junit.runner.JUnitCore studio.engine.DateTokensTest
java -Xmx256m -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -cp "$lib/*" \
    org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror \
    -classpath "$out/tests.jar:$cp" -module-name client client -d "$out/client.jar"
java -cp "$out/client.jar:$out/tests.jar:$cp" org.junit.runner.JUnitCore studio.searchclient.RevealedDateTest
