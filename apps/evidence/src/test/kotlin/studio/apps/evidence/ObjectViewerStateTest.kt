package studio.apps.evidence

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.apps.evidence.objectviewer.ObjectViewerState
import studio.apps.evidence.objectviewer.ViewerPhase

internal class ObjectViewerStateTest {
    private val answers = mutableListOf<Triple<String, String, String>>()
    private val releases = mutableListOf<Unit>()
    private val state =
        ObjectViewerState<String, String, String>("box", true, { releases += Unit }) { q, a, r ->
            answers += Triple(q, a, r)
        }

    @Test
    fun firstPresentedFrameStartsFadeAndClosingReversesIt() {
        assertEquals(OPAQUE, state.stillAlpha(FIRST_FRAME.dec()), EXACT)
        state.firstFrame(FIRST_FRAME)
        state.firstFrame(FIRST_FRAME.inc())
        assertEquals(HALF, state.stillAlpha(CLOSE), EXACT)
        state.close(CLOSE)
        assertEquals(HALF, state.stillAlpha(CLOSE), EXACT)
        assertEquals(THREE_QUARTERS, state.stillAlpha(CLOSE + MID_FADE), EXACT)
        state.finishTransition(RESTORED.dec())
        assertTrue(releases.isEmpty())
        state.finishTransition(RESTORED)
        state.dispose()
        assertEquals(ViewerPhase.CLOSED, state.phase)
        assertEquals(listOf(Unit), releases)
    }

    @Test
    fun onlyConfirmedPicksForTheCurrentQuestionSubmit() {
        state.question("first")
        assertNull(state.beginPick())
        state.firstFrame(FIRST_FRAME)
        val stale = requireNotNull(state.beginPick())
        state.question("second")
        state.picked(stale, "front")
        assertNull(state.answer)
        val token = requireNotNull(state.beginPick())
        state.picked(token, "back")
        assertEquals("back", state.answer)
        state.confirm()
        state.confirm()
        state.question(null)
        state.select("front")
        state.confirm()
        assertNull(state.beginPick())
        assertEquals(listOf(Triple("second", "box", "back")), answers)
    }

    @Test
    fun secondPickInvalidatesOldSelectionBeforeConfirmation() {
        state.firstFrame(FIRST_FRAME)
        state.question("first")
        state.select("front")
        state.beginPick()
        state.confirm()
        assertTrue(answers.isEmpty())
    }

    @Test
    fun lateFrameAndPickCannotReopenModelAfterFallback() {
        state.question("first")
        state.firstFrame(FIRST_FRAME)
        val token = requireNotNull(state.beginPick())
        state.showStills()
        state.picked(token, "back")
        state.firstFrame(FIRST_FRAME.inc())
        assertNull(state.answer)
        assertEquals(ViewerPhase.STILLS, state.phase)
        assertEquals(OPAQUE, state.stillAlpha(RESTORED), EXACT)
        assertEquals(listOf(Unit), releases)
    }

    private companion object {
        const val FIRST_FRAME = 3000L
        const val MID_FADE = 90L
        const val CLOSE = FIRST_FRAME + MID_FADE
        const val RESTORED = CLOSE + 180L
        const val OPAQUE = 1f
        const val HALF = 0.5f
        const val THREE_QUARTERS = 0.75f
        const val EXACT = 0f
    }
}
