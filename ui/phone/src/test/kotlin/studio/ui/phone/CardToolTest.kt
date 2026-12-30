package studio.ui.phone

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import studio.engine.query.InteractionView
import studio.kernel.AppId
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import studio.ui.phone.plugin.SurfaceStyle
import studio.ui.phone.shell.automaticRequest
import studio.ui.phone.shell.layer
import studio.ui.phone.shell.usesSheet
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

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

    /** The scene before it may still stand on the screen: he has unlocked a phone and has not seen its home yet. */
    @Test
    fun onlyAToolThatIsAskedForInTheSceneOpensByItself() {
        val asked = question(Presentation.TOOL, "case")
        assertEquals("case", asked.automaticRequest(inScene = true)?.kind)
        assertNull(asked.copy(context = OpContext.InApp(AppId("files"))).automaticRequest(inScene = true))
    }

    private companion object {
        const val NONE = 0
    }
}
