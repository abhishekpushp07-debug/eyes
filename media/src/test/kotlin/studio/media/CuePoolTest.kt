package studio.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.media.audio.CueAsset
import studio.media.audio.CueIssue
import studio.media.audio.CueOutput
import studio.media.audio.CuePool

internal class CuePoolTest {
    private val output = Sink()
    private val problems = mutableListOf<Pair<CueIssue, String>>()
    private var pitch = LOW
    private val pool = CuePool(output, ::report) { pitch }

    private fun report(
        issue: CueIssue,
        file: String,
    ) {
        problems.add(issue to file)
        if (issue == CueIssue.NOT_READY && problems.size == FIRST) assertFalse(pool.play("0", START))
    }

    @Test
    fun preloadDropsEarlyRequestsAndThrottlesPerId() {
        repeat(COUNT) { pool.preload(CueAsset(it.toString(), "$it.ogg", BYTES, HALF)) }
        assertEquals(COUNT, output.count)
        repeat(TWICE) { assertFalse(pool.play("0", START)) }
        assertEquals(listOf(CueIssue.NOT_READY to "0.ogg"), problems)
        pool.completed(FIRST, true)
        pool.completed(SECOND, true)
        assertTrue(output.rates.isEmpty())
        output.onPlay = {
            output.onPlay = null
            assertFalse(pool.play("0", START))
        }
        assertTrue(pool.play("0", START))
        assertEquals(FIRST, output.rates.size)
        assertFalse(pool.play("0", EARLY))
        assertTrue(pool.play("1", EARLY))
        assertFalse(pool.play("0", READY.dec()))
        pitch = HIGH
        assertTrue(pool.play("0", READY))
        assertEquals(listOf(LOW_PITCH, LOW_PITCH, HIGH_PITCH), output.rates)
        assertEquals(HALF, output.lastGain)
    }

    @Test
    fun oneBytePastTheSharedBudgetIsRejectedBeforeLoading() {
        pool.preload(CueAsset("first", "first.ogg", LIMIT - BYTES))
        pool.preload(CueAsset("last", "last.ogg", BYTES))
        pool.preload(CueAsset("extra", "over-budget.ogg", ONE_BYTE))
        assertEquals(TWICE, output.count)
        assertEquals(CueIssue.DECODE_LIMIT to "over-budget.ogg", problems.single())
    }

    @Test
    fun reservationCannotOverflowAndFailuresReturnCapacity() {
        pool.preload(CueAsset("x", "x", LIMIT))
        pool.preload(CueAsset("y", "y", Long.MAX_VALUE))
        assertEquals(CueIssue.DECODE_LIMIT to "y", problems.single())
        pool.completed(FIRST, false)
        pool.preload(CueAsset("z", "z", LIMIT))
        pool.completed(SECOND, true)
        assertTrue(pool.play("z", START))
        pool.release()
        assertFalse(pool.play("z", READY))
    }

    private class Sink : CueOutput {
        var count = NONE
        var lastGain = LOW
        var onPlay: (() -> Unit)? = null
        val rates = mutableListOf<Float>()

        override fun load(file: String): Int = ++count

        override fun play(
            sample: Int,
            gain: Float,
            rate: Float,
        ): Boolean {
            onPlay?.invoke()
            lastGain = gain
            return rates.add(rate)
        }

        override fun release() = Unit
    }

    private companion object {
        const val START = 0L
        const val EARLY = 20L
        const val READY = 60L
        const val BYTES = 100_000L
        const val ONE_BYTE = 1L
        const val LIMIT = 1_500_000L
        const val COUNT = 13
        const val NONE = 0
        const val FIRST = 1
        const val SECOND = 2
        const val TWICE = 2
        const val HALF = 0.5f
        const val LOW = 0f
        const val HIGH = 1f
        const val LOW_PITCH = 0.98f
        const val HIGH_PITCH = 1.02f
    }
}
