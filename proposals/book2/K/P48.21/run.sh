#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?existing Kotlin 2.5 and JUnit jars}" && pwd)
mkdir "${2:?fresh output path}"
out=$(cd "$2" && pwd)
jars=$(printf '%s:' "$lib"/*.jar)
cp=${jars%:}
jvm=(java -XX:-UsePerfData -Djava.io.tmpdir="$out" -XX:ActiveProcessorCount=2
     -Xmx250m -XX:+UseSerialGC -XX:TieredStopAtLevel=1)
"${jvm[@]}" -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect \
    -jvm-target 17 -classpath "$cp" -d "$out/classes" "$root/app/src"
"${jvm[@]}" -cp "$out/classes:$cp" org.junit.runner.JUnitCore studio.app.FilmGateTest
