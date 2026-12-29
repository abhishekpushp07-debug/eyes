#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?Pass existing Kotlin and JUnit jars directory}" && pwd)
mkdir "${2:?Pass a fresh output directory}"
out=$(cd "$2" && pwd)
src=$here/app/src
jars=$(printf '%s:' "$lib"/*.jar)
jvm=(java -XX:-UsePerfData -Djava.io.tmpdir="$out" -XX:ActiveProcessorCount=2
    -Xmx270m -XX:+UseSerialGC -XX:TieredStopAtLevel=1)
"${jvm[@]}" -cp "${jars%:}" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
    -Werror -no-reflect -no-stdlib -jvm-target 17 -classpath "${jars%:}" -d "$out/classes" \
    "$src/debug/kotlin/studio/app/dev/HotReload.kt" "$src/test/kotlin/studio/app/HotReloadTest.kt"
"${jvm[@]}" -cp "$out/classes:${jars%:}" org.junit.runner.JUnitCore studio.app.HotReloadTest
