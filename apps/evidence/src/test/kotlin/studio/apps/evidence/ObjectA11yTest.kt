package studio.apps.evidence

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.apps.evidence.objectviewer.CameraStep
import studio.apps.evidence.objectviewer.ObjectA11y
import studio.apps.evidence.objectviewer.ObjectViewerState
import studio.apps.evidence.objectviewer.PartChoice
import studio.apps.evidence.objectviewer.ViewerLabels

internal class ObjectA11yTest {
    private val labels =
        ViewerLabels(
            "Box",
            "Six faces",
            "Parts you can choose",
            CameraStep.entries.associateWith { it.name },
            "Somewhere else",
        )

    @Test
    fun changingTheCallersMapCannotDisableAnnouncedCameraActions() {
        val actions = labels.actions.toMutableMap()
        val moves = mutableListOf<CameraStep>()
        val options = ObjectA11y(labels.copy(actions = actions), emptyMap<String, String>(), moves::add, {}, {})
        actions.clear()
        assertTrue(options.perform(CameraStep.RESET))
        assertEquals(listOf(CameraStep.RESET), moves)
        assertEquals(labels.actions, options.labels.actions)
    }

    @Test
    fun cameraAndChoicesAreIndependentOfMode() {
        for (threeDimensional in listOf(true, false)) {
            val moves = mutableListOf<CameraStep>()
            val state =
                ObjectViewerState<String, String, String>("box", threeDimensional, {}) { _, _, _ ->
                    error("unconfirmed")
                }
            state.question("open")
            state.firstFrame(START)
            val elsewhere = mutableListOf<Unit>()
            val options =
                ObjectA11y(
                    labels,
                    linkedMapOf("a" to "Front", "b" to "Back"),
                    moves::add,
                    state::select,
                    { elsewhere += Unit },
                )
            assertEquals(CAMERA_ACTIONS, labels.actions.size)
            CameraStep.entries.forEach { assertTrue(options.perform(it)) }
            assertEquals(CameraStep.entries, moves)
            val expected =
                listOf(
                    PartChoice("a", "Front"),
                    PartChoice("b", "Back"),
                    PartChoice<String>(null, "Somewhere else"),
                )
            assertEquals(expected, options.choices)
            assertTrue(options.choose(BACK_INDEX))
            assertEquals("b", state.answer)
            assertTrue(options.choose(options.choices.lastIndex))
            assertEquals(listOf(Unit), elsewhere)
            assertFalse(options.choose(options.choices.size))
            assertFalse(options.idleTurn(requested = true, screenReader = true, reduceMotion = false))
            assertFalse(options.idleTurn(requested = true, screenReader = false, reduceMotion = true))
        }
    }

    private companion object {
        const val START = 0L
        const val CAMERA_ACTIONS = 7
        const val BACK_INDEX = 1
    }
}
