package studio.ui.phone

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf
import studio.kernel.AppId
import studio.kernel.PinId
import studio.kernel.PlaceId
import studio.script.model.PlaceDef
import studio.ui.phone.plugin.SurfaceStyle
import studio.ui.phone.scene.PlaceBackdrop
import studio.ui.phone.scene.PlaceSceneLayer
import studio.ui.phone.scene.SceneSurfaces
import studio.ui.phone.scene.SceneTransitions
import studio.ui.phone.scene.SceneUi
import studio.ui.phone.shell.BackTarget
import studio.ui.phone.shell.PhoneAction
import studio.ui.phone.shell.PhoneReducer
import studio.ui.phone.shell.PhoneRoute
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.SurfaceLayer
import studio.ui.phone.shell.SurfaceRequest
import studio.ui.phone.shell.SurfaceResult

internal class SceneSurfacesTest {
    private val place = PlaceDef(PlaceId("room"), "Room")
    private val layer = PlaceSceneLayer(PlaceBackdrop(place))
    private val visit = SceneTransitions(layer).apply { stage(true, null, null) }
    private var state = PhoneUiState<String>(locked = false, scene = place.id)
    private val tools = SceneSurfaces<String, String>(visit, layer, { state }, ::dispatch)
    private val pin = PinId("p1")
    private val scene = SceneUi(place.id, null, null, persistentListOf("A", "B"), persistentListOf(pin))
    private val compare = SurfaceRequest("q", "compare", SurfaceStyle.Sheet, required = true, canPin = true)
    private val results = mutableListOf<SurfaceResult<String>>()

    private fun dispatch(action: PhoneAction<String>) {
        state = PhoneReducer.reduce(state, action)
    }

    private fun show(request: SurfaceRequest<String> = compare): SceneSurfaces.Tool<String, String> {
        val host = SurfaceLayer<String, String>(request, 2, { state.overlay }, ::dispatch) { result ->
            results += result
            true
        }
        host.present()
        return SceneSurfaces.Tool(request, host, assertNotNull(state.overlay?.owner), "First\nSecond", "?")
    }

    @Test fun eachExpandedToolCoversThePlaceAndCloseKeepsItsRevealedPrefix() {
        for (kind in listOf("compare", "clock", "search")) {
            val request = compare.copy(view = kind, required = false)
            val hurry = layer.bind { error("advanced while covered") }
            val frame = assertNotNull(tools.project(scene, show(request)))
            hurry()
            assertSame(scene, frame.place)
            assertSame(request, frame.surface)
            assertEquals("First", frame.bar?.headline)
            assertFalse(frame.travel())
            frame.dismiss()
            val closed = assertNotNull(tools.project(scene, null))
            assertSame(scene, closed.place)
            assertNull(closed.surface)
            assertNull(closed.bar)
        }
        assertEquals(List(3) { SurfaceResult.Dismiss }, results.toList())
    }

    @Test fun compareQuestionSurvivesAHandleRoundTripAtTheSameBeat() = roundTrip(compare)

    @Test fun searchTravelsThroughThePhoneReducerAndReopensAtTheSameBeat() = roundTrip(compare.copy(view = "search"))

    private fun roundTrip(request: SurfaceRequest<String>) {
        val question = show(request)
        val expanded = assertNotNull(tools.project(scene, question))
        expanded.pin(true)
        val collapsed = assertNotNull(tools.project(scene, question))
        assertFalse(expanded.travel())
        assertTrue(collapsed.travel())
        assertFalse(collapsed.travel())
        val phone = assertNotNull(tools.project(scene, question))
        assertNull(phone.surface)
        assertNull(phone.place)
        assertEquals("First\nSecond", phone.bar?.spokenPrompt)
        phone.pin(false)
        assertTrue(state.overlay?.pinned == true)
        val app = AppId("chat")
        dispatch(PhoneAction.OpenApp(app, "thread"))
        assertEquals(PhoneRoute.App(app, "thread"), state.current)
        assertFalse(phone.travel())
        val thread = assertNotNull(tools.project(scene, question))
        assertEquals("First", thread.bar?.headline)
        assertTrue(thread.travel())
        val back = assertNotNull(tools.project(scene, question))
        assertEquals("?", back.bar?.glyph)
        assertSame(scene, back.place)
        back.pin(false)
        val reopened = assertNotNull(tools.project(scene, question))
        assertSame(request, reopened.surface)
        expanded.submit("stale")
        back.submit("pinned")
        assertTrue(results.isEmpty())
        reopened.submit("answer")
        reopened.submit("duplicate")
        assertEquals(SurfaceResult.Submit("answer"), results.single())
        assertSame(scene, tools.project(scene, null)?.place)
    }

