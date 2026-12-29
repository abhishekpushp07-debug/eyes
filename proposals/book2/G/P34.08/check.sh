#!/usr/bin/env bash
set -euo pipefail
if [[ $# != 1 && $# != 4 ]]; then
    echo "usage: bash check.sh LIB [KERNEL INDEX SERIALIZATION]" >&2
    exit 2
fi
lib=$(realpath "$1")
if [[ $# == 4 ]]; then
    kernel=$(realpath "$2")
    index=$(realpath "$3")
    serialization=$(realpath "$4")
fi
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp="$lib/kotlin-stdlib-2.5.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
compiler=(java -Xmx280m -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -cp "$lib/*"
    org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror)
sources=(src/main/kotlin src/test/kotlin)
tests=(studio.surfaces.DaySearchTest studio.surfaces.DaySearchShotsTest)
if [[ $# == 4 ]]; then
    "${compiler[@]}" -module-name engine -classpath "$cp:$serialization" \
        "$kernel"/{StoryTime,SourceRef,Problem,Outcome,Ids,Fold}.kt "$index" \
        ../P34.07/{script/model,engine}/src/main/kotlin -d "$out/engine.jar"
    cp="$cp:$serialization:$out/engine.jar"
    sources+=(bridge/src/main/kotlin bridge/src/test/kotlin)
    tests+=(studio.surfaces.RevealedDatesTest)
fi
"${compiler[@]}" -module-name surfaces -classpath "$cp" "${sources[@]}" -d "$out/tests.jar"
java -cp "$out/tests.jar:$cp" org.junit.runner.JUnitCore "${tests[@]}"
