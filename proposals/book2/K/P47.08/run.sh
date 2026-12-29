#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?Pass the folder with Kotlin and JUnit jars}" && pwd)
mkdir "${2:?Pass a fresh output directory}"
out=$(cd "$2" && pwd)
src="$root/app/src"
jars=$(printf '%s:' "$lib"/*.jar)
jvm=(java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:+UseSerialGC -XX:TieredStopAtLevel=1
    -Xmx280m -Djava.io.tmpdir="$out")
"${jvm[@]}" -cp "${jars%:}" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect \
    -jvm-target 17 -classpath "${jars%:}" -d "$out/classes" \
    "$src/main/kotlin/studio/app/startup/StartupPlan.kt" "$src/test/kotlin/studio/app/StartupPlanTest.kt"
"${jvm[@]}" -cp "$out/classes:${jars%:}" org.junit.runner.JUnitCore studio.app.StartupPlanTest
