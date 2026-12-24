package studio.surfaces

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.surfaces.tool.MissPolicy
import studio.surfaces.tool.Misses
import studio.surfaces.tool.ToolKind

internal class MissPolicyTest {
    @Test
    fun pulseOnlyOnTheThirdMissAndContinueCounting() {
        val misses = Misses<String, String>({ MissPolicy(it.name) })
        for (kind in ToolKind.entries) {
            val key = kind.name
            assertFalse(misses.record(key, kind).offerOptions)
            assertFalse(misses.record(key, kind).offerOptions)
            val third = misses.record(key, kind)
            assertTrue(third.offerOptions && third.pulse)
            assertNull(third.cost)
            val fourth = misses.record(key, kind)
            assertTrue(fourth.offerOptions && !fourth.pulse)
            assertEquals(FOUR, misses.statistics()[key])
        }
    }

    @Test
    fun perChoiceOverrideAndRestore() {
        val misses =
            Misses<String, String>(
                title = { MissPolicy(it.name) },
                override = { if (it == "a") MissPolicy("x", ONE, "y") else null },
            )
        val first = misses.record("a", ToolKind.CROSS)
        assertTrue(first.offerOptions && first.pulse)
        assertEquals("y", first.cost)
        assertEquals("x", first.line)
        assertFalse(misses.record("b", ToolKind.CROSS).offerOptions)
        val snapshot = misses.statistics()
        val restored = Misses<String, String>({ MissPolicy(it.name) }, restored = snapshot)
        assertEquals(TWO, restored.record("b", ToolKind.CROSS).count)
        assertEquals(ONE, snapshot["b"])
    }

    private companion object {
        const val ONE = 1
        const val TWO = 2
        const val FOUR = 4
    }
}
