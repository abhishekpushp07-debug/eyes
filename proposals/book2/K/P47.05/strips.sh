#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?Existing Kotlin and JUnit jars}" && pwd)
mkdir "${2:?Fresh output directory}"
out=$(cd "$2" && pwd)
src="$root/platform/src"
jars=$(printf '%s:' "$lib"/*.jar)
jars=${jars%:}
jvm=(java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:+UseSerialGC -XX:TieredStopAtLevel=1
    -Xmx300m -Djava.io.tmpdir="$out")
printf '%s\n' 'package studio.platform.device' \
    'public enum class DeviceTier { Lite, Floor, Mid, Reference }' > "$out/DeviceTier.kt"
"${jvm[@]}" -cp "$jars" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect \
    -jvm-target 17 -classpath "$jars" -d "$out/classes" "$out/DeviceTier.kt" "$src" \
    "${3:?H35 P37.13 directory}/src/main/kotlin" "$root/harness/StripTest.kt"
"${jvm[@]}" -cp "$out/classes:$jars" org.junit.runner.JUnitCore studio.platform.MemoryBudgetTest StripTest
