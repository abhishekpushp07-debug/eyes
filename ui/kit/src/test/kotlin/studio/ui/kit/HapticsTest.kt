package studio.ui.kit

import org.junit.Test
import studio.ui.kit.tokens.HapticSpec
import studio.ui.kit.tokens.Haptics
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

internal class HapticsTest {
    @Test
    fun everyTouchHasAPrimitiveAndValidFallback() {
        val short = listOf(Haptics.tick, Haptics.soft, Haptics.confirm, Haptics.reject)
        for (token in short + listOf(Haptics.thud, Haptics.heartbeat, Haptics.ring)) {
            assertTrue(token.primitives.isNotEmpty())
            assertTrue(token.primitives.all { it.scale > ZERO && it.scale <= FULL && it.delayMs >= ZERO })
            assertEquals(token.fallbackTimingsMs.size, token.fallbackAmplitudes.size)
            assertTrue(token.fallbackAmplitudes.any { it > ZERO })
            val duration = token.fallbackTimingsMs.sum()
            assertTrue(duration > ZERO)
            if (token in short) assertTrue(duration <= SHORT_LIMIT)
        }
        assertEquals(TWO, Haptics.heartbeat.primitives.size)
        assertEquals(TWO, Haptics.heartbeat.fallbackAmplitudes.count { it > ZERO })
    }

    @Test
    fun callersCannotChangeFuturePlayback() {
        val token = Haptics.tick
        val times = token.fallbackTimingsMs
        val levels = token.fallbackAmplitudes
        val copy = HapticSpec(token.primitives, times, levels)
        times.fill(ZERO.toLong())
        levels.fill(ZERO)
        assertEquals(token, copy)
        assertTrue(copy.fallbackTimingsMs.single() > ZERO)
        assertTrue(copy.fallbackAmplitudes.single() > ZERO)
        assertFailsWith<IllegalArgumentException> { HapticSpec(token.primitives, times, intArrayOf()) }
    }

    private companion object {
        const val ZERO = 0
        const val TWO = 2
        const val FULL = 1f
        const val SHORT_LIMIT = 60L
    }
}
