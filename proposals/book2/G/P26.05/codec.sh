#!/usr/bin/env bash
set -euo pipefail
[[ $# == 2 ]] || exit 64
lib=$(realpath "$1")
base=$(realpath "$2")
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
while read -r blob path; do
    [[ $(git hash-object "$base/$path") == "$blob" ]] || { echo "Wrong reference $path"; exit 1; }
    mkdir -p "$out/src/$(dirname "$path")"
    cp "$base/$path" "$out/src/$path"
done < model.pins
for change in EpisodeReading.patch ReadingCodec.patch ReadingPins.patch; do
    patch -s --fuzz=0 -d "$out/src" -p1 < "$change"
done
cp=$(printf '%s:' "$lib"/{kotlin-stdlib-2.5.0,junit-4.13.2,hamcrest-core-1.3,kotlinx-serialization-{core,json}-jvm-1.13.0,kotlinx-collections-immutable-jvm-0.5.2}.jar)
java -Xmx820m -XX:ActiveProcessorCount=3 -XX:TieredStopAtLevel=1 -cp "$lib/*" \
    org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror \
    -Xplugin="$lib/kotlin-serialization-compiler-plugin-embeddable-2.5.0.jar" -classpath "${cp%:}" \
    "$out/src" script/model/src/main/kotlin codec -d "$out/tests.jar"
java -cp "$out/tests.jar:${cp%:}" org.junit.runner.JUnitCore studio.script.model.ir.ReadingWireTest
