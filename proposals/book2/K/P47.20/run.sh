#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?Pass the existing Kotlin and JUnit jars directory}" && pwd)
mkdir "${2:?Pass a fresh output directory}"
out=$(cd "$2" && pwd)
task=${3:?Pass the technical pin SizeReportTask.kt}
sed -n '/^internal fun maximumDownload(/,/^}/p; /^internal data class SizeEntry(/,/^}/p' "$task" > "$out/Pinned.kt"
jars=$(printf '%s:' "$lib"/*.jar)
jvm=(java -XX:-UsePerfData -XX:ActiveProcessorCount=1 -XX:+UseSerialGC -XX:TieredStopAtLevel=1
    -Xmx250m -Djava.io.tmpdir="$out")
"${jvm[@]}" -cp "${jars%:}" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect \
    -jvm-target 17 -classpath "${jars%:}" -d "$out/classes" "$out/Pinned.kt" \
    "$root/build-logic/convention/src/main/kotlin/SizeReportTask.kt" "$root/verification/Arm64TrialTest.kt"
"${jvm[@]}" -cp "$out/classes:${jars%:}" org.junit.runner.JUnitCore Arm64TrialTest
