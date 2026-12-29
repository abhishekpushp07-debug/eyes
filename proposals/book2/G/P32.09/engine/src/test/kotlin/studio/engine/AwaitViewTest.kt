package studio.engine

import org.junit.Assert.*
import org.junit.Test
import studio.engine.director.AwaitView
import studio.script.model.ir.ViewCue
import studio.script.model.ir.ViewKey
import studio.script.model.ir.ViewKind

internal class AwaitViewTest {
    private val pin = ViewKey(ViewKind.PIN, "a")
    private val file = ViewKey(ViewKind.FILE, "a")
    private val cue = ViewCue(pin)

    @Test fun oneHeadTwoArrivalTimes() {
        fun play(visible: ViewKey?, delay: Long): List<Long> {
            val queue = ArrayDeque(listOf(7L, 9L))
            val revealed = mutableListOf<Long>()
            val wait = AwaitView(queue.first(), cue, visible)
            assertEquals(delay, wait.delayMs(false))
            wait.advance(delay - 1)
            assertFalse(wait.canReveal(queue.first(), false))
            wait.advance(1)
            assertTrue(wait.canReveal(queue.first(), false))
            revealed.add(queue.removeFirst())
            assertFalse(wait.canReveal(queue.first(), false))
            revealed.add(queue.removeFirst())
            return revealed
        }
        assertEquals(listOf(7L, 9L), play(pin, 2000))
        assertEquals(play(pin, 2000), play(file, 20000))
    }

    @Test fun interruptionsResetSettleOnly() {
        val wait = AwaitView(4, cue, pin)
        wait.advance(1700)
        wait.focus(null)
        wait.advance(100)
        wait.focus(pin)
        wait.advance(300)
        wait.focus(pin)
        assertEquals(1700L, wait.delayMs(false))
        assertEquals(17900L, wait.save().fallbackLeftMs)
    }

    @Test fun fallbackWinsNearDeadlineAndSurvivesRestore() {
        val wait = AwaitView(4, cue, null)
        wait.advance(19500)
        val restored = requireNotNull(AwaitView.restore(4, cue, wait.save()))
        restored.advance(Long.MAX_VALUE)
        restored.resume(pin)
        assertEquals(500L, restored.delayMs(false))
        restored.advance(500)
        assertTrue(restored.canReveal(4, false))
    }

    @Test fun pausedTimeDoesNotCount() {
        val wait = AwaitView(4, cue, pin)
        wait.advance(1300)
        wait.pause()
        wait.focus(null)
        wait.advance(10000)
        assertNull(wait.delayMs(true))
        wait.resume(pin)
        assertEquals(700L, wait.delayMs(false))
        val restored = requireNotNull(AwaitView.restore(4, cue, wait.save()))
        restored.resume(file)
        restored.focus(pin)
        assertEquals(2000L, restored.delayMs(false))
    }

    @Test fun instantNeverAuthorizesAnotherItem() {
        val wait = AwaitView(4, cue, null)
        assertTrue(wait.canReveal(4, true))
        assertFalse(wait.canReveal(5, true))
    }

    @Test fun wrongHeadAndImpossibleTimeRejected() {
        val saved = AwaitView(7, cue, pin).save()
        assertNull(AwaitView.restore(8, cue, saved))
        assertNull(AwaitView.restore(7, cue, saved.copy(watchedMs = 1)))
        assertNull(AwaitView.restore(7, cue, saved.copy(fallbackLeftMs = -1)))
    }

    @Test fun settledStateIsSticky() {
        val wait = AwaitView(4, cue, pin)
        wait.advance(Long.MAX_VALUE)
        wait.focus(null)
        val restored = requireNotNull(AwaitView.restore(4, cue, wait.save()))
        restored.resume(file)
        restored.advance(10)
        assertTrue(restored.canReveal(4, false))
    }
}