    @Test fun onlyCurrentRevealedPinsCanOpenAndOnlyOncePerFrame() {
        val opened = mutableListOf<PinId>()
        val old = assertNotNull(tools.project(scene, null))
        val question = show()
        val expanded = assertNotNull(tools.project(scene, question))
        assertFalse(expanded.openPin(pin, opened::add))
        expanded.pin(true)
        val frame = assertNotNull(tools.project(scene, question))
        assertFalse(old.openPin(pin, opened::add))
        assertFalse(frame.openPin(PinId("p2"), opened::add))
        assertTrue(frame.openPin(pin, opened::add))
        assertFalse(frame.openPin(pin, opened::add))
        assertEquals(listOf(pin), opened)
        assertSame(scene, tools.project(scene, question)?.place)
    }

    @Test fun lockAndUnlockNeverRestoreAStaleGestureEvenBeforeProjection() {
        val question = show()
        val frame = assertNotNull(tools.project(scene, question))
        dispatch(PhoneAction.Lock)
        frame.pin(true)
        frame.submit("locked")
        assertFalse(state.overlay!!.pinned)
        dispatch(PhoneAction.Unlock)
        frame.choose(0)
        assertTrue(results.isEmpty())
        dispatch(PhoneAction.Lock)
        assertNull(tools.project(scene, question))
        dispatch(PhoneAction.Unlock)
        val current = assertNotNull(tools.project(scene, question))
        current.dismiss()
        current.choose(-1)
        assertTrue(results.isEmpty())
        current.choose(0)
        assertEquals(SurfaceResult.Choose(0), results.single())
    }

    @Test fun awayReturnAndDepartureInvalidateCallbacksEvenWithTheSameShellOwner() {
        val question = show(compare.copy(required = false))
        val old = assertNotNull(tools.project(scene, question))
        visit.stage(false, null, null)
        old.submit("away")
        old.pin(true)
        visit.stage(true, null, null)
        old.dismiss()
        assertTrue(results.isEmpty())
        assertFalse(state.overlay!!.pinned)
        val restored = assertNotNull(tools.project(scene, question))
        visit.stage(false, null, null)
        assertNull(tools.project(scene, question))
        visit.stage(true, null, null)
        val last = assertNotNull(tools.project(scene, question))
        restored.choose(0)
        visit.leave()
        last.submit("ended")
        assertNull(tools.project(scene, question))
        assertTrue(results.isEmpty())
    }

    @Test fun staleTrayAndTravelCannotEscapeAwayOrEndedVisits() {
        val open = assertNotNull(tools.project(scene, null))
        visit.stage(false, null, null)
        assertFalse(open.openPin(pin) { error("away") })
        assertFalse(open.travel())
        visit.stage(true, null, null)
        assertFalse(open.travel())
        val returned = assertNotNull(tools.project(scene, null))
        visit.leave()
        assertFalse(returned.openPin(pin) { error("ended") })
        assertFalse(returned.travel())
    }

    @Test fun aRetiredLayerCannotAnswerTheNextVisitEvenInTheSameRoom() {
        visit.leave()
        val nextLayer = PlaceSceneLayer(layer.backdrop)
        val next = SceneTransitions(nextLayer).apply { stage(true, null, null) }
        val question = show()
        val before = state
        val mixed = SceneSurfaces<String, String>(next, layer, { state }, ::dispatch)
        val wrong = mixed.project(scene, question)
        wrong?.submit("wrong")
        assertTrue(results.isEmpty())
        assertSame(before, state)
        assertNull(wrong)
        val current = SceneSurfaces<String, String>(next, nextLayer, { state }, ::dispatch)
        assertNotNull(current.project(scene, question)).submit("current")
        assertEquals(SurfaceResult.Submit("current"), results.single())
    }

