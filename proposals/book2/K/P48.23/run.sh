#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?Pass the existing Kotlin, coroutines and JUnit jar directory}" && pwd)
mkdir "${2:?Pass a fresh output directory}"
out=$(cd "$2" && pwd)
model=$(cd "${3:?Pass the model output directory from P48.13}" && pwd)
jars=("$lib"/*.jar)
cp=$(IFS=:; echo "${jars[*]}")
jvm=(java -XX:-UsePerfData -Djava.io.tmpdir="$out" -XX:ActiveProcessorCount=2
     -Xmx270m -XX:+UseSerialGC -XX:TieredStopAtLevel=1)
compiler=("${jvm[@]}" -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler
          -Werror -no-stdlib -no-reflect -jvm-target 17)
"${compiler[@]}" -classpath "$model:$lib/kotlin-stdlib-2.5.0.jar" -Xexplicit-api=strict \
    -d "$out/sim" "$root/sim/src/main"
"${compiler[@]}" -classpath "$out/sim:$model:$cp" -Xfriend-paths="$out/sim" -d "$out/test" \
    "$root/sim/src/test" "$root/verification" \
    "$root/../P48.13/engine/src/main/kotlin/studio/engine/vm/Targets.kt" \
    "$root/../P48.14/script/compiler/src/main/kotlin/studio/script/compiler/bind/TimeBinding.kt"
"${jvm[@]}" -cp "$out/test:$out/sim:$model:$cp" org.junit.runner.JUnitCore \
    studio.sim.moves.ClipMovesTest verification.ClipBindingMovesTest
