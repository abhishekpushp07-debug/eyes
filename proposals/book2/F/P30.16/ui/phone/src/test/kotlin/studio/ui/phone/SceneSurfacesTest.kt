package studio.ui.phone

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf
import studio.kernel.PinId
import studio.kernel.PlaceId
import studio.script.model.PlaceDef
import studio.ui.phone.plugin.SurfaceStyle
import studio.ui.phone.scene.PlaceBackdrop
import studio.ui.phone.scene.PlaceSceneLayer
import studio.ui.phone.scene.SceneSurfaces
import studio.ui.phone.scene.SceneTransitions
import studio.ui.phone.scene.SceneUi
import studio.ui.phone.shell.SurfaceRequest

internal class SceneSurfacesTest {
    private val place = PlaceDef(PlaceId("room"), "Room")
    private val layer = PlaceSceneLayer(PlaceBackdrop(place))
    private val visit = SceneTransitions(layer).apply { stage(true, null, null) }
    private val tools = SceneSurfaces<String>(visit, layer)
    private val pin = PinId("p1")
    private val scene = SceneUi(place.id, null, null, persistentListOf("A", "B"), persistentListOf(pin))
    private val compare = SurfaceRequest("q", "compare", SurfaceStyle.Sheet, required = true, canPin = true)

    private fun render(request: SurfaceRequest<String>?, pinned: Boolean = false, locked: Boolean = false) =
        tools.project(scene, request, "First\nSecond", "?", pinned, locked)

    @Test fun eachExpandedToolCoversThePlaceAndCloseKeepsItsRevealedPrefix() {
        for (kind in listOf("compare", "clock", "search")) {
            val request = compare.copy(view = kind)
            val hurry = layer.bind { error("advanced while covered") }
            val frame = assertNotNull(render(request))
            hurry()
            assertSame(scene, frame.place)
            assertSame(request, frame.surface)
            assertEquals("First", frame.bar?.headline)
            assertFalse(tools.travel(frame))
            val closed = assertNotNull(render(null))
            assertSame(scene, closed.place)
            assertNull(closed.surface)
            assertNull(closed.bar)
        }
    }

    @Test fun pinnedQuestionSurvivesAHandleRoundTripWithoutRevealingAnotherBeat() {
        val expanded = assertNotNull(render(compare))
        val collapsed = assertNotNull(render(compare, pinned = true))
        assertFalse(tools.travel(expanded))
        assertTrue(tools.travel(collapsed))
        assertFalse(tools.travel(collapsed))
        assertNull(render(compare))
        val phone = assertNotNull(render(compare, pinned = true))
        assertNull(phone.surface)
        assertNull(phone.place)
        assertEquals("First\nSecond", phone.bar?.spokenPrompt)
        assertTrue(tools.travel(phone))
        val back = assertNotNull(render(compare, pinned = true))
        assertEquals("?", back.bar?.glyph)
        assertSame(scene, back.place)
        assertSame(compare, render(compare)?.surface)
    }

    @Test fun onlyCurrentRevealedPinsCanOpenAndOnlyOncePerFrame() {
        val opened = mutableListOf<PinId>()
        val old = assertNotNull(render(null))
        val frame = assertNotNull(render(compare, pinned = true))
        assertFalse(tools.openPin(old, pin, opened::add))
        assertFalse(tools.openPin(frame, PinId("p2"), opened::add))
        assertTrue(tools.openPin(frame, pin, opened::add))
        assertFalse(tools.openPin(frame, pin, opened::add))
        assertEquals(listOf(pin), opened)
        assertSame(scene, render(compare, pinned = true)?.place)
    }

    @Test fun lockedAwayAndEndedVisitsRevokeFramesAndHideQuestions() {
        val prior = assertNotNull(render(compare, pinned = true))
        assertNull(render(compare, locked = true))
        assertFalse(tools.travel(prior))
        assertNull(render(compare.copy(canPin = false), pinned = true))
        val open = assertNotNull(render(null))
        visit.stage(false, null, null)
        assertFalse(tools.openPin(open, pin) { error("away") })
        assertFalse(tools.travel(open))
        assertNull(render(compare))
        visit.stage(true, null, null)
        assertFalse(tools.travel(open))
        visit.leave()
        assertNull(render(compare))
    }

    @Test fun invalidViewsAndSameKeyReplacementCannotRetainInput() {
        val first = assertNotNull(render(compare, pinned = true))
        assertNotNull(render(compare.copy(view = "clock"), pinned = true))
        assertFalse(tools.travel(first))
        assertNull(tools.project(scene, compare, " ", "?", false, false))
        val other = scene.copy(place = PlaceId("other"))
        assertNull(tools.project(other, compare, "First", "?", false, false))
    }
}
