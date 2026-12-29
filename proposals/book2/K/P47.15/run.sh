#!/usr/bin/env bash
set -euo pipefail
lib=$(cd "${1:?existing compiler and test jars}" && pwd)
mkdir "${2:?fresh output directory}"
out=$(cd "$2" && pwd)
cd "$(dirname "$0")"
jars=$(printf '%s:' "$lib"/*.jar)
jars=${jars%:}
jvm=(java -XX:-UsePerfData -Djava.io.tmpdir="$out" -XX:ActiveProcessorCount=2
    -Xmx270m -XX:+UseSerialGC -XX:TieredStopAtLevel=1)
"${jvm[@]}" -cp "$jars" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
    -Werror -no-reflect -no-stdlib -jvm-target 17 -classpath "$jars" -d "$out/classes" \
    tools/stress/StressWorkload.kt tools/stress/tests/StressWorkloadTest.kt
"${jvm[@]}" -cp "$out/classes:$jars" org.junit.runner.JUnitCore studio.stress.StressWorkloadTest
