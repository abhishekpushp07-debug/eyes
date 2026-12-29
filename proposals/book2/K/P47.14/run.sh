#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?Pass a directory of existing Kotlin and JUnit jars}" && pwd)
mkdir "${2:?Pass a fresh output directory}"
out=$(cd "$2" && pwd)
purity=${3:?Pass the technical pin CheckPurityTask.kt}
src="$root/app/src"
task="$root/build-logic/convention/src/main/kotlin/CheckNoWakeLocksTask.kt"
# Model the two visibility changes in a disposable source, preserving the pinned implementation.
sed -n '/^private val codeToken =/,/^private val engineName =/{
    /^private val engineName =/d
    s/^private class KotlinCode(/internal class KotlinCode(/
    s/^private fun lineAt(/internal fun lineAt(/
    p
}' "$purity" > "$out/Lexer.kt"
sed -n '/^private val wakeApi =/,$p' "$task" > "$out/WakePolicy.kt"
jars=$(printf '%s:' "$lib"/*.jar)
jvm=(java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:+UseSerialGC -XX:TieredStopAtLevel=1
    -Xmx280m -Djava.io.tmpdir="$out")
"${jvm[@]}" -cp "${jars%:}" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect \
    -jvm-target 17 -classpath "${jars%:}" -d "$out/classes" \
    "$src/main/kotlin/studio/app/debug/StallDetector.kt" "$src/test/kotlin/studio/app/StallDetectorTest.kt" \
    "$out/Lexer.kt" "$out/WakePolicy.kt" "$root/verification/WakeLockPolicyTest.kt"
"${jvm[@]}" -cp "$out/classes:${jars%:}" org.junit.runner.JUnitCore studio.app.StallDetectorTest WakeLockPolicyTest
