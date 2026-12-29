#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?Pass a directory of existing Kotlin and JUnit jars}" && pwd)
mkdir "${2:?Pass a fresh output directory}"
out=$(cd "$2" && pwd)
src="$root/../P47.13/ui/phone/src"
d=$(cd "${3:?Pass the D proposal directory containing P39.02, P39.10 and P39.11}" && pwd)
jars=$(printf '%s:' "$lib"/*.jar)
jvm=(java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:+UseSerialGC -XX:TieredStopAtLevel=1
    -Xmx280m -Djava.io.tmpdir="$out")
"${jvm[@]}" -cp "${jars%:}" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect \
    -jvm-target 17 -classpath "${jars%:}" -d "$out/classes" \
    "$d/P39.02/services/core/src/main" "$d/P39.10/ui/hub/src/main" "$d/P39.11/ui/hub/src" \
    "$root/harness/IdleRowTest.kt" \
    "$src/main/kotlin/studio/ui/phone/frame/FramePacing.kt" \
    "$src/test/kotlin/studio/ui/phone/FramePacingTest.kt" \
    "$root/ui/phone/src/test/kotlin/studio/ui/phone/IdleFramesTest.kt"
"${jvm[@]}" -cp "$out/classes:${jars%:}" org.junit.runner.JUnitCore studio.ui.phone.FramePacingTest \
    studio.ui.phone.IdleFramesTest studio.ui.phone.IdleRowTest studio.ui.hub.WaitingRowTest
