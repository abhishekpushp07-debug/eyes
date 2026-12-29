package studio.benchmark

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.benchmark.ArtBenchmark.Bubble
import studio.benchmark.ArtBenchmark.Budget
import studio.benchmark.ArtBenchmark.Capture
import studio.benchmark.ArtBenchmark.Delay
import studio.benchmark.ArtBenchmark.Depth
import studio.benchmark.ArtBenchmark.Step
import studio.benchmark.ArtBenchmark.Timing

class ArtBenchmarkTest {
    private val ms = 1_000_000L
    private val budget = Budget(5_000_000, 16 * ms, mapOf(95 to 19 * ms, 100 to 20 * ms))
    private val bubbles = List(12) { i ->
        val ns = i * 160 * ms
        Bubble(i, 2048, 450_000 - i, i * 10L, i * 10L + 1, ns, ns + 120 * ms)
    }
    private val steps = Step.entries.map {
        val frames = if (it == Step.SCROLL) (20 downTo 1).map { n -> n * ms } else listOf(16 * ms)
        Capture(it, frames, if (it == Step.PAN_AT_3X) 4_999_999 else 1_000_000)
    }

    private fun runTrace(
        slots: List<Bubble> = bubbles,
        captures: List<Capture> = steps,
        limits: Budget = budget,
        depth: Depth = Depth.ACTIVE
    ) = ArtBenchmark.reduce(slots, captures, limits, depth)

    @Test fun exactDelaysAndOneUnitOverStayAttachedToTheRightBubble() {
        val first = bubbles.first()
        val last = bubbles.last()
        val slots = listOf(first.copy(previewFrame = 0, firstDecodedDrawNs = 0)) + bubbles.subList(1, 11) +
            last.copy(previewFrame = last.previewFrame + 1, firstDecodedDrawNs = last.firstDecodedDrawNs + 1)
        val report = runTrace(slots)
        assertEquals(449_989..450_000, report.encodedBytes)
        assertEquals(Delay(0, 0), report.bubbles.first())
        assertEquals(Delay(1, 120 * ms), report.bubbles[1])
        assertEquals(listOf(11), report.bubbles.indices.filter { report.bubbles[it].previewLate })
        assertEquals(listOf(11), report.bubbles.indices.filter { report.bubbles[it].decodeLate })
    }

    @Test fun chatUsesNearestRankAndDeviceSpecificLimits() {
        val report = runTrace()
        assertEquals(Timing(20, 19 * ms, 20 * ms, 4), report.timing[Step.SCROLL])
        assertEquals(budget.chatPercentileNs, report.chatPercentilesNs)
        assertTrue(report.missedChatPercentiles.isEmpty())
        val tighter = budget.copy(chatPercentileNs = mapOf(95 to 19 * ms - 1, 100 to 20 * ms))
        assertEquals(setOf(95), runTrace(limits = tighter).missedChatPercentiles)
    }

    @Test fun peakDuringPanCountsEvenAfterMemoryFalls() {
        assertTrue(runTrace().withinImageBudget)
        val exact = runTrace(limits = budget.copy(imageBytes = 4_999_999))
        assertEquals(4_999_999L, exact.peakImageBytes)
        assertFalse(exact.withinImageBudget)
    }

    @Test fun onlyReviewedSmoothSheddingExcusesAnOverrun() {
        assertEquals(true, runTrace().depthWithinBudget)
        val slow = steps.map { if (it.step == Step.TILT) it.copy(framesNs = listOf(16 * ms + 1)) else it }
        fun trace(depth: Depth) = runTrace(captures = slow, depth = depth)
        assertEquals(false, trace(Depth.ACTIVE).depthWithinBudget)
        assertEquals(false, trace(Depth.SHED_JUMP).depthWithinBudget)
        assertEquals(true, trace(Depth.SHED_SMOOTH).depthWithinBudget)
        assertEquals(1, trace(Depth.SHED_SMOOTH).timing.getValue(Step.TILT).overBudget)
        assertNull(trace(Depth.SHED_UNREVIEWED).depthWithinBudget)
        assertNull(trace(Depth.POLICY_2D).depthWithinBudget)
    }

    @Test fun rejectMissingDuplicateOrMalformedSlots() {
        val b = bubbles.last()
        val bad = listOf(
            b.copy(slot = 10), b.copy(longEdgePx = 2047), b.copy(encodedBytes = 450_001),
            b.copy(encodedBytes = 0), b.copy(bubbleFrame = 1), b.copy(bubbleNs = 1),
            b.copy(previewFrame = b.bubbleFrame - 1), b.copy(firstDecodedDrawNs = b.bubbleNs - 1)
        )
        assertThrows(IllegalArgumentException::class.java) { runTrace(bubbles.dropLast(1)) }
        for (slot in bad) assertThrows(IllegalArgumentException::class.java) { runTrace(bubbles.take(11) + slot) }
    }

    @Test fun rejectIncompleteWorkloadsAndUnknownLimits() {
        val missing = steps.dropLast(1)
        for (captures in listOf(missing, steps.reversed(), missing + steps.first(),
            missing + steps.last().copy(framesNs = emptyList()), missing + steps.last().copy(framesNs = listOf(0)),
            missing + steps.last().copy(peakImageBytes = -1))) {
            assertThrows(IllegalArgumentException::class.java) { runTrace(captures = captures) }
        }
        for (limits in listOf(budget.copy(frameNs = 0), budget.copy(imageBytes = -1),
            budget.copy(chatPercentileNs = emptyMap()), budget.copy(chatPercentileNs = mapOf(101 to 1L)),
            budget.copy(chatPercentileNs = mapOf(95 to 0L)))) {
            assertThrows(IllegalArgumentException::class.java) { runTrace(limits = limits) }
        }
    }
}
