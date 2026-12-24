package studio.ui.phone

import studio.kernel.ContentHash
import studio.kernel.StoryClock
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

/** These are synthetic observations of the comparator, independent of title playback. */
internal class OpeningTraceTest {
    private val step = OpeningCheckpoint<String>(null, emptyList(), null, emptyMap(), StoryClock(START))
    private val trace = OpeningTrace(List(STEPS) { step }, ContentHash("a".repeat(DIGEST_SIZE)))

    @Test
    fun rejectsMissingObservationsAndDivergentWorlds() {
        OpeningComparison.compare(trace, trace.copy(checkpoints = trace.checkpoints.toList()))
        assertFailsWith<AssertionError> { OpeningComparison.compare(trace, trace.copy(checkpoints = emptyList())) }
        val different = ContentHash("b".repeat(DIGEST_SIZE))
        val error =
            assertFailsWith<AssertionError> {
                OpeningComparison.compare(trace, trace.copy(world = different))
            }
        assertFalse(error.message.orEmpty().contains(different.hex))
    }

    @Test
    fun mismatchedFocusIsReportedWithoutPrintingTheContext() {
        val context = "synthetic-context"
        val changed = trace.checkpoints.toMutableList()
        changed[changed.lastIndex] = step.copy(focus = context)
        val error =
            assertFailsWith<AssertionError> {
                OpeningComparison.compare(trace, trace.copy(checkpoints = changed))
            }
        assertFalse(error.message.orEmpty().contains(context))
    }

    private companion object {
        const val START = 360
        const val STEPS = 6
        const val DIGEST_SIZE = 64
    }
}
