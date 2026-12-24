package studio.apps.evidence

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.apps.evidence.objectviewer.ObjectViewerState
import studio.apps.evidence.objectviewer.StillsViewer

internal class StillsViewerSwipeTest {
    private val images = mapOf("a" to setOf("front"), "b" to setOf("back"))
    private val submitted = mutableListOf<Triple<String, String, String>>()

    private fun viewer(use3d: Boolean) =
        ObjectViewerState<String, String, String>("model", use3d, {}) { question, asset, region ->
            submitted += Triple(question, asset, region)
        }.also { it.question("current") }

    @Test
    fun swipingWithTheSameQuestionOpenRequiresANewSelection() {
        val state = viewer(false)
        val stills = StillsViewer(images, state)
        stills.visibleImage("a")
        stills.tapped("a", "front")
        assertEquals("front", state.answer)
        stills.visibleImage("b")
        assertNull(state.answer)
        stills.tapped("a", "front")
        state.confirm()
        assertTrue(submitted.isEmpty())
        stills.tapped("b", "back")
        stills.visibleImage("b")
        state.confirm()
        assertEquals(listOf(Triple("current", "model", "back")), submitted)
    }

    @Test
    fun leavingForAnUnknownImageAndReturningCannotRestoreAnOldSelection() {
        val state = viewer(false)
        val stills = StillsViewer(images, state)
        stills.visibleImage("a")
        stills.tapped("a", "front")
        stills.visibleImage("unknown")
        assertNull(state.answer)
        stills.visibleImage("a")
        state.confirm()
        assertTrue(submitted.isEmpty())
    }

    @Test
    fun anInactivePhotoLayerCannotDismissAThreeDimensionalPick() {
        val state = viewer(true)
        val stills = StillsViewer(images, state)
        state.firstFrame(START)
        val token = requireNotNull(state.beginPick())
        stills.visibleImage("a")
        state.picked(token, "front")
        stills.visibleImage("b")
        state.confirm()
        assertEquals(listOf(Triple("current", "model", "front")), submitted)
    }

    private companion object {
        const val START = 0L
    }
}
