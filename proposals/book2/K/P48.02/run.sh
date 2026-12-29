#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?Pass the existing Kotlin, coroutines and JUnit jar directory}" && pwd)
mkdir "${2:?Pass a fresh output directory}"
out=$(cd "$2" && pwd)
jars=("$lib"/*.jar)
cp=$(IFS=:; echo "${jars[*]}")
jvm=(java -XX:-UsePerfData -Djava.io.tmpdir="$out" -XX:ActiveProcessorCount=2
     -Xmx270m -XX:+UseSerialGC -XX:TieredStopAtLevel=1)
compiler=("${jvm[@]}" -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler
          -Werror -no-stdlib -no-reflect -jvm-target 17)
"${compiler[@]}" -classpath "$lib/kotlin-stdlib-2.5.0.jar" -Xexplicit-api=strict \
    -d "$out/policy" "$root/build-logic/convention/src/main/kotlin"
"${compiler[@]}" -classpath "$out/policy:$cp" -Xfriend-paths="$out/policy" \
    -d "$out/test" "$root/verification"
"${jvm[@]}" -cp "$out/test:$out/policy:$cp" org.junit.runner.JUnitCore MediaBoundaryTest