    @Test fun sameKeyReplacementCannotBorrowAStaleQuestionOrAcceptItsCallbacks() {
        val first = show()
        val stale = assertNotNull(tools.project(scene, first))
        val next = show(compare.copy(view = "clock"))
        stale.submit("stale")
        assertNull(tools.project(scene, first))
        assertNull(tools.project(scene, null))
        val current = assertNotNull(tools.project(scene, next))
        assertEquals("clock", current.surface?.view)
        stale.pin(true)
        assertFalse(state.overlay!!.pinned)
        current.submit("current")
        assertEquals(SurfaceResult.Submit("current"), results.single())
    }

    @Test fun retainedFramesStopExposingContentBeforeTheNextProjection() {
        val first = assertNotNull(tools.project(scene, show()))
        val next = show(compare.copy(view = "clock", required = false))
        assertNull(first.bar)
        assertNull(first.surface)
        assertNull(first.place)

        val clock = assertNotNull(tools.project(scene, next))
        assertSame(next.request, clock.surface)
        assertEquals(next.prompt, clock.bar?.spokenPrompt)
        dispatch(PhoneAction.Lock)
        assertNull(clock.bar)
        assertNull(clock.surface)
        assertNull(clock.place)
        dispatch(PhoneAction.Unlock)
        assertNull(clock.bar)

        val fresh = assertNotNull(tools.project(scene, next))
        assertSame(scene, fresh.place)
        dispatch(PhoneAction.Back)
        assertNull(fresh.bar)
        assertNull(fresh.surface)
        assertSame(scene, tools.project(scene, null)?.place)
    }

    @Test fun requiredReplacementOnThePhoneCanReturnButOnlyOpensOverThePlace() {
        val first = show()
        assertNotNull(tools.project(scene, first)).pin(true)
        assertTrue(assertNotNull(tools.project(scene, first)).travel())
        dispatch(PhoneAction.OpenApp(AppId("chat"), "thread"))
        val phone = assertNotNull(tools.project(scene, first))

        val next = show(compare.copy(view = "clock"))
        val replaced = state
        assertSame(next.owner, replaced.modal?.owner)
        assertEquals(BackTarget.Pulse, PhoneReducer.backTarget(replaced))
        assertFalse(phone.travel())
        assertNull(tools.project(scene, first))
        val returning = assertNotNull(tools.project(scene, next))
        assertNull(returning.place)
        assertNull(returning.surface)
        assertEquals("First", returning.bar?.headline)
        returning.submit("phone")
        returning.choose(0)
        returning.pin(true)
        assertTrue(results.isEmpty())
        assertSame(replaced, state)

        assertTrue(returning.travel())
        assertFalse(returning.travel())
        val back = assertNotNull(tools.project(scene, next))
        assertSame(scene, back.place)
        assertSame(next.request, back.surface)
        assertSame(replaced.stack, state.stack)
        back.submit("clock")
        assertEquals(SurfaceResult.Submit("clock"), results.single())
    }

    @Test fun invalidProjectionRevokesThePriorAdvanceAndHidesTheQuestion() {
        val old = assertNotNull(tools.project(scene, null))
        val hurry = layer.bind { error("advanced after replacement") }
        val other = scene.copy(place = PlaceId("other"))
        assertNull(tools.project(other, null))
        hurry()
        assertFalse(old.travel())
        val question = show(compare.copy(canPin = false))
        val frame = assertNotNull(tools.project(scene, question))
        frame.pin(true)
        assertFalse(state.overlay!!.pinned)
        dispatch(PhoneAction.ShowOverlay(state.overlay!!.copy(pinned = true)))
        assertNull(tools.project(scene, question))
        val blank = SceneSurfaces.Tool(compare, question.host, question.owner, " ", "?")
        assertNull(tools.project(scene, blank))
    }
}
