package studio.apps.calls

import org.junit.Assert.*
import org.junit.Test
import studio.apps.calls.ConnectedReturn.Fence
import studio.apps.calls.ConnectedReturn.Reveal
import studio.apps.calls.RealInterruptions.Receipt
import studio.apps.calls.RealInterruptions.Status
import studio.media.audio.SpokenResult

class RetainedVisitTest {
    @Test fun aCopiedSelectionCannotSpendTheRevealOrStartTheCachedLine() = with(CachedVisitTest.Call()) {
        val from = selected
        val active = record
        start(2, first, old, active)
        val late = checkNotNull(clips.listener)
        clips.drain(true)
        lateinit var paused: Receipt
        loseMoveReply = true
        assertNull(first.advance(old) {
            paused = record
            selected = from.copy(line = line.copy(id = "L4"))
        })
        assertEquals(active.copy(revision = 2, status = Status.Paused), paused)
        val moved = paused.copy(frame = paused.frame.copy(lineId = "L4"), revision = 3)
        assertEquals(moved, record)
        val reveal = Reveal(paused, from, selected, grant)
        val fence = Fence(paused, call, audio, path, grant)
        val copy = ConnectedReturn(selector, journal, audio, from.copy()) { selected }
        val impostor = reveal.resume(copy, fence)
        if (impostor != null) {
            val listener = gain(impostor)
            start(3, impostor, listener, record)
        }
        assertEquals("A copied selection queued the cached line", 1, clips.plays)
        assertNull(impostor)
        assertEquals(moved, record)
        assertNull(clips.listener)
        val writer = ConnectedReturn(selector, journal, audio, from) { selected }
        val second = checkNotNull(reveal.resume(writer, fence))
        assertNull(reveal.resume(writer, fence))
        val fresh = gain(second)
        val renewed = moved.copy(revision = 4, status = Status.Active)
        assertEquals(renewed, second.speechReceipt(fresh, grant))
        start(3, first, old, active)
        start(3, second, fresh, renewed)
        val drain = checkNotNull(clips.listener)
        old.loss()
        late(false)
        late(true)
        assertSame(drain, clips.listener)
        assertEquals(renewed, second.speechReceipt(fresh, grant))
        assertEquals(300L, clips.positionMs)
        assertEquals(400, clips.endMs)
        assertEquals(30, clips.endFadeMs)
        assertEquals(1, clips.opens)
        assertEquals(2, clips.plays)
        assertEquals(0, clips.cuts)
        assertEquals(1, mixes.count { it.blip == "connect" })
        clips.drain(true)
        assertEquals(listOf(SpokenResult.Played, SpokenResult.Shown, SpokenResult.Played), results)
        assertSame(grant, path.current.value)
        fresh.loss()
        assertTrue(audio.end(call))
        assertNull(path.current.value)
    }
}
