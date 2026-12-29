#!/usr/bin/env bash
set -euo pipefail
lib=$(realpath "${1:?compiler library directory}")
core=$(realpath "${2:?serialization core jar}")
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp="$lib/kotlin-stdlib-2.5.0.jar:$core"
java=(java -Xmx320m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -XX:-UsePerfData
    -Djava.io.tmpdir="$out")
compiler=("${java[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler
    -no-stdlib -no-reflect -jvm-target 17 -Werror -Xexplicit-api=strict)
model=../P31.02/src/main/kotlin
files=(../P31.{05,07}/src/main/kotlin src/main/kotlin)
find "$model" "${files[@]}" src/test/kotlin -name '*.kt' -print0 | sort -z | xargs -0 sha256sum > "$out/source.sha256"
"${compiler[@]}" -classpath "$cp" "$model" -d "$out/model.jar"
cp="$out/model.jar:$cp:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
"${compiler[@]}" -classpath "$cp" "${files[@]}" src/test/kotlin -d "$out/files.jar"
java -cp "$out/files.jar:$cp" org.junit.runner.JUnitCore studio.apps.files.PageCacheTest
sha256sum --check --quiet "$out/source.sha256"
