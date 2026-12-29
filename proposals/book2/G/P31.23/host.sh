#!/usr/bin/env bash
set -euo pipefail
lib=$(realpath "${1:?compiler library directory}")
core=$(realpath "${2:?serialization core jar}")
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp="$lib/kotlin-stdlib-2.5.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar:$core"
java=(java -Xmx300m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -XX:-UsePerfData)
compiler=("${java[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror)
"${compiler[@]}" -classpath "$cp" ../P31.02/src/main/kotlin -d "$out/model.jar"
"${compiler[@]}" -classpath "$out/model.jar:$cp" ../P31.{05,07,09,10}/src/main/kotlin src bridge host/src -d "$out/test.jar"
"${java[@]}" -cp "$out/test.jar:$out/model.jar:$cp" org.junit.runner.JUnitCore \
    studio.apps.files.PapersA11yTest studio.apps.files.DetailsReaderTest studio.apps.files.PaperReadingHostTest
