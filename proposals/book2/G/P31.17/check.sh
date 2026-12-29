#!/usr/bin/env bash
set -euo pipefail
lib="$(realpath "$1")"
if [[ -n ${2:-} ]]; then core="$(realpath "$2")"; fi
cd "$(dirname "$0")"
build="${OUT:-build}"
mkdir -p "$build"
build="$(realpath "$build")"
java=(java -Xmx300m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -XX:-UsePerfData
    -Djava.io.tmpdir="$build")
cp="$lib/kotlin-stdlib-2.5.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
compiler=("${java[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror
    -no-stdlib -no-reflect -jvm-target 17 -Xexplicit-api=strict)
sources=(src)
tests=(studio.apps.evidence.PaperPinTest)
if [[ -n ${2:-} ]]; then
    sources+=(../P31.{02,05,06}/src/main/kotlin app/src)
    tests+=(studio.app.PaperCardsTest)
fi
find "${sources[@]}" -name '*.kt' -print0 | sort -z | xargs -0 sha256sum > "$build/source.sha256"
"${java[@]}" -version
"${compiler[@]}" -classpath "$cp" -d "$build/paper.jar" src/main/kotlin src/test/kotlin
if [[ -n ${2:-} ]]; then
    cp="$cp:$core"
    "${compiler[@]}" -classpath "$cp" -d "$build/model.jar" ../P31.02/src/main/kotlin
    cp="$cp:$build/model.jar"
    "${compiler[@]}" -classpath "$cp" -d "$build/files.jar" ../P31.{05,06}/src/main/kotlin
    cp="$cp:$build/files.jar:$build/paper.jar"
    "${compiler[@]}" -classpath "$cp" -d "$build/app.jar" app/src
    cp="$cp:$build/app.jar"
else
    cp="$cp:$build/paper.jar"
fi
"${java[@]}" -cp "$cp" org.junit.runner.JUnitCore "${tests[@]}"
sha256sum --quiet --check "$build/source.sha256"
