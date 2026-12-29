#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?Existing Kotlin 2.5.0 and JUnit 4.13.2 jars}" && pwd)
mkdir "${2:?Fresh output directory}"
out=$(cd "$2" && pwd)
jars=$(printf '%s:' "$lib"/*.jar)
jars=${jars%:}
jvm=(java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:+UseSerialGC -XX:TieredStopAtLevel=1
    -Xmx300m -Djava.io.tmpdir="$out")
compile=("${jvm[@]}" -cp "$jars" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler
    -Werror -no-stdlib -no-reflect -jvm-target 17)
cat > "$out/Activity.kt" <<'KOTLIN'
package android.app
class ActivityManager(private val bytes: Long, val isLowRamDevice: Boolean = false) {
    val memoryClass = 192
    var reads = 0
    class MemoryInfo { var totalMem = 0L }
    fun getMemoryInfo(info: MemoryInfo) {
        reads++
        info.totalMem = bytes
    }
}
KOTLIN
cat > "$out/Build.kt" <<'KOTLIN'
package android.os
object Build {
    object VERSION {
        val SDK_INT = 33
        val MEDIA_PERFORMANCE_CLASS = 33
    }
    object VERSION_CODES { const val S = 31 }
}
KOTLIN
cd "$root"
"${compile[@]}" -classpath "$jars" -d "$out/platform" "$out"/*.kt platform/src/main/kotlin platform/src/test/kotlin \
    ../P47.05/platform/src/main/kotlin/studio/platform/memory/{Pool,MemoryBudget}.kt
cp="$out/platform:$jars"
"${compile[@]}" -classpath "$cp" -d "$out/host" harness
"${jvm[@]}" -cp "$out/host:$cp" AuditKt "$root/.."
"${jvm[@]}" -cp "$out/host:$cp" org.junit.runner.JUnitCore studio.platform.DeviceTierLiteTest HostTest
