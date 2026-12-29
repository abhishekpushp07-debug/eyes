package check

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import studio.engine.director.SceneRun
import studio.kernel.PlaceId
import studio.kernel.StoryClock
import studio.kernel.ThreadId
import studio.script.model.AttentionMode
import studio.script.model.PlaceDef
import studio.ui.phone.scene.PlaceBackdrop
import studio.ui.phone.scene.PlaceSceneLayer
import studio.ui.phone.scene.SceneTransitions

class SceneTransitionRunTest {
    @Test fun followWaitSurvivesThePhoneRoundTripWithoutASecondHeadingOrAnotherAdvance() {
        val hall = PlaceDef(PlaceId("hall"), "Hall")
        val run = SceneRun(hall.id, null, SceneRun.Phone.IN_HAND, hall.name, AttentionMode.FOLLOW)
        val inbox = ThreadId("inbox")
        val batch = run.step(5, null, run, inbox, null)
        val start = batch.first() as SceneRun.SceneStarts
        val wait = batch.last() as SceneRun.Notice
        val layer = PlaceSceneLayer(PlaceBackdrop(hall))
        val visit = SceneTransitions(layer)
        val time = StoryClock(400)
        val inHand = start.mode == SceneRun.Phone.IN_HAND
        assertEquals(SceneTransitions.Heading(hall.name, time), visit.stage(inHand, start.heading, time))
        val stale = layer.bind { error("stale advance") }
        assertTrue(checkNotNull(visit.handle).press())
        assertTrue(run.step(5, null, run, inbox, null, wait.seq).isEmpty())
        assertEquals(listOf(SceneRun.Reveal(6)), run.step(5, null, run, inbox, inbox, wait.seq))
        assertTrue(checkNotNull(visit.handle).press())
        stale()
        assertNull(visit.stage(inHand, start.heading, time))
        val revealed = mutableListOf<SceneRun.Signal>()
        val tap = layer.bind { revealed += run.step(6, run, null, null, null) }
        tap()
        tap()
        assertEquals(listOf(SceneRun.Reveal(7), SceneRun.SceneEnds), revealed)
        visit.leave()
        assertNull(visit.handle)
    }
}
