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
import kotlin.test.assertFailsWith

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
            { bytes, draw -> owner.tryGrow(pool, bytes, draw) }, { 4096L }, {}, owner::sampleBeforeRefund)
        owner.register(pool)
        cache.viewport(30..30, { 4096L }, { it })
        assertEquals(12288L, owner.check().remainingBytes)
        owner.onPressure(PressureLevel.CRITICAL)
        assertEquals(4096L, owner.check().remainingBytes)
        assertEquals(30, cache[30])
        cache.close()
        assertEquals(0L, owner.check().remainingBytes)
    }

    private class Host(tier: DeviceTier) : Pool {
        val owner = MemoryBudget(tier)
        var pinned = 0L
        var offline = false
        val released = mutableListOf<Int>()
        override val name = PoolKind.DRAWN_PAGES.id
        val cache = PageBudget<Int>(
            PageLimit.valueOf(tier.name), IntArray(60) { 500 }, owner.shareBytes(PoolKind.DRAWN_PAGES),
            { bytes, draw -> owner.tryGrow(this, bytes, draw) }, { 8L }, { released.add(it) }, owner::sampleBeforeRefund)
        override fun bytes() = cache.bytes()
        override fun trim(toBytes: Long) = cache.trim(toBytes)
        init {
            owner.register(this)
            owner.register(object : Pool {
                override val name = PoolKind.DECODED_PACKS.id
                override fun bytes(): Long {
                    check(!offline) { "meter" }
                    return pinned
                }
                override fun trim(toBytes: Long) = Unit
            })
        }

        fun show(page: Int, quote: Long = 8L) =
            cache.viewport(page..page, { if (it == page) quote else 0L }, { it })
    }

    @Test
    fun capturePeakBeforeClosingOrReplacingAPage() {
        for (tier in DeviceTier.entries) for (replace in listOf(false, true)) for (extra in 1L downTo 0L) {
            val host = Host(tier)
            val owner = host.owner
            host.show(0)
            host.pinned = owner.hardBytes - 8 + extra
            if (replace) host.show(59) else host.cache.close()
            assertEquals(listOf(0), host.released)
            assertEquals(if (replace && extra == 0L) 8L else 0L, host.bytes())
            val action = owner.check()
            assertEquals(owner.hardBytes + extra, owner.peakBytes)
            assertEquals(extra == 1L, action.requestStills)
            assertEquals(extra == 1L, action.dropBackdrops)
            assertEquals(0L, action.overHardByBytes)
            assertEquals(false, owner.check().requestStills)
            host.cache.close()
        }
    }

    @Test
    fun failedRefundKeepsPageUntilRetryEvenUnderPressure() {
        for (replace in listOf(false, true)) {
            val host = Host(DeviceTier.Lite)
            host.show(0)
            host.offline = true
            assertEquals("meter", assertFailsWith<IllegalStateException> {
                if (replace) host.show(59) else host.cache.close()
            }.message)
            assertEquals(0, host.cache[0])
            assertEquals(8L, host.bytes())
            assertEquals(emptyList(), host.released)
            assertFailsWith<IllegalStateException> { host.owner.onPressure(PressureLevel.CRITICAL) }
            host.offline = false
            host.owner.onPressure(PressureLevel.MODERATE)
            assertEquals(0L, host.bytes())
            if (replace) host.show(59) else host.cache.close()
            assertEquals(listOf(0), host.released)
            assertEquals(if (replace) 59 else null, host.cache[59])
            host.cache.close()
            assertEquals(0L, host.owner.check().remainingBytes)
        }
    }

    @Test
    fun discardingAnOverrunInsideAdmissionDoesNotReenterTheBudget() {
        val host = Host(DeviceTier.Lite)
        host.show(0, 7L)
        assertEquals(listOf(0), host.released)
        assertEquals(0L, host.owner.check().remainingBytes)
        host.show(0)
        assertEquals(8L, host.owner.check().remainingBytes)
        host.cache.close()
        assertEquals(listOf(0, 0), host.released)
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
