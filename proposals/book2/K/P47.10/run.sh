#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?Pass a directory of existing Kotlin and JUnit jars}" && pwd)
mkdir "${2:?Pass a fresh output directory}"
out=$(cd "$2" && pwd)
src="$root/apps/files/src"
memory="$root/../P47.05/platform/src/main/kotlin/studio/platform/memory"
printf '%s\n' 'package studio.platform.device' \
    'public enum class DeviceTier { Lite, Floor, Mid, Reference }' > "$out/DeviceTier.kt"
# Only this external host sees both :platform and :apps:files.
cat > "$out/PageHostTest.kt" <<'KOTLIN'
import studio.apps.files.doc.PageBudget
import studio.apps.files.doc.PageLimit
import studio.platform.device.DeviceTier
import studio.platform.memory.MemoryBudget
import studio.platform.memory.Pool
import studio.platform.memory.PoolKind
import studio.platform.memory.PressureLevel
import kotlin.test.Test
import kotlin.test.assertEquals

class PageHostTest {
    @Test
    fun oneRegisteredPoolChargesOnlyDrawingsAndRetainsPins() {
        val owner = MemoryBudget(DeviceTier.Floor)
        lateinit var cache: PageBudget<Int>
        val pool = object : Pool {
            override val name = PoolKind.DRAWN_PAGES.id
            override fun bytes() = cache.bytes()
            override fun trim(toBytes: Long) = cache.trim(toBytes)
        }
        cache = PageBudget(PageLimit.Floor, IntArray(60) { 500 }, owner.shareBytes(PoolKind.DRAWN_PAGES),
            { bytes, draw -> owner.tryGrow(pool, bytes, draw) }, { 4096L }, {})
        owner.register(pool)
        cache.viewport(30..30, { 4096L }, { it })
        assertEquals(12288L, owner.check().remainingBytes)
        owner.onPressure(PressureLevel.CRITICAL)
        assertEquals(4096L, owner.check().remainingBytes)
        assertEquals(30, cache[30])
        cache.close()
        assertEquals(0L, owner.check().remainingBytes)
    }
}
KOTLIN
jars=$(printf '%s:' "$lib"/*.jar)
jvm=(java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:+UseSerialGC -XX:TieredStopAtLevel=1
    -Xmx280m -Djava.io.tmpdir="$out")
"${jvm[@]}" -cp "${jars%:}" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect \
    -jvm-target 17 -classpath "${jars%:}" -d "$out/classes" "$out/DeviceTier.kt" "$out/PageHostTest.kt" \
    "$memory/Pool.kt" "$memory/MemoryBudget.kt" "$src/main/kotlin/studio/apps/files/doc/PageBudget.kt" \
    "$src/test/kotlin/studio/apps/files/PageBudgetTest.kt"
"${jvm[@]}" -cp "$out/classes:${jars%:}" org.junit.runner.JUnitCore studio.apps.files.PageBudgetTest PageHostTest
