package studio.ui.phone

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import studio.ui.phone.frame.FramePacing
import studio.ui.phone.frame.FramePacing.Motion

internal enum class Rest {
    LOCK_NO_ARRIVAL, HOME, CONVERSATION_LIST, CONVERSATION, EVIDENCE_BOARD, PAPER, NOTEBOOK, TITLE_WAITING, SETTINGS
}

/** Attach both counters before settling. Advance the serial test clock through the last due callback. */
internal class IdleMeter(private val nowMs: () -> Long) {
    var recompositions = 0L
        private set
    var frames = 0L
        private set

    fun recomposed() {
        recompositions++
    }

    fun drewFrame() {
        frames++
    }

    fun hold(screen: Rest, durationMs: Long, advance: (Long) -> Unit) {
        val start = nowMs()
        val composed = recompositions
        val drawn = frames
        advance(durationMs)
        assertEquals("$screen elapsed ms", durationMs, nowMs() - start)
        assertEquals("$screen recompositions", composed, recompositions)
        assertEquals("$screen frames", drawn, frames)
    }
}

internal class IdleFramesTest {
    private var now = 0L
    private val meter = IdleMeter { now }

    @Test fun nineSettledScreensReleaseTheirVotesInBothModes() {
        assertEquals(9, Rest.entries.size)
        for (perView in listOf(false, true)) {
            var vote: Float? = null
            val pacing = FramePacing(object : FramePacing.Sink {
                override fun window(hz: Float?) {
                    check(!perView)
                    vote = hz
                }

                override fun view(region: String, hz: Float?) {
                    check(perView)
                    vote = hz
                }
            })
            fun advance(ms: Long) {
                now += ms
                // In this control any active animation vote drives at least one draw.
                if (vote != null) meter.drewFrame()
            }
            for (screen in Rest.entries) {
                fun move(motion: Motion) = pacing.update(120f, false, perView, mapOf(screen.name to setOf(motion)))
                move(Motion.TRANSITION)
                assertEquals(120f, vote)
                assertThrows(AssertionError::class.java) { meter.hold(screen, 5_000, ::advance) }
                move(Motion.READING)
                assertEquals(null, vote)
                meter.hold(screen, 5_000, ::advance)
            }
        }
    }

    @Test fun individualRecompositionAndDrawAtTheLastMillisecondAreDetected() {
        for ((counter, event) in mapOf("recompositions" to meter::recomposed, "frames" to meter::drewFrame)) {
            val failure = assertThrows(AssertionError::class.java) {
                meter.hold(Rest.PAPER, 5_000) {
                    now += it
                    event()
                }
            }
            check(failure.message.orEmpty().contains(counter))
        }
    }

    @Test fun shortVirtualAdvanceCannotPassAsAnIdleScreen() {
        assertThrows(AssertionError::class.java) {
            meter.hold(Rest.CONVERSATION, 5_000) { now += it - 1 }
        }
    }
}
