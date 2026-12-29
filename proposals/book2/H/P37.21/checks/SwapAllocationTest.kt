package studio.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import studio.app.ObjectsUiTest.Mode
import studio.app.ObjectsUiTest.Question
import studio.apps.evidence.`object`.ObjectPair.Side

/** The temporary viewer copy exposes each allocation attempt, even if the loader never runs. */
@RunWith(Parameterized::class)
class SwapAllocationTest(private val question: Question, private val mode: Mode, private val lowerPeak: Long?) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0} / {1}")
        fun cases() = Question.entries.flatMap { question ->
            listOf(
                Mode.MID_EXACT to 41L,
                Mode.MID_DENIED to null,
                Mode.MID_BUSY_EXACT to 44L,
                Mode.MID_BUSY_DENIED to null,
                Mode.MID_BUSY_FAILED to 44L,
            ).map { (mode, peak) -> arrayOf<Any?>(question, mode, peak) }
        }
    }

    @Test fun onlyAdmittedBuffersAreRequestedWithTheirFullPeakReserved() {
        val replay = ObjectsUiTest(question, mode)
        val requests = mutableListOf<Pair<Long, Long>>()
        replay.slots.beforeAllocate = { bytes, reserved ->
            for (side in Side.entries) assertNull(replay.slots.pixels(side))
            requests.add(bytes to reserved)
        }
        replay.queuedTapSurvivesTheNextSafeFrame()

        val expected = mutableListOf(32L to 40L, 8L to 40L)
        if (lowerPeak != null) {
            expected.add(32L to lowerPeak)
            expected.add(9L to lowerPeak)
        }
        assertEquals("requested bytes to total reservation, in allocation order", expected, requests)
    }
}
