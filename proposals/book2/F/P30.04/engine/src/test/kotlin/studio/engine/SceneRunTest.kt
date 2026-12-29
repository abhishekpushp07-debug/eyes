package studio.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import studio.engine.director.SceneRun
import studio.engine.director.SceneRun.Banner
import studio.engine.director.SceneRun.Notice
import studio.engine.director.SceneRun.Phone
import studio.engine.director.SceneRun.Reveal
import studio.engine.director.SceneRun.SceneEnds
import studio.engine.director.SceneRun.SceneStarts
import studio.kernel.PlaceId
import studio.kernel.ThreadId
import studio.script.model.AttentionMode

class SceneRunTest {
    private val a = ThreadId("a")
    private val b = ThreadId("b")
    private val free = SceneRun(PlaceId("hall"), "east", Phone.IN_HAND, "H", AttentionMode.FREE)
    private val follow = free.copy(attention = AttentionMode.FOLLOW)
    private val start = SceneStarts(free.place, free.spot, free.mode, free.heading)
    private val threads = listOf(null, a, null, b, null)

    @Test fun freeRevealsInOrderAndBannersFollowTheirMessages() {
        val signals = threads.flatMapIndexed { index, thread ->
            free.step(index, free.takeIf { index > 0 }, free.takeIf { index < 4 }, thread, null)
        }
        assertEquals(
            listOf(start, Reveal(1), Reveal(2), Banner(2, a), Reveal(3), Reveal(4), Banner(4, b), Reveal(5), SceneEnds),
            signals,
        )
    }

    @Test fun followBlocksAtTheFirstThreadAndResumesFromTheDirectorsPrefix() {
        assertEquals(listOf(start, Reveal(1)), follow.step(0, null, follow, null, null))
        assertEquals(listOf(Notice(2, a)), follow.step(1, follow, follow, a, null))
        assertTrue(follow.step(1, follow, follow, a, b, waitingSeq = 2).isEmpty())
        assertEquals(listOf(Reveal(2)), follow.step(1, follow, follow, a, a, waitingSeq = 2))
        assertEquals(listOf(Reveal(3)), follow.step(2, follow, follow, null, null))
        assertEquals(listOf(Notice(4, b)), follow.step(3, follow, follow, b, a, waitingSeq = 2))
        assertEquals(listOf(Reveal(4)), follow.step(3, follow, follow, b, b, waitingSeq = 4))
        assertEquals(listOf(Reveal(5), SceneEnds), follow.step(4, follow, null, null, null))
    }

    @Test fun aSingleWaitingItemStartsAndEndsExactlyOnceEvenAfterRestore() {
        assertEquals(listOf(start, Notice(9, b)), follow.step(8, null, null, b, null))
        val restored = follow.copy()
        assertTrue(restored.step(8, null, null, b, null, waitingSeq = 9).isEmpty())
        assertEquals(listOf(Reveal(9), SceneEnds), restored.step(8, null, null, b, b, waitingSeq = 9))
    }

    @Test fun selectedAdjacentSpansShareStagingButKeepTheirOwnAttention() {
        val next = follow.copy(heading = "ignored")
        assertEquals(listOf(start, Reveal(4)), free.step(3, null, next, null, null))
        assertEquals(listOf(Notice(5, a)), next.step(4, free, null, a, null))
        assertEquals(listOf(Reveal(5), SceneEnds), next.step(4, free, null, a, a, waitingSeq = 5))
        for (other in listOf(null, free.copy(spot = null), free.copy(place = PlaceId("court")))) {
            assertEquals(listOf(Reveal(6), SceneEnds), free.step(5, free, other, null, null))
            assertEquals(listOf(start, Reveal(8)), free.step(7, other, free, null, null))
        }
    }

    @Test fun awayPublishesOnlyTheStagingAndTheRevealedSequence() {
        val away = free.copy(mode = Phone.AWAY, heading = null)
        assertEquals(
            listOf(start.copy(mode = Phone.AWAY, heading = null), Reveal(1), SceneEnds),
            away.step(0, null, null, null, a),
        )
    }
}
