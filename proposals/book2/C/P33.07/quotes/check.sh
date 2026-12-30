#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
tech=$(cd "$1" && pwd)
lib=$(cd "$2" && pwd)
pocket="$here/.."
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
python3 "$pocket/prepare_stream_host.py" "$tech" "$out/host"
jars=("$lib"/*.jar)
cp=$(IFS=:; echo "${jars[*]}")
jvm=(java -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=1 -Xmx360m
    -XX:-UsePerfData -Djava.awt.headless=true -Djava.io.tmpdir="$out")
"${jvm[@]}" -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect \
    -jvm-target 17 -classpath "$cp" -d "$out/classes" \
    "$out"/host/*.kt "$pocket"/../P33.06/{Streams,StreamCue}.kt \
    "$pocket"/{StreamBinding,StreamBindingTest}.kt "$here/StreamQuotesTest.kt"
"${jvm[@]}" -cp "$out/classes:$cp" studio.script.compiler.StreamBindingTestKt
"${jvm[@]}" -cp "$out/classes:$cp" org.junit.runner.JUnitCore studio.script.compiler.StreamQuotesTest \
    | tee "$out/junit.log"
grep -Fxq 'OK (4 tests)' "$out/junit.log"
