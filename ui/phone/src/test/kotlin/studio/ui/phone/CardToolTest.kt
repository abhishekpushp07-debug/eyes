package studio.ui.phone

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import studio.engine.director.DirectorState
import studio.engine.director.SceneStarts
import studio.engine.query.InteractionView
import studio.kernel.PlaceId
import studio.script.model.ir.Presentation
import studio.ui.phone.plugin.SurfaceStyle
import studio.ui.phone.shell.automaticRequest
import studio.ui.phone.shell.coveredByRoom
import studio.ui.phone.shell.layer
import studio.ui.phone.shell.usesSheet
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import studio.ui.phone.plugin.SurfaceRequest as PluginRequest

internal class CardToolTest {
    private fun question(
        present: Presentation,
        tool: String?,
    ) = InteractionView(NONE, present, tool, "Pick", persistentListOf(), null, null, false, NONE, persistentSetOf())

    @Test
    fun aCardWithItsOwnToolOpensInItOnTheWholeScreen() {
        val request = assertNotNull(question(Presentation.CARD, "night").automaticRequest())
        assertEquals("night", request.kind)
        assertFalse(request.usesSheet)
        val layer = request.layer("0")
        assertEquals(SurfaceStyle.Full, layer.style)
        assertTrue(layer.required)
        assertFalse(layer.canPin)
    }

    @Test
    fun aCardWithoutAToolIsTheSheetItWas() {
        val request = assertNotNull(question(Presentation.CARD, null).automaticRequest())
        assertEquals("card", request.kind)
        assertTrue(request.usesSheet)
        assertEquals(SurfaceStyle.Sheet, request.layer("0").style)
    }

    @Test
    fun aToolStillWaitsForHisFinger() = assertNull(question(Presentation.TOOL, "case").automaticRequest())

    /** The last line of a scene is still being read when the question is known. Then the scene gives way to his phone. */
    @Test
    fun aToolOfThePhoneWaitsInTheBarAlsoAfterAScene() {
        val asked = question(Presentation.TOOL, "search")
        val covered = asked.coveredByRoom(scene)
        assertNull(asked.automaticRequest(covered))
        assertFalse(PluginRequest("search", asked).layer("0", covered).required, "He could not put it away")
    }

    @Test
    fun whatIsAskedInTheRoomOpensInItAndStays() {
        val asked = question(Presentation.TOOL, "plea")
        val covered = asked.coveredByRoom(scene)
        assertTrue(assertNotNull(asked.automaticRequest(covered)).layer("0", covered).required)
        assertTrue(question(Presentation.CARD, null).coveredByRoom(scene))
        assertFalse(asked.coveredByRoom(DirectorState(locked = false)))
    }

    private val scene = DirectorState(locked = false, scene = SceneStarts(PlaceId("hall"), NONE))

    private companion object {
        const val NONE = 0
    }
}
