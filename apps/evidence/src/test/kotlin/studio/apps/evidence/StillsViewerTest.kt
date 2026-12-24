package studio.apps.evidence

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.apps.evidence.objectviewer.ObjectPolicy
import studio.apps.evidence.objectviewer.ObjectViewerState
import studio.apps.evidence.objectviewer.StillsViewer
import studio.apps.evidence.objectviewer.ViewerPhase

internal class StillsViewerTest {
    private val ready = ObjectPolicy(true, true, true, true)

    @Test
    fun allRequirementsMustHoldAtOpen() {
        assertTrue(ready.use3d)
        assertFalse(ready.copy(enabled = false).use3d)
        assertFalse(ready.copy(eligibleTier = false).use3d)
        assertFalse(ready.copy(governorAllows = false).use3d)
        assertFalse(ready.copy(available = false).use3d)
    }

    @Test
    fun imageAndModelUseIdenticalAnswerAsset() {
        val submissions = mutableListOf<Triple<String, String, String>>()
        for (policy in listOf(ready, ready.copy(available = false))) {
            val state =
                ObjectViewerState<String, String, String>("box", policy.use3d, {}) { q, a, r ->
                    submissions += Triple(q, a, r)
                }
            state.question("open")
            if (policy.use3d) {
                state.firstFrame(FIRST_FRAME)
                state.picked(requireNotNull(state.beginPick()), "back")
            } else {
                assertEquals(ViewerPhase.STILLS, state.phase)
                val back = mutableSetOf("back")
                val images = mutableMapOf("a" to setOf("front"), "b" to back)
                val stills = StillsViewer(images, state)
                stills.tapped("b", "back")
                assertNull(state.answer)
                stills.visibleImage("b")
                back.add("front")
                stills.tapped("a", "front")
                stills.tapped("b", "front")
                assertNull(state.answer)
                images.clear()
                stills.tapped("b", "back")
            }
            state.confirm()
        }
        val expected = Triple("open", "box", "back")
        assertEquals(listOf(expected, expected), submissions)
    }

    private companion object {
        const val FIRST_FRAME = 100L
    }
}
