package studio.ui.phone

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.ui.phone.frame.FramePacing
import studio.ui.phone.frame.FramePacing.Motion

internal class FramePacingTest {
    private class Display : FramePacing.Sink {
        val views = mutableMapOf<String, Float>()
        var preference: Float? = null
        var calls = 0

        override fun view(region: String, hz: Float?) {
            check(preference == null)
            check(views[region] != hz)
            calls++
            if (hz == null) views.remove(region) else views[region] = hz
        }

        override fun window(hz: Float?) {
            check(views.isEmpty())
            check(preference != hz)
            calls++
            preference = hz
        }
    }

    @Test fun everyMotionOnThreeDisplaysWithAndWithoutSaverInBothModes() {
        var cases = 0
        for (peak in listOf(60f, 90f, 120f)) {
            for (saving in listOf(false, true)) {
                val fast = if (saving) 60f else peak
                val expected = mapOf(
                    Motion.READING to null,
                    Motion.SCROLL to fast,
                    Motion.GESTURE to fast,
                    Motion.TRANSITION to fast,
                    Motion.REVEAL to 60f,
                    Motion.TYPING to 60f,
                    Motion.CAPTION to 60f,
                    Motion.WAVEFORM to 60f,
                    Motion.GRAIN to 24f,
                    Motion.CLOCK to 24f,
                )
                assertEquals(Motion.entries.toSet(), expected.keys)
                for (perView in listOf(false, true)) {
                    val display = Display()
                    val pacing = FramePacing(display)
                    for ((motion, hz) in expected) {
                        pacing.update(peak, saving, perView, mapOf("a" to setOf(motion)))
                        assertEquals(if (perView) null else hz, display.preference)
                        val views = if (perView && hz != null) mapOf("a" to hz) else emptyMap()
                        assertEquals(views, display.views)
                        cases++
                    }
                    pacing.update(peak, saving, perView, emptyMap())
                    assertTrue(display.views.isEmpty() && display.preference == null)
                }
            }
        }
        assertEquals(120, cases)
    }

    @Test fun independentViewsReleaseStaleVotesAndReactToSaverAndPeakChanges() {
        val display = Display()
        val pacing = FramePacing(display)
        val layout = mapOf(
            "list" to setOf(Motion.SCROLL, Motion.TYPING),
            "side" to setOf(Motion.READING),
            "text" to setOf(Motion.CAPTION),
            "idle" to emptySet(),
        )
        pacing.update(120f, false, true, layout)
        assertEquals(mapOf("list" to 120f, "text" to 60f), display.views)
        pacing.update(120f, true, true, layout)
        assertEquals(mapOf("list" to 60f, "text" to 60f), display.views)
        pacing.update(90f, false, true, layout - "text")
        assertEquals(mapOf("list" to 90f), display.views)
        pacing.update(90f, false, true, layout - "list" - "text")
        assertTrue(display.views.isEmpty())
        assertEquals(6, display.calls)
    }

    @Test fun windowSharesOnlyTheHighestActiveRequestAndMigratesCleanly() {
        val display = Display()
        val pacing = FramePacing(display)
        val layout = mapOf("a" to setOf(Motion.GESTURE), "b" to setOf(Motion.REVEAL))
        pacing.update(120f, false, true, layout)
        pacing.update(120f, false, false, layout)
        assertEquals(120f, display.preference)
        pacing.update(120f, true, false, layout)
        assertEquals(60f, display.preference)
        pacing.update(120f, false, false, layout - "a")
        assertEquals(60f, display.preference)
        pacing.update(120f, false, true, layout - "a")
        assertEquals(mapOf("b" to 60f), display.views)
        assertEquals(null, display.preference)
    }

    @Test fun staticOrUnchangedRegionsDoNotReissueVotes() {
        val display = Display()
        val pacing = FramePacing(display)
        val idle = mapOf("a" to setOf(Motion.READING))
        repeat(10) { pacing.update(120f, false, it % 2 == 0, idle) }
        assertEquals(0, display.calls)
        repeat(10) { pacing.update(120f, false, true, mapOf("a" to setOf(Motion.TYPING))) }
        assertEquals(1, display.calls)
        repeat(10) { pacing.update(120f, false, true, idle) }
        assertEquals(2, display.calls)
    }

    @Test fun finitePeaksAreRespectedAndInvalidChangesLeaveVotesUntouched() {
        val display = Display()
        val pacing = FramePacing(display)
        pacing.update(59.94f, true, false, mapOf("a" to setOf(Motion.TYPING)))
        for (bad in listOf(0f, -1f, Float.NaN, Float.POSITIVE_INFINITY)) {
            assertThrows(IllegalArgumentException::class.java) { pacing.update(bad, false, true, emptyMap()) }
        }
        assertEquals(59.94f, display.preference)
        assertEquals(1, display.calls)
    }
}
