package check

import kotlin.test.Test
import kotlin.test.assertEquals
import studio.engine.director.SceneRun
import studio.kernel.PlaceId
import studio.kernel.ThreadId
import studio.script.model.AttentionMode
import studio.script.model.PlaceDef
import studio.ui.phone.scene.PlaceBackdrop
import studio.ui.phone.scene.PlaceSceneLayer

class SceneLayerRunTest {
    @Test fun eachLiveTapRequestsOneItemAndCannotBypassAFocusWait() {
        val place = PlaceDef(PlaceId("hall"), "Hall")
        val run = SceneRun(place.id, null, SceneRun.Phone.IN_HAND, null, AttentionMode.FOLLOW)
        val layer = PlaceSceneLayer(PlaceBackdrop(place))
        val thread = ThreadId("inbox")
        val shown = mutableListOf<Int>()
        var calls = 0
        fun reveal(step: List<SceneRun.Signal>) {
            calls++
            shown += step.filterIsInstance<SceneRun.Reveal>().single().seq
        }
        lateinit var first: () -> Unit
        first = layer.bind {
            first()
            reveal(run.step(shown.size, null, run, null, null))
        }
        first()
        first()
        assertEquals(listOf(1), shown)
        val stale = layer.bind { error("covered") }
        val notice = run.step(shown.size, run, run, thread, null).single() as SceneRun.Notice
        val waiting = layer.bind(null)
        stale()
        waiting()
        assertEquals(1, calls)
        reveal(run.step(shown.size, run, run, thread, thread, notice.seq))
        val next = layer.bind { reveal(run.step(shown.size, run, null, null, null)) }
        first()
        next()
        next()
        assertEquals(listOf(1, 2, 3), shown)
        assertEquals(3, calls)
    }
}
