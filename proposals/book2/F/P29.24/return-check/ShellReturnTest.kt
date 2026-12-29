package studio.apps.chat

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import studio.apps.chat.MessengersA11yBindingTest.Host
import studio.apps.chat.live.DeadlineStrip.Site
import studio.engine.director.DeadlineSave
import studio.engine.director.DeadlineState
import studio.engine.query.OptionView
import studio.engine.vm.Input
import studio.kernel.AppId
import studio.kernel.PlaceId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.PlaceDef
import studio.ui.phone.notify.Arrival
import studio.ui.phone.notify.NoticeHaptic
import studio.ui.phone.notify.NoticeKind
import studio.ui.phone.notify.NoticeSound
import studio.ui.phone.notify.NotifyCue
import studio.ui.phone.notify.NotifyCues
import studio.ui.phone.notify.Ringer
import studio.ui.phone.notify.Situation
import studio.ui.phone.scene.AwayScene
import studio.ui.phone.scene.PlaceBackdrop
import studio.ui.phone.scene.PlaceSceneLayer
import studio.ui.phone.scene.ReturnToPhone
import studio.ui.phone.scene.SceneTransitions
import studio.ui.phone.shell.DirectorState
import studio.ui.phone.shell.OpContext
import studio.ui.phone.shell.Overlay
import studio.ui.phone.shell.PhoneAction
import studio.ui.phone.shell.PhoneRoute
import studio.ui.phone.shell.SavedPhone
import studio.ui.phone.shell.Scene
import studio.ui.phone.shell.SessionNavigation
import studio.ui.phone.shell.SessionState
import studio.ui.phone.shell.SessionStatus
import studio.ui.phone.shell.ShellController
import studio.ui.phone.shell.TitleSession
import studio.ui.phone.shell.restore

internal class ShellReturnTest {
    private val app = AppId("chat")
    private val prior = PhoneRoute.App(app, ThreadId("previous"))
    private val question = PhoneRoute.App(app, ThreadId("question"))
    private val place = PlaceId("room")
    private val close = StoryInstant(495)
    private val save = DeadlineSave(4, 0, DeadlineState(0, 25_000, 25_000, close))

    internal inner class Visit(restored: Boolean = false, requestCue: Boolean = true) {
        val host = Host(save, restored)
        val session = TitleSession(SessionState(DirectorState(locked = true)))
        val controller = ShellController(
            SavedPhone(true, listOf(PhoneRoute.Home, if (restored) question else prior)).restore { _, _ -> true },
            {}, {}, {},
        )
        private val navigation = SessionNavigation(controller, session) { context ->
            (context as? OpContext.InThread)?.let { PhoneRoute.App(app, it.id) }
        }
        val openings = mutableListOf<PhoneRoute.App<ThreadId>>()
        val gate = host.view.PhoneReturn<PhoneRoute.App<ThreadId>>(
            visibleRoute = {
                val page = controller.state
                if (page.locked || page.modal != null || page.scene != null) null
                else page.current as? PhoneRoute.App
            },
            publish = {
                openings.add(it)
                if (it == question) host.header(listOf(OptionView(0, "Current", false)))
                else host.present(Site.QUESTION_BAR)
            },
        )
        private val scene = AwayScene()
        val phone = ReturnToPhone<PhoneRoute.App<ThreadId>>(scene) { route ->
            gate.opened(route)
            if (!restored) navigation.open(OpContext.InThread(route.route))
            gate.afterNavigation()
        }
        val stack get() = assertNotNull(phone.stack)

        init {
            val transitions = SceneTransitions(PlaceSceneLayer(PlaceBackdrop(PlaceDef(place, "Room"))))
            assertNotNull(scene.enter(1, transitions, "mark"))
            val rows = if (restored) emptyList() else listOf(prior, question).mapIndexed { index, route ->
                ReturnToPhone.Timed(Arrival(index.toLong(), route, "Sender", "Body"), StoryInstant(470L + index))
            }
            assertNotNull(phone.present(1, false, question, rows, !restored && requestCue))
            host.lifecycle(0)
        }

        fun update(frame: SessionState = SessionState(DirectorState(false))): Boolean {
            session.value = frame
            navigation.update(frame)
            val page = controller.state
            if (page.locked || page.modal != null || page.scene != null) {
                assertNull(host.queue(Site.HEADER, locked = true).present())
            }
            return gate.afterNavigation()
        }
    }

