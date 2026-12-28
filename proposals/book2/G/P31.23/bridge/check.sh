#!/usr/bin/env bash
set -euo pipefail
lib=$(realpath "$1")
core=$(realpath "$2")
cd "$(dirname "$0")"
out="${OUT:-../build/bridge}"
mkdir -p "$out"
out=$(realpath "$out")
sources=(
    ../../P31.02/src/main/kotlin/studio/script/model/ir/Document.kt
    ../../P31.09/src/main/kotlin/studio/apps/files/doc/DocDetails.kt
    ../src/main/kotlin/studio/apps/files/doc/PapersA11y.kt
    DetailsReaderTest.kt
)
sha256sum "${sources[@]}" > "$out/source.sha256"
cat "$out/source.sha256"
cp="$core:$lib/kotlin-stdlib-2.5.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
opts=(-Djava.io.tmpdir="$out" -Duser.home="$out" -XX:-UsePerfData -XX:TieredStopAtLevel=1 -Xmx300m -XX:+UseSerialGC -XX:ActiveProcessorCount=2)
java "${opts[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17 \
    -classpath "$cp" -d "$out/bridge.jar" "${sources[@]}"
java "${opts[@]}" -cp "$out/bridge.jar:$cp" org.junit.runner.JUnitCore studio.apps.files.DetailsReaderTest
sha256sum --check "$out/source.sha256"
