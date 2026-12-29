#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?Pass the existing Kotlin and JUnit jar directory}" && pwd)
mkdir "${2:?Pass a fresh output directory}"
out=$(cd "$2" && pwd)
src="$root/render/fx/src"
# Only the old UI label enum used by the pinned governor.
printf '%s\n' 'package studio.ui.kit.effects' \
    'public enum class DeviceTier { LOW, STANDARD, HIGH }' > "$out/UiTier.kt"
cp="$lib/kotlin-stdlib-2.5.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
jvm=(java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:+UseSerialGC -XX:TieredStopAtLevel=1
    -Xmx280m -Djava.io.tmpdir="$out")
"${jvm[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect \
    -jvm-target 17 -classpath "$cp" -d "$out/classes" "$out/UiTier.kt" \
    "${3:?Pass the Book 1 Governor.kt path}" \
    "$src/main/kotlin/studio/render/fx/lite/LiteMode.kt" \
    "$src/test/kotlin/studio/render/fx/LiteModeTest.kt"
"${jvm[@]}" -cp "$out/classes:$cp" org.junit.runner.JUnitCore studio.render.fx.LiteModeTest
