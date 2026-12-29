package studio.apps.chat

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import studio.apps.chat.MessengersA11yBindingTest.Host
import studio.apps.chat.live.DeadlineStrip.Site
import studio.engine.director.AwayQueue
import studio.engine.director.DeadlineSave
import studio.engine.director.DeadlineState
import studio.engine.director.SceneRun
import studio.engine.query.OptionView
import studio.engine.vm.Input
import studio.kernel.PlaceId
import studio.kernel.StoryInstant
import studio.script.model.AttentionMode
import studio.script.model.PlaceDef
import studio.ui.phone.notify.Arrival
import studio.ui.phone.scene.AwayScene
import studio.ui.phone.scene.PlaceBackdrop
import studio.ui.phone.scene.PlaceSceneLayer
import studio.ui.phone.scene.ReturnToPhone
import studio.ui.phone.scene.ReturnToPhone.Timed
import studio.ui.phone.scene.SceneTransitions

/** A single serial writer retains the question. The scene shell owns selection and the only return cue. */
internal class ReturnNoticeTest {
    private val run = SceneRun(PlaceId("room"), null, SceneRun.Phone.AWAY, null, AttentionMode.FREE)
    private val close = StoryInstant(495)
    private val pending = DeadlineSave(4, 0, DeadlineState(0, 25_000, 25_000, close))

    @Test fun oneHeldNoticeReopensTheQuestionOnceEvenAfterAnInterruptedCue() {
        for (joined in listOf(true, false)) {
            val shell = AwayScene()
            val visit = SceneTransitions(PlaceSceneLayer(PlaceBackdrop(PlaceDef(run.place, "Room"))))
            val id = 9L
            assertNotNull(shell.enter(id, visit, "mark"))
            val due = AwayQueue.Due(1, StoryInstant(475), AwayQueue.Reminder(3))
            val queue = assertNotNull(AwayQueue.begin<Timed<String>>(id, overlapsRealTime = false))
            val held = assertNotNull(queue.hold(id, due))
            val next = if (joined) run.copy(mode = SceneRun.Phone.IN_HAND) else null
            val drain = assertNotNull(held.step(2, run, run, next, null)).queue
            val notice = Timed(Arrival(3, "question", "Sender", "Prompt", yourTurn = true), due.at)
            val done = assertNotNull(drain.delivered(id, due, listOf(notice)))
            assertNull(done.delivered(id, due, listOf(notice)))
            var saved: AwayQueue<Timed<String>>? = done

            // This real-time wait starts only after the away span has ended.
            val host = Host(pending)
            val release = host.view.holdForReturn()
            val opened = mutableListOf<String>()
            val phone = ReturnToPhone<String>(shell) { route ->
                assertTrue(shell.frame.phoneVisible)
                assertTrue(release())
                opened.add(route)
                host.header(listOf(OptionView(0, "Current", false)))
            }
            fun attempt(retained: DeadlineSave) = done.finish(id, emptyList()) { expected, _ ->
                if (saved !== expected || retained != host.current) return@finish false
                saved = null
                true
            }
            assertNull(attempt(pending))
            assertNull(phone.stack)
            val result = assertNotNull(attempt(host.current))
            assertNull(attempt(host.current))
            fun present() = phone.present(id, joined, "prior", result.notices, result.requestCue)
            assertNotNull(present())
            assertNull(present())
            val stack = assertNotNull(phone.stack)
            assertEquals(notice, stack.rows.single())
            host.lifecycle(0)
            val delayed = host.queue(Site.HEADER)
            assertFalse(phone.choose(stack, 1))
            var requests = 0
            assertFailsWith<IllegalStateException> {
                phone.wakeAndCue(stack) {
                    requests++
                    phone.wakeAndCue(stack) { requests++ }
                    assertNull(host.queue(Site.QUESTION_BAR).present())
                    error("interrupted after cue")
                }
            }
            phone.wakeAndCue(stack) { requests++ }
            assertEquals(1, requests)
            assertFalse(shell.frame.phoneVisible)
            assertNull(host.view.actions)
            assertTrue(host.heard.isEmpty())
            assertTrue(host.ticks.isEmpty())
            assertTrue(phone.choose(stack, 0))
            assertFalse(phone.choose(stack, 0))
            assertFalse(release())
            assertNull(delayed.present())
            assertEquals(listOf("question"), opened)
            assertEquals(listOf("Closes at 08:15"), host.heard)
            if (joined) {
                assertTrue(host.actions.options.single().invoke())
                assertEquals(null to Input.Choose(0, 0), host.inputs.single())
            } else {
                assertTrue(host.actions.letTimePass.invoke())
                assertEquals(close to Input.Timeout(0), host.inputs.single())
            }
            assertEquals(1, host.exits)
            assertTrue(host.ticks.isEmpty())
        }
    }

    @Test fun silentReturnRestoresThePriorRouteWithoutAnExtraNoticeOrOpening() {
        val shell = AwayScene()
        val visit = SceneTransitions(PlaceSceneLayer(PlaceBackdrop(PlaceDef(run.place, "Room"))))
        assertNotNull(shell.enter(10, visit, "mark"))
        val host = Host(pending, restored = true)
        val release = host.view.holdForReturn()
        val routes = mutableListOf<String>()
        val phone = ReturnToPhone<String>(shell) {
            assertTrue(release())
            routes.add(it)
            host.present(Site.QUESTION_BAR)
        }
        assertNotNull(phone.present(10, false, "prior", emptyList(), false))
        assertNull(phone.stack)
        assertEquals(listOf("prior"), routes)
        host.lifecycle(0)
        assertNull(host.view.actions)
        assertTrue(host.heard.isEmpty())
        host.header(emptyList())
        host.tick(12_500)
        assertEquals(listOf("Half"), host.heard)
        assertTrue(host.actions.letTimePass.invoke())
        assertEquals(close to Input.Timeout(0), host.inputs.single())
    }
}
