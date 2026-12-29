#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?Pass a directory of existing Kotlin and JUnit jars}" && pwd)
mkdir "${2:?Pass a fresh output directory}"
out=$(cd "$2" && pwd)
src="$root/media/src"
memory="$root/../P47.05/platform/src/main/kotlin/studio/platform/memory"
printf '%s\n' 'package studio.platform.device' \
    'public enum class DeviceTier { Lite, Floor, Mid, Reference }' > "$out/DeviceTier.kt"
# Stand-ins for the data declarations from P23.02.
cat > "$out/CueTypes.kt" <<'KOTLIN'
package studio.media.audio
internal data class CueAsset(val id: String, val file: String, val decodedBytes: Long, val gain: Float = 1f)
internal enum class CueIssue { DECODE_LIMIT, LOAD_FAILED, NOT_READY }
KOTLIN
jars=$(printf '%s:' "$lib"/*.jar)
jvm=(java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:+UseSerialGC -XX:TieredStopAtLevel=1
    -Xmx280m -Djava.io.tmpdir="$out")
"${jvm[@]}" -cp "${jars%:}" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect \
    -jvm-target 17 -classpath "${jars%:}" -d "$out/classes" "$out/DeviceTier.kt" "$out/CueTypes.kt" \
    "$memory/Pool.kt" "$memory/MemoryBudget.kt" "$src/main/kotlin/studio/media/audio/AudioBudget.kt" \
    "$src/test/kotlin/studio/media/AudioBudgetTest.kt"
"${jvm[@]}" -cp "$out/classes:${jars%:}" org.junit.runner.JUnitCore studio.media.AudioBudgetTest