    @Test fun delayedSelectionWaitsForUnlockAndSceneExitWithOneCombinedCue() {
        val visit = Visit()
        val host = visit.host
        val stack = visit.stack
        val cues = mutableListOf<NotifyCue>()
        repeat(2) {
            visit.phone.wakeAndCue(stack) {
                cues.add(NotifyCues().resolve(NoticeKind.DIRECT, Situation.LOCKED, Ringer.NORMAL))
            }
        }
        assertEquals(NotifyCue(NoticeSound.NOTIFY, NoticeHaptic.LONG_SOFT), cues.single())
        assertTrue(visit.phone.choose(stack, 1))
        assertFalse(visit.phone.choose(stack, 0))
        assertTrue(visit.controller.state.locked)
        assertNull(host.queue(Site.HEADER).present())
        assertFalse(visit.update(SessionState(DirectorState(false, Scene(place)))))
        assertEquals(prior, visit.controller.state.current)
        assertNull(host.queue(Site.QUESTION_BAR).present())
        assertTrue(host.heard.isEmpty())
        assertTrue(visit.update())
        assertFalse(visit.update())
        assertEquals(question, visit.openings.single())
        host.tick(12_500)
        host.tick(20_000)
        assertEquals(listOf("Closes at 08:15", "Half", "Fifth"), host.heard)
        assertTrue(host.actions.options.single().invoke())
        assertEquals(null to Input.Choose(0, 0), host.inputs.single())
        visit.phone.wakeAndCue(stack) { error("duplicate") }
    }

    @Test fun unlockBeforeTapAndRefusedNavigationCannotReleaseTheWrongPage() {
        val visit = Visit(requestCue = false)
        val controller = visit.controller
        assertFalse(visit.update())
        visit.phone.wakeAndCue(visit.stack) { error("unrequested cue") }
        controller.dispatch(PhoneAction.ShowOverlay(Overlay("modal", true, true)))
        assertTrue(visit.phone.choose(visit.stack, 1))
        assertNull(visit.host.queue(Site.HEADER).present())
        controller.dispatch(PhoneAction.HideOverlay("modal"))
        visit.gate.opened(prior)
        assertFalse(visit.update())
        assertEquals(prior, controller.state.current)
        assertNull(visit.host.view.actions)
        controller.dispatch(PhoneAction.OpenApp(AppId("other"), question.route))
        assertFalse(visit.update())
        controller.dispatch(PhoneAction.OpenApp(app, question.route))
        assertTrue(visit.update())
        assertTrue(visit.host.actions.letTimePass.invoke())
        assertEquals(close to Input.Timeout(0), visit.host.inputs.single())
    }

    @Test fun otherConversationGetsOnlyThePassiveBarAndRelockWithdrawsCurrentGestures() {
        val visit = Visit()
        assertFalse(visit.update())
        assertTrue(visit.phone.choose(visit.stack, 0))
        assertEquals(prior, visit.openings.single())
        val host = visit.host
        assertEquals(listOf("Closes at 08:15"), host.heard)
        assertNull(host.view.actions)
        visit.controller.dispatch(PhoneAction.OpenApp(app, question.route))
        host.header(listOf(OptionView(0, "Current", false)))
        val retained = host.actions
        assertFalse(visit.update(SessionState(DirectorState(locked = true))))
        assertFalse(retained.options.single().invoke())
        assertFalse(retained.letTimePass.invoke())
        assertTrue(host.inputs.isEmpty())
        host.tick(12_500)
        assertFalse(visit.update())
        assertNull(host.view.actions)
        host.header(emptyList())
        assertEquals(listOf("Closes at 08:15"), host.heard)
        assertTrue(host.actions.letTimePass.invoke())
        assertEquals(close to Input.Timeout(0), host.inputs.single())
    }

    @Test fun silentRestoreWaitsForAPlayingFrameWithoutReplayingOpeningOrCue() {
        val visit = Visit(restored = true)
        assertNull(visit.phone.stack)
        assertFalse(visit.update(SessionState(DirectorState(false), status = SessionStatus.STOPPED)))
        assertTrue(visit.controller.state.locked)
        assertNull(visit.host.queue(Site.HEADER).present())
        visit.host.tick(12_500)
        assertTrue(visit.update())
        assertEquals(question, visit.openings.single())
        assertTrue(visit.host.heard.isEmpty())
        visit.host.tick(20_000)
        assertEquals(listOf("Fifth"), visit.host.heard)
    }

    @Test fun changingPlaybackOrRetiringTheWaitInvalidatesDelayedRelease() {
        for (replace in listOf(true, false)) {
            val visit = Visit()
            assertTrue(visit.phone.choose(visit.stack, 1))
            assertFalse(visit.update(SessionState(DirectorState(false), playback = 2)))
            assertTrue(visit.controller.state.locked)
            if (replace) Host(save, restored = true, slot = visit.host.slot) else visit.host.tick(25_000)
            visit.controller.dispatch(PhoneAction.Unlock)
            visit.controller.dispatch(PhoneAction.OpenApp(app, question.route))
            assertFalse(visit.gate.afterNavigation())
            assertTrue(visit.openings.isEmpty())
            assertNull(visit.host.view.actions)
            assertTrue(visit.host.heard.isEmpty())
        }
    }
}
