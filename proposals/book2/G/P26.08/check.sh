#!/usr/bin/env bash
set -euo pipefail
here="$(realpath "$(dirname "$0")")"
lib="$(realpath "${1:-$here/../../lib}")"
sources=(src/main/kotlin src/test/kotlin)
tests=(studio.surfaces.{GatherBoardTest,PickerJournalTest,GatherTrayTest})
if [[ $# -ge 2 ]]; then
    drafts="$(realpath "$2")"
    (cd "$drafts" && sha256sum --check "$here/host/sources.sha256")
    while read -r hash path; do
        sources+=("$drafts/$path")
    done < "$here/host/sources.sha256"
    sources+=(host/src/test/kotlin)
    tests+=(studio.surfaces.PickerReplacementTest)
    sha256sum "$here/host/src/test/kotlin/studio/surfaces/PickerReplacementTest.kt"
fi
cd "$here"
out="${OUT:-$PWD/build}"
mkdir -p "$out"
java=(java -Xmx300m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -XX:-UsePerfData -Djava.io.tmpdir="$out")
cp="$lib/kotlin-stdlib-2.5.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
sha256sum src/main/kotlin/studio/surfaces/{cross/*,ReadingA11y}.kt src/test/kotlin/studio/surfaces/*Test.kt
"${java[@]}" -version
"${java[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror \
    -classpath "$cp" "${sources[@]}" -d "$out/test.jar"
"${java[@]}" -cp "$out/test.jar:$cp" org.junit.runner.JUnitCore "${tests[@]}"
