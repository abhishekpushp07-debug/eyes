package check

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import studio.engine.director.AwayQueue
import studio.engine.director.SceneRun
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

internal class ReturnQueueTest {
    @Test fun compareAndConsumeBeforePresentationIncludingAJoinedReturn() {
        val run = SceneRun(PlaceId("hall"), null, SceneRun.Phone.AWAY, null, AttentionMode.FREE)
        val visit = SceneTransitions(PlaceSceneLayer(PlaceBackdrop(PlaceDef(run.place, "Hall"))))
        val shell = AwayScene()
        val opened = mutableListOf<String>()
        val phone = ReturnToPhone<String>(shell, opened::add)
        val id = 1L
        val queue = assertNotNull(AwayQueue.begin<Timed<String>>(id, false))
        shell.enter(id, visit, "mark")
        val held = AwayQueue.Due(1, StoryInstant(8), AwayQueue.Reminder(1))
        val pending = assertNotNull(queue.hold(id, held))
        val joined = run.copy(mode = SceneRun.Phone.IN_HAND)
        val step = assertNotNull(pending.step(3, run, run, joined, null))
        assertEquals(AwayQueue.PhoneReturns(1), step.signals.last())
        val a = Timed(Arrival(1, "a", "A", "1"), held.at)
        val b = Timed(Arrival(2, "b", "B", "2"), StoryInstant(7))
        val drained = assertNotNull(step.queue.delivered(id, held, listOf(a)))
        var saved: AwayQueue<Timed<String>>? = drained
        var retained = false
        fun attempt() = drained.finish(id, listOf(b)) { expected, _ ->
            if (!retained || saved !== expected) return@finish false
            saved = null
            true
        }
        assertNull(attempt())
        assertNull(phone.stack)
        assertFalse(shell.frame.phoneVisible)
        retained = true
        val result = assertNotNull(attempt())
        assertNull(attempt())
        assertNotNull(phone.present(result.departure, true, "prior", result.notices, result.requestCue))
        assertNull(visit.handle)
        val stack = assertNotNull(phone.stack)
        assertEquals(listOf(a, b), stack.rows)
        var requests = 0
        repeat(2) { phone.wakeAndCue(stack) { requests++ } }
        assertEquals(1, requests)
        assertTrue(phone.choose(stack, 0))
        assertNotNull(visit.handle)
        assertEquals(listOf("a"), opened)
    }
}
