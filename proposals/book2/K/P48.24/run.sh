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
driver="$root/tools/device/bench-clips.sh"
bash -n "$driver"
bash "$driver" --dry-run >"$out/plan"
for args in '' '--go' '--dry-run extra'; do
    if bash "$driver" $args >"$out/invalid" 2>&1; then exit 1; else test "$?" = 2; fi
done
"${compiler[@]}" -classpath "$lib/kotlin-stdlib-2.5.0.jar" -Xexplicit-api=strict \
    -d "$out/bench" "$root/benchmark/src/androidTest/kotlin"
"${compiler[@]}" -classpath "$out/bench:$cp" -Xfriend-paths="$out/bench" \
    -d "$out/test" "$root/verification" "$root/../P48.21/app/src/main/kotlin"
"${jvm[@]}" -Dplan="$out/plan" -cp "$out/test:$out/bench:$cp" org.junit.runner.JUnitCore \
    studio.benchmark.ClipBenchmarkTest
