package studio.benchmark

import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A cold iteration kills the process between setup and measurement. Guard the actual instrumentation wiring. */
class ColdStartOrderTest {
    @Test
    fun startAndWaitRunAfterTheColdResetBeforeAnyFling() {
        val source = Fixtures.read("benchmark/src/androidTest/kotlin/studio/benchmark/ChatScrollBenchmark.kt")
        val calls = Regex("""\b(pressHome|startActivityAndWait|wait|findObject|fling)\s*\(""")
        val setup = source.substringAfter("setupBlock").substringBefore("measureBlock")
        val measure = source.substringAfter("measureBlock")
        assertTrue("StartupMode.COLD" in source)
        assertEquals(listOf("pressHome"), calls.findAll(setup).map { it.groupValues.last() }.toList())
        assertEquals(
            listOf("startActivityAndWait", "wait", "findObject", "fling"),
            calls.findAll(measure).map { it.groupValues.last() }.toList(),
        )
    }
}
