#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
tech=$(cd "$1" && pwd)
lib=$(cd "$2" && pwd)
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
python3 "$here/prepare.py" "$tech" "$out/host"
(cd "$out/host" && LC_ALL=C sha256sum *.kt | sha256sum) | grep -F '6922838a8920ee3a85460839c85594db9b38eed2a26cb9fd89e01e9b5a071dc8'
jars=("$lib"/*.jar)
cp=$(IFS=:; echo "${jars[*]}")
jvm=(java -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=1 -Xmx360m
    -XX:-UsePerfData -Djava.awt.headless=true -Djava.io.tmpdir="$out")
"${jvm[@]}" -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect \
    -jvm-target 17 -classpath "$cp" -d "$out/classes" "$out"/host/*.kt \
    "$here"/../../P33.06/{Streams,StreamCue}.kt "$here"/../StreamBinding.kt "$here"/{ResolvedStream,ResolvedStreamTest}.kt
run=("${jvm[@]}" -cp "$out/classes:$cp")
test=(org.junit.runner.JUnitCore studio.script.compiler.bind.ResolvedStreamTest)
if [[ "${3:-}" == --legacy ]]; then
    "${run[@]}" -DreplayOriginalIndices=true "${test[@]}"
else
    "${run[@]}" "${test[@]}" | tee "$out/junit.log"
    grep -Fxq 'OK (3 tests)' "$out/junit.log"
fi
