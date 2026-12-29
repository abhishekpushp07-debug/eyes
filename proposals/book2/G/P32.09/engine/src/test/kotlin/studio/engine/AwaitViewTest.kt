package studio.engine

import org.junit.Assert.*
import org.junit.Test
import studio.engine.director.AwaitView
import studio.engine.director.ViewWait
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

    @Test fun mailboxUsesElapsedVisibilityAndRejectsReplacedWake() {
        val wait = ViewWait.start(8, cue, file, 100)
        fun pump(now: Long, target: ViewKey?) = wait.pump(now, 8, target, false) { fail() }!!
        val fallback = pump(100, file)
        assertEquals(20000L, fallback.delayMs)
        val settle = pump(500, pin)
        assertEquals(2000L, settle.delayMs)
        val left = pump(2300, file)
        assertEquals(17800L, left.delayMs)
        assertFalse(wait.accept(settle))
        assertFalse(wait.accept(fallback))
        assertTrue(wait.accept(left))
        assertFalse(wait.accept(left))
        assertEquals(2000L, pump(2600, pin).delayMs)
    }

    @Test fun pausedCheckpointRebasesOnFreshClockAndReleasesOnce() {
        val wait = ViewWait.start(8, cue, pin, 400)
        val first = wait.pump(400, 8, pin, false) { fail() }!!
        wait.pause(1900)
        assertFalse(wait.accept(first))
        assertNull(wait.pump(2100, 8, null, true) { fail() })
        val saved = wait.checkpoint(30000)!!
        assertEquals(18500L, saved.fallbackLeftMs)
        val resumed = ViewWait.restore(8, cue, saved, 0)!!
        resumed.resume(5000, pin)
        val last = resumed.pump(5000, 8, pin, false) { fail() }!!
        assertEquals(500L, last.delayMs)
        assertTrue(resumed.accept(last))
        var arrivals = 0
        assertNull(resumed.pump(5500, 8, null, false) {
            arrivals++
            resumed.pump(5500, 8, pin, true) { fail() }
        })
        assertEquals(1, arrivals)
        assertNull(resumed.checkpoint(6000))
    }

    @Test fun instantAndReplacementRetireBeforeDispatch() {
        for (head in listOf(8, 9)) {
            val wait = ViewWait.start(8, cue, null, 0)
            val old = wait.pump(0, 8, null, false) { fail() }!!
            var count = 0
            assertNull(wait.pump(1, head, pin, true) { count++ })
            assertEquals(if (head == 8) 1 else 0, count)
            assertFalse(wait.accept(old))
            wait.resume(100, pin)
            assertNull(wait.pump(101, 8, pin, true) { fail() })
        }
    }

    @Test fun snapshotDuringWaitDoesNotResetItsDeadline() {
        val wait = ViewWait.start(8, cue, null, 1000)
        val wake = wait.pump(1000, 8, null, false) { fail() }!!
        assertEquals(100L, wait.checkpoint(20900)!!.fallbackLeftMs)
        assertTrue(wait.accept(wake))
        val early = wait.pump(20900, 8, pin, false) { fail() }!!
        assertEquals(100L, early.delayMs)
        assertTrue(wait.accept(early))
        var fired = false
        wait.pump(21000, 8, pin, false) { fired = true }
        assertTrue(fired)
    }
}
