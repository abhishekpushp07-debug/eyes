package studio.engine

import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import studio.engine.director.ClockSleeper
import studio.engine.director.Sleeper
import studio.kernel.WallClock
import org.junit.Assert.*
import org.junit.Test
import studio.engine.director.AwaitView
import studio.engine.director.ViewWait
import studio.engine.director.ViewingDrain
import studio.engine.director.ViewingStep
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

    private class Time(var now: Long = 0L) : WallClock {
        override fun monotonicMs() = now
        override fun epochMs(): Long = error("wall time must not affect reveals")
    }

    @Test fun earlyAndRetiredWakeupsReturnToTheMailboxBeforeReveal() = runBlocking {
        val clock = Time()
        val commands = Channel<Unit.() -> Unit>(Channel.UNLIMITED)
        val wait = ViewWait.start(7, cue, null, 0)
        val delays = mutableListOf<Long>()
        val sleeper = ClockSleeper(clock) { delays.add(it) }
        var view: ViewKey? = null
        var sent = 0
        fun schedule() = wait.schedule(this, clock, sleeper, commands, { 7 }, { view }, { false }) { sent++ }
        schedule()
        yield()
        val stale = commands.tryReceive().getOrThrow()
        clock.now = 500L
        view = pin
        schedule()
        stale(Unit)
        yield()
        clock.now = 2499L
        commands.tryReceive().getOrThrow()(Unit)
        yield()
        assertEquals(listOf(20000L, 2000L, 1L), delays)
        assertEquals(0, sent)
        clock.now++
        val current = commands.tryReceive().getOrThrow()
        current(Unit)
        current(Unit)
        assertEquals(1, sent)
        assertNull(wait.checkpoint(clock.now))
    }

    @Test fun pausedJobIsCancelledAndAReplacementHeadCannotReceiveItsWake() = runBlocking {
        val clock = Time()
        val commands = Channel<Unit.() -> Unit>(Channel.UNLIMITED)
        val wait = ViewWait.start(7, cue, pin, 0)
        var cancelled = false
        val sleeper = Sleeper {
            try {
                awaitCancellation()
            } finally {
                cancelled = true
            }
        }
        var head = 7
        fun schedule(timer: Sleeper) =
            wait.schedule(this, clock, timer, commands, { head }, { pin }, { false }) { error("unexpected reveal") }
        schedule(sleeper)
        yield()
        wait.pause(900L)
        yield()
        assertTrue(cancelled)
        assertTrue(commands.tryReceive().isFailure)
        clock.now = 80000L
        wait.resume(clock.now, pin)
        schedule(Sleeper { assertEquals(1100L, it) })
        yield()
        head++
        clock.now += 1100L
        commands.tryReceive().getOrThrow()(Unit)
        assertNull(wait.checkpoint(clock.now))
    }

    private inner class Player(val time: Time, token: String = "run") {
        val queue = ArrayDeque<Player.() -> Unit>()
        val drain = ViewingDrain(queue, time, token) {}
        val seen = mutableListOf<Int>()

        fun item(seq: Int, stage: ViewCue = cue) {
            queue.add(ViewingStep(seq, stage) { seen.add(seq) })
        }

        fun pump(view: ViewKey?, instant: Boolean = false): Long? {
            while (queue.isNotEmpty()) {
                drain.beforeNext(view, instant)?.let { return it }
                queue.removeFirst().invoke(this)
            }
            return null
        }
    }

    @Test fun onlyTheMatchingQueuedRevealWaitsAndEachHeadStartsItsOwnClock() {
        for (view in listOf(pin, file)) {
            val player = Player(Time())
            player.queue.add { seen.add(1) }
            player.item(2)
            player.queue.add { seen.add(3) }
            player.item(4)
            val first = if (view == pin) 2000L else 20000L
            assertEquals(first, player.pump(view))
            assertEquals(listOf(1), player.seen)
            player.time.now = first - 1
            assertEquals(1L, player.pump(view))
            player.time.now++
            assertEquals(first, player.pump(view))
            assertEquals(listOf(1, 2, 3), player.seen)
            assertNull(player.pump(view, instant = true))
            assertEquals(listOf(1, 2, 3, 4), player.seen)
            assertNull(player.drain.capture())
        }
    }

    @Test fun restoreRequiresSameQueueTokenSequenceAndStageAndExcludesPausedTime() {
        val old = Player(Time())
        old.item(7)
        old.pump(null)
        old.time.now = 17900
        old.drain.pause()
        old.time.now = 95000
        val snapshot = old.drain.capture()!!
        val fresh = Player(Time())
        fresh.item(7)
        assertFalse(fresh.drain.restore(snapshot.copy(token = "other")))
        assertFalse(fresh.drain.restore(snapshot.copy(cue = ViewCue(file))))
        assertFalse(fresh.drain.restore(snapshot.copy(remaining = snapshot.remaining.copy(seq = 8))))
        assertTrue(fresh.drain.restore(snapshot))
        assertFalse(fresh.drain.restore(snapshot))
        fresh.time.now = 40000
        assertEquals(snapshot, fresh.drain.capture())
        fresh.drain.resume(null)
        assertEquals(2100L, fresh.pump(null))
        fresh.time.now += 2100
        assertNull(fresh.pump(null))
        assertEquals(listOf(7), fresh.seen)
    }

    @Test fun equalReplacementDoesNotInheritTimeFromRemovedCommand() {
        val player = Player(Time())
        player.item(7)
        player.pump(pin)
        player.time.now = 1999
        player.queue.clear()
        player.item(7)
        assertNull(player.drain.capture())
        assertEquals(2000L, player.pump(pin))
        player.time.now++
        assertEquals(1999L, player.pump(pin))
        assertTrue(player.seen.isEmpty())
    }

    @Test fun receiptAndPresenceWakesDoNotRestartTheHeadOrHideANewDelay() {
        val player = Player(Time())
        var receipt: Long? = 350
        var presence = 800L
        var ordinary = Long.MAX_VALUE
        var steps = 0
        fun tick() = player.drain.pump(
            player, { ordinary == Long.MAX_VALUE }, { pin }, { false }, { steps++ },
        ) { minOf(ordinary, receipt ?: Long.MAX_VALUE, presence) }

        player.item(1)
        player.queue.add { ordinary = 90 }
        player.item(2)
        assertEquals(350L, tick())
        player.time.now = 350
        receipt = null
        presence = 450
        assertEquals(450L, tick())
        player.time.now = 800
        presence = 2500
        assertEquals(1200L, tick())
        assertEquals(0, steps)
        player.time.now = 2000
        assertEquals(90L, tick())
        assertEquals(2, steps)
        assertEquals(listOf(1), player.seen)
        player.time.now += 90
        ordinary = Long.MAX_VALUE
        assertEquals(2000L, tick())
    }

    @Test fun focusGateDoesNotArmAnUnreachedStepAndPauseSuppressesAllWakes() {
        val player = Player(Time())
        player.item(4)
        var gated = true
        var instant = false
        fun tick() = player.drain.pump(player, { !gated }, { pin }, { instant }, {}) {
            if (gated) 500L else Long.MAX_VALUE
        }
        assertEquals(500L, tick())
        assertNull(player.drain.capture())
        player.time.now += 500
        gated = false
        assertEquals(2000L, tick())
        player.drain.pause()
        player.time.now += 30000
        instant = true
        assertEquals(Long.MAX_VALUE, tick())
        assertTrue(player.seen.isEmpty())
        player.drain.resume(pin)
        assertEquals(Long.MAX_VALUE, tick())
        assertEquals(listOf(4), player.seen)
    }

    @Test fun synchronousPauseInsideACommandStopsDrainBeforeTheNextItem() {
        val player = Player(Time())
        player.queue.add { drain.pause() }
        player.item(3)
        fun tick() = player.drain.pump(player, { true }, { pin }, { false }, {}) { 3000L }
        assertEquals(Long.MAX_VALUE, tick())
        assertNull(player.drain.capture())
        player.drain.resume(pin)
        assertEquals(2000L, tick())
        assertTrue(player.seen.isEmpty())
    }

    @Test fun focusLossDuringAGateBreaksSettleEvenWhenReceiptAndSettleWereDueTogether() {
        val player = Player(Time())
        player.item(7)
        var gate = false
        var screen = pin
        var receipt = 2000L
        fun tick() = player.drain.pump(player, { !gate }, { screen }, { false }, {}) { receipt }
        assertEquals(2000L, tick())
        player.time.now = 1500
        receipt = 500L
        gate = true
        screen = file
        assertEquals(500L, tick())
        player.time.now = 2000
        receipt = Long.MAX_VALUE
        screen = pin
        assertEquals(Long.MAX_VALUE, tick())
        assertTrue(player.seen.isEmpty())
        player.time.now = 2200
        gate = false
        assertEquals(1800L, tick())
        assertEquals(17800L, player.drain.capture()!!.remaining.fallbackLeftMs)
        player.time.now = 4000
        assertEquals(Long.MAX_VALUE, tick())
        assertEquals(listOf(7), player.seen)
    }
}
