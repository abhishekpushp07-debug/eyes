package studio.apps.chat

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.assertNull
import kotlin.test.assertNotNull
import studio.apps.chat.media.ClipBubble
import studio.apps.chat.media.WaitingPhoto
import studio.apps.chat.media.WaitingPhoto.Effect
import studio.apps.chat.media.WaitingPhoto.Preview
import studio.kernel.AssetId

class ClipBubbleTest {
    private val session = WaitingPhoto.Session()
    private val owner = checkNotNull(session.current)
    private val poster = AssetId("cover")
    private val wait = WaitingPhoto.Timing(10, 20, 5)
    private val visits = mutableListOf<ClipBubble.Visit>()
    private val route: (ClipBubble.Visit) -> Unit = { visits.add(it) }

    private fun arrive(timing: WaitingPhoto.Timing? = null, width: Int = 4): ClipBubble {
        val result = assertNotNull(owner.arrive("sample", "0:42", timing, 0))
        assertEquals(if (timing == null) listOf(Effect.CONTINUE) else emptyList(), result.effects)
        return ClipBubble(session, owner, result.bubble, poster, width, 2, "X")
    }

    private fun ClipBubble.press() = checkNotNull(tile(true, poster)?.tap)

    @Test fun fortyMessagesInBothDirectionsOnlyRequestPictures() {
        val rows = List(40) { arrive(width = if (it % 2 == 0) 1 else 4) }
        for (row in rows + rows.reversed()) {
            val initial = assertNotNull(row.tile(true, null))
            assertNull(initial.poster)
            assertTrue(initial.showPlay)
            assertEquals("X", initial.caption)
            assertNull(row.tile(true, AssetId("other"))?.poster)
            assertEquals(poster, row.tile(true, poster)?.poster)
            assertTrue(row.tick(40, route).isEmpty())
        }
        assertEquals(0.5f, rows.first().tile(true, null)?.aspect)
        assertEquals(2f, rows.last().tile(true, null)?.aspect)
        assertTrue(visits.isEmpty())
    }

    @Test fun closedGridCannotExposeTheFullPosterCaptionOrShareAction() {
        val row = arrive(wait)
        for (glass in listOf(true, false)) {
            val tile = assertNotNull(row.tile(glass, poster))
            assertEquals(if (glass) Preview.GLASS else Preview.FLAT_TINT, tile.preview)
            assertNull(tile.poster)
            assertNull(tile.caption)
            assertEquals("0:42", tile.length)
        }
        assertNull(row.shared())
        row.tap(row.press(), 1, route)
        assertEquals(owner.viewer, row.shared())
        assertTrue(assertNotNull(row.tile(false, poster)).showPlay)
    }

    @Test fun manualAndFallbackReleaseTheSameSuccessorOnceAtCloseOrDwell() {
        fun run(manual: Boolean): List<String> {
            val row = arrive(wait)
            val story = mutableListOf("clip")
            val key = row.press()
            assertTrue(row.tick(9, route).isEmpty())
            assertEquals(listOf(Effect.NUDGE), row.tick(10, route))
            assertTrue(row.tick(18, route).isEmpty())
            val opened = if (manual) row.tap(key, 19, route) else row.tick(20, route)
            assertEquals(listOf(if (manual) Effect.OPEN_MANUAL else Effect.OPEN_FALLBACK), opened)
            assertTrue(row.tap(key, 20, route).isEmpty())
            assertTrue(row.tick(23, route).isEmpty())
            val visit = visits.single()
            val released = if (manual) row.closed(visit, 23) else row.tick(25, route)
            assertEquals(listOf(Effect.CONTINUE), released)
            released.forEach { story.add("next") }
            assertTrue(row.closed(visit, 26).isEmpty())
            assertTrue(row.tick(27, route).isEmpty())
            visits.clear()
            return story
        }
        assertEquals(run(true), run(false))
    }

    @Test fun fallbackWinsEqualityAndZeroDwellRoutesBeforeContinue() {
        val row = arrive(wait.copy(viewingMs = 0))
        val effects = row.tap(row.press(), 20, route)
        assertEquals("sample", visits.single().clip.value)
        assertEquals(listOf(Effect.OPEN_FALLBACK, Effect.CONTINUE), effects)
        assertTrue(row.tick(20, route).isEmpty())
        assertEquals(false, row.delete())
        row.closed(visits.single(), 21)
        assertTrue(row.delete())
        assertNull(owner.viewer)
    }

    @Test fun oldVisitCannotCloseOrMarkItsReplacementOrAnotherArrival() {
        val row = arrive()
        val other = arrive()
        row.tap(row.press(), 1, route)
        val old = visits.single()
        row.closed(old, 2)
        row.tap(row.press(), 3, route)
        row.ended(old)
        row.closed(old, 4)
        assertNull(row.tile(true, poster)?.tap)
        assertEquals(false, row.tile(true, poster)?.watched)
        other.ended(visits.last())
        assertEquals(false, other.tile(true, poster)?.watched)
        row.ended(visits.last())
        assertEquals(true, row.tile(true, poster)?.watched)
    }

    @Test fun deletionRetiresTheMessageButAnIndependentPinKeepsItsRoute() {
        val row = arrive()
        row.tap(row.press(), 1, route)
        val visit = visits.single()
        val pin = visit.clip to 31
        row.closed(visit, 2)
        val stale = row.press()
        assertTrue(row.delete())
        row.tap(stale, 3, route)
        row.ended(visit)
        assertNull(row.shared())
        assertNull(row.tile(true, poster))
        assertEquals(1, visits.size)
        assertEquals(AssetId("sample") to 31, pin)
    }

    @Test fun retiredSessionCannotNavigateAnAlreadyRevealedClip() {
        val row = arrive()
        val stale = row.press()
        val pause = assertNotNull(session.pause(owner, 1))
        assertTrue(session.resume(assertNotNull(session.restore(pause)), 0))
        row.tap(stale, 2, route)
        assertNull(row.shared())
        assertNull(row.tile(true, poster))
        assertTrue(visits.isEmpty())
    }
}
