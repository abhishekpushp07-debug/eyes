package studio.engine.director

import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import org.junit.Assert.*
import org.junit.Test
import studio.kernel.WallClock
import studio.script.model.ir.*

internal class PlaybackWaitTest {
    private val pin = ViewKey(ViewKind.PIN, "a")
    private val cue = ViewCue(pin)
    private var now = 0L
    private val clock = object : WallClock {
        override fun monotonicMs() = now
        override fun epochMs(): Long = error("no wall time")
    }

    @Test fun queuedReceiptWakeCannotPayTimeAgainOrReplaceAGatedTimer() = runBlocking {
        val inbox = Channel<Playback.() -> Unit>(Channel.UNLIMITED)
        val sleeps = mutableListOf<Long>()
        val player = Playback(clock) { sleeps += it }
        var sent = 0
        with(player) {
            visible = pin
            receipts.sent(2000)
            queue.add(ViewingStep<Playback>(7, cue) { sent++ })
            pump(this@runBlocking, inbox)
            yield()
            val stale = inbox.tryReceive().getOrThrow()
            now = 1500
            interrupt()
            gated = true
            visible = null
            pump(this@runBlocking, inbox)
            yield()
            val next = checkNotNull(timer)
            now = 2000
            stale()
            assertSame(next, timer)
            assertEquals(500L, receipts.nextDelayMs)
            inbox.tryReceive().getOrThrow().invoke(this)
            assertEquals(Receipt.DELIVERED, current.receipts[1])
            visible = pin
            pump(this@runBlocking, inbox)
            assertNull(timer)
            now = 2200
            gated = false
            pump(this@runBlocking, inbox)
            yield()
            assertEquals(listOf(2000L, 500L, 1800L), sleeps)
            assertEquals(0, sent)
            viewing.pause()
            interrupt()
            val snapshot = checkNotNull(viewing.capture())
            val late = inbox.tryReceive().getOrThrow()
            now = 90000
            val rebuilt = Playback(clock) { sleeps += it }
            rebuilt.queue.add(ViewingStep<Playback>(7, cue) { sent++ })
            assertTrue(rebuilt.viewing.restore(snapshot))
            rebuilt.visible = pin
            rebuilt.viewing.resume(pin)
            rebuilt.pump(this@runBlocking, inbox)
            yield()
            val armed = checkNotNull(rebuilt.timer)
            late.invoke(rebuilt)
            assertSame(armed, rebuilt.timer)
            assertTrue(rebuilt.current.receipts.isEmpty())
            assertEquals(1800L, sleeps.last())
            assertEquals(0, sent)
            now += 1800
            inbox.tryReceive().getOrThrow().invoke(rebuilt)
            rebuilt.pump(this@runBlocking, inbox)
            assertEquals(1, sent)
            assertTrue(rebuilt.queue.isEmpty())
            assertNull(rebuilt.timer)
        }
    }

    @Test fun commandThatClosesGateStopsInstantRevealInSameTurn() = runBlocking {
        val inbox = Channel<Playback.() -> Unit>(Channel.UNLIMITED)
        val player = Playback(clock) { error("instant must not arm") }
        val order = mutableListOf<Int>()
        with(player) {
            current = current.copy(pace = Pace.INSTANT)
            queue.add {
                order += 1
                gated = true
            }
            queue.add(ViewingStep<Playback>(7, cue) { order += 2 })
            pump(this@runBlocking, inbox)
            assertEquals(listOf(1), order)
            gated = false
            pump(this@runBlocking, inbox)
            assertEquals(listOf(1, 2), order)
        }
    }

    @Test fun recapObservesFocusLossWithoutChargingBackgroundTime() = runBlocking {
        val inbox = Channel<Playback.() -> Unit>(Channel.UNLIMITED)
        val sleeps = mutableListOf<Long>()
        val player = Playback(clock) { sleeps += it }
        var revealed = 0
        with(player) {
            visible = pin
            queue.add(ViewingStep<Playback>(7, cue) { revealed++ })
            pump(this@runBlocking, inbox)
            yield()
            val late = inbox.tryReceive().getOrThrow()
            now = 1500
            interrupt()
            waitingForRecap = true
            visible = null
            pump(this@runBlocking, inbox)
            assertNull(timer)
            now = 1700
            viewing.pause()
            val saved = checkNotNull(viewing.capture()).remaining
            assertEquals(18300L, saved.fallbackLeftMs)
            assertEquals(0L, saved.watchedMs)
            now += 90000
            visible = pin
            viewing.resume(visible)
            waitingForRecap = false
            pump(this@runBlocking, inbox)
            yield()
            late()
            assertEquals(listOf(2000L, 2000L), sleeps)
            assertEquals(0, revealed)
            now += 2000
            inbox.tryReceive().getOrThrow().invoke(this)
            pump(this@runBlocking, inbox)
            assertEquals(1, revealed)
        }
    }

    @Test fun synchronousRecapStopsTheNextCommandAndSuspendsReceiptScheduling() = runBlocking {
        val inbox = Channel<Playback.() -> Unit>(Channel.UNLIMITED)
        val player = Playback(clock) {}
        var revealed = 0
        with(player) {
            current = current.copy(pace = Pace.INSTANT)
            queue.add {
                waitingForRecap = true
                receipts.sent(500)
            }
            queue.add(ViewingStep<Playback>(7, cue) { revealed++ })
            pump(this@runBlocking, inbox)
            assertEquals(0, revealed)
            assertNull(timer)
            assertNull(viewing.capture())
            waitingForRecap = false
            pump(this@runBlocking, inbox)
            assertEquals(1, revealed)
            assertNotNull(timer)
            interrupt()
        }
    }

    @Test fun delayedGateWakePaysOverdueReadBeforeRecapRelease() = runBlocking {
        val inbox = Channel<Playback.() -> Unit>(Channel.UNLIMITED)
        val sleeps = mutableListOf<Long>()
        val player = Playback(clock) { sleeps += it }
        val observed = mutableListOf<Receipt?>()
        with(player) {
            visible = pin
            receipts.sent(delivery = 1000, read = 1250)
            queue.add(ViewingStep<Playback>(7, cue) { observed += current.receipts[1] })
            pump(this@runBlocking, inbox)
            yield()
            val retired = inbox.tryReceive().getOrThrow()
            now = 500
            interrupt()
            waitingForRecap = true
            gated = true
            visible = null
            pump(this@runBlocking, inbox)
            yield()
            now = 1350
            retired()
            inbox.tryReceive().getOrThrow().invoke(this)
            assertEquals(Receipt.READ, current.receipts[1])
            assertNull(receipts.nextDelayMs)
            gated = false
            visible = pin
            pump(this@runBlocking, inbox)
            assertNull(timer)
            now = 1950
            waitingForRecap = false
            pump(this@runBlocking, inbox)
            yield()
            assertTrue(observed.isEmpty())
            assertEquals(listOf(1000L, 500L, 1400L), sleeps)
            now = 3350
            inbox.tryReceive().getOrThrow().invoke(this)
            pump(this@runBlocking, inbox)
            assertEquals(listOf(Receipt.READ), observed)
            assertNull(timer)
        }
    }

    @Test fun earlyWakeDoesNotAdvanceReceiptAheadOfSettle() = runBlocking {
        val inbox = Channel<Playback.() -> Unit>(Channel.UNLIMITED)
        val sleeps = mutableListOf<Long>()
        val player = Playback(clock) { sleeps += it }
        with(player) {
            visible = pin
            receipts.sent(2000)
            queue.add(ViewingStep<Playback>(7, cue) { assertEquals(Receipt.DELIVERED, current.receipts[1]) })
            pump(this@runBlocking, inbox)
            yield()
            now = 1984
            inbox.tryReceive().getOrThrow().invoke(this)
            assertTrue(current.receipts.isEmpty())
            pump(this@runBlocking, inbox)
            yield()
            assertEquals(listOf(2000L, 16L), sleeps)
            assertEquals(1, queue.size)
            now = 2000
            inbox.tryReceive().getOrThrow().invoke(this)
            pump(this@runBlocking, inbox)
            assertTrue(queue.isEmpty())
            assertNull(timer)
        }
    }

    @Test fun lateSettleCannotPayClockDriftTwiceOnTheFirstOrdinaryReadWake() = runBlocking {
        val inbox = Channel<Playback.() -> Unit>(Channel.UNLIMITED)
        val delays = mutableListOf<Long>()
        val wait: suspend (Long) -> Unit = { duration ->
            delays += duration
            now += duration + if (delays.size == 1) 16L else 0L
        }
        val player = Playback(clock, ClockSleeper(clock, wait))
        with(player) {
            viewWait = wait
            visible = pin
            receipts.sent(delivery = 2000, read = 2060)
            queue.add(ViewingStep<Playback>(7, cue) { assertEquals(2016L, now) })
            pump(this@runBlocking, inbox)
            yield()
            inbox.tryReceive().getOrThrow().invoke(this)
            pump(this@runBlocking, inbox)
            assertTrue(queue.isEmpty())
            assertEquals(44L, receipts.nextDelayMs)
            yield()
            inbox.tryReceive().getOrThrow().invoke(this)
            assertEquals(listOf(2000L, 44L), delays)
            assertEquals(2060L, now)
            assertEquals(Receipt.READ, current.receipts[1])
            assertNull(receipts.nextDelayMs)
        }
    }

    @Test fun focusInterruptAfterLateSleepDoesNotShortenGatedReceipt() = runBlocking {
        val inbox = Channel<Playback.() -> Unit>(Channel.UNLIMITED)
        val delays = mutableListOf<Long>()
        val wait: suspend (Long) -> Unit = { duration ->
            delays += duration
            now += duration + if (delays.size == 1) 16L else 0L
        }
        val player = Playback(clock, ClockSleeper(clock, wait))
        var revealed = 0
        with(player) {
            viewWait = wait
            visible = pin
            receipts.sent(delivery = 1000, read = 1100)
            queue.add(ViewingStep<Playback>(7, cue) { revealed++ })
            pump(this@runBlocking, inbox)
            yield()
            val retired = inbox.tryReceive().getOrThrow()
            interrupt()
            gated = true
            visible = null
            pump(this@runBlocking, inbox)
            val armed = checkNotNull(timer)
            retired()
            assertSame(armed, timer)
            assertEquals(84L, receipts.nextDelayMs)
            yield()
            inbox.tryReceive().getOrThrow().invoke(this)
            assertEquals(listOf(1000L, 84L), delays)
            assertEquals(Receipt.READ, current.receipts[1])
            assertEquals(0, revealed)
            gated = false
            visible = pin
            pump(this@runBlocking, inbox)
            yield()
            inbox.tryReceive().getOrThrow().invoke(this)
            pump(this@runBlocking, inbox)
            assertEquals(3100L, now)
            assertEquals(1, revealed)
            assertNull(timer)
        }
    }
    @Test fun dispatchAfterRecapUsesOnlyRemainingSettleAndPreservesOrdinaryWait() = runBlocking {
        val inbox = Channel<Playback.() -> Unit>(Channel.UNLIMITED)
        val waits = mutableListOf<Long>()
        val player = Playback(clock) { waits += it; now += it }
        var revealedAt = -1L
        with(player) {
            visible = pin
            queue.add(ViewingStep<Playback>(7, cue) { revealedAt = now })
            pump(this@runBlocking, inbox)
            now = 300
            interrupt()
            waitingForRecap = true
            pump(this@runBlocking, inbox)
            now = 800
            waitingForRecap = false
            receipts.sent(1200, 1400)
            pump(this@runBlocking, inbox)
            now = 1150
            yield()
            inbox.tryReceive().getOrThrow().invoke(this)
            pump(this@runBlocking, inbox)
            assertEquals(2000L, revealedAt)
            assertEquals(Receipt.DELIVERED, current.receipts[1])
            now += 20
            yield()
            inbox.tryReceive().getOrThrow().invoke(this)
            assertEquals(listOf(850L, 200L), waits)
            assertEquals(Receipt.READ, current.receipts[1])
        }
    }

    @Test fun dispatchPastSettleQueuesWakeWithoutSleepingOrRevealingOutsideMailbox() = runBlocking {
        val inbox = Channel<Playback.() -> Unit>(Channel.UNLIMITED)
        var count = 0
        val waits = mutableListOf<Long>()
        with(Playback(clock) { waits += it }) {
            visible = pin
            queue.add(ViewingStep<Playback>(7, cue) { count++ })
            pump(this@runBlocking, inbox)
            now = 2100
            yield()
            assertTrue(waits.isEmpty())
            assertEquals(0, count)
            inbox.tryReceive().getOrThrow().invoke(this)
            pump(this@runBlocking, inbox)
            assertEquals(1, count)
            assertNull(timer)
        }
    }

    @Test fun interruptedDispatchRearmsFromRecapExitEvenWhenTimerSetupIsDelayed() = runBlocking {
        val inbox = Channel<Playback.() -> Unit>(Channel.UNLIMITED)
        val waits = mutableListOf<Long>()
        var armDelay = 0L
        val slowClock = object : WallClock {
            override fun monotonicMs() = now.also {
                now += armDelay
                armDelay = 0
            }
            override fun epochMs(): Long = error("no wall time")
        }
        var revealedAt = -1L
        with(Playback(slowClock) { waits += it; now += it }) {
            visible = pin
            queue.add(ViewingStep<Playback>(7, cue) { revealedAt = now })
            pump(this@runBlocking, inbox)
            now = 400
            interrupt()
            waitingForRecap = true
            visible = null
            pump(this@runBlocking, inbox)
            now = 900
            waitingForRecap = false
            visible = pin
            receipts.sent(2000)
            armDelay = 150
            pump(this@runBlocking, inbox)
            now = 1200
            yield()
            assertEquals(-1L, revealedAt)
            inbox.tryReceive().getOrThrow().invoke(this)
            pump(this@runBlocking, inbox)
            assertEquals(2900L, revealedAt)
            assertEquals(Receipt.DELIVERED, current.receipts[1])
            assertEquals(listOf(1700L), waits)
            assertTrue(inbox.tryReceive().isFailure)
            assertNull(timer)
        }
    }

    @Test fun focusLossAtGateExitPrecedesReceiptProcessingAndLateDispatch() = runBlocking {
        val inbox = Channel<Playback.() -> Unit>(Channel.UNLIMITED)
        val waits = mutableListOf<Long>()
        var reveals = 0
        with(Playback(clock) { waits += it; now += it }) {
            visible = pin
            queue.add(ViewingStep<Playback>(7, cue) { reveals++ })
            pump(this@runBlocking, inbox)
            now = 1000
            interrupt()
            gated = true
            receipts.sent(999)
            pump(this@runBlocking, inbox)
            now = 1999
            interrupt()
            assertEquals(Receipt.DELIVERED, current.receipts[1])
            gated = false
            visible = null
            // Processing the receipt crosses the former settle deadline.
            now = 2050
            pump(this@runBlocking, inbox)
            assertEquals(0, reveals)
            now = 2080
            yield()
            inbox.tryReceive().getOrThrow().invoke(this)
            pump(this@runBlocking, inbox)
            assertEquals(listOf(17920L), waits)
            assertEquals(20000L, now)
            assertEquals(1, reveals)
            assertNull(timer)
        }
    }

    @Test fun registrationAndBackgroundRetireOldWakesWithoutPayingPausedTime() = runBlocking {
        val inbox = Channel<Playback.() -> Unit>(Channel.UNLIMITED)
        val waits = mutableListOf<Long>()
        var reveals = 0
        with(Playback(clock) { waits += it }) {
            receipts.sent(4500)
            queue.add(ViewingStep<Playback>(7, cue) { reveals++ })
            pump(this@runBlocking, inbox)
            yield()
            val hiddenWake = inbox.tryReceive().getOrThrow()
            now = 1000
            visible = pin
            pump(this@runBlocking, inbox)
            yield()
            assertEquals(listOf(4500L, 2000L), waits)
            val visibleWake = inbox.tryReceive().getOrThrow()
            now = 2500
            viewing.pause()
            now = 92500
            hiddenWake()
            visibleWake()
            assertEquals(2000L, receipts.nextDelayMs)
            assertEquals(17500L, viewing.capture()?.remaining?.fallbackLeftMs)
            viewing.resume(pin)
            pump(this@runBlocking, inbox)
            yield()
            assertEquals(500L, waits.last())
            assertEquals(0, reveals)
            now += 500
            inbox.tryReceive().getOrThrow().invoke(this)
            pump(this@runBlocking, inbox)
            assertEquals(1, reveals)
            assertEquals(1500L, receipts.nextDelayMs)
            interrupt()
        }
    }

    @Test fun focusAndPauseAreSampledBeforeInterruptWork() {
        val queue = ArrayDeque<Playback.() -> Unit>()
        val drain = ViewingDrain(queue, clock, "session") { now += 50 }
        queue.add(ViewingStep<Playback>(7, cue) { fail("too early") })
        assertEquals(2000L, drain.beforeNext(pin, false))
        now = 1999
        drain.visibilityChanged(null)
        assertEquals(0L, drain.capture()?.remaining?.watchedMs)
        drain.pause()
        assertEquals(17951L, drain.capture()?.remaining?.fallbackLeftMs)
    }

    @Test fun slowCancellationCannotDeliverReceiptDuringBackgroundTransition() = runBlocking {
        val inbox = Channel<Playback.() -> Unit>(Channel.UNLIMITED)
        val waits = mutableListOf<Long>()
        var sent = 0
        with(Playback(clock) { waits += it }) {
            visible = pin
            receipts.sent(2100)
            queue.add(ViewingStep<Playback>(7, cue) { sent++ })
            viewWait = {
                suspendCancellableCoroutine<Unit> { sleep ->
                    sleep.invokeOnCancellation { now += 500 }
                }
            }
            pump(this@runBlocking, inbox)
            yield()
            now = 1900
            viewing.pause()
            assertEquals(2400L, now)
            assertEquals(200L, receipts.nextDelayMs)
            assertTrue(current.receipts.isEmpty())
            now += 90000
            viewWait = sleeper::sleep
            viewing.resume(pin)
            pump(this@runBlocking, inbox)
            yield()
            assertEquals(listOf(100L), waits)
            now += 100
            inbox.tryReceive().getOrThrow().invoke(this)
            pump(this@runBlocking, inbox)
            assertEquals(1, sent)
            assertEquals(100L, receipts.nextDelayMs)
            yield()
            now += 100
            inbox.tryReceive().getOrThrow().invoke(this)
            assertEquals(Receipt.DELIVERED, current.receipts[1])
        }
    }

    @Test fun focusLossInsidePauseCancellationCannotChargeTheRetiringTimerTwice() = runBlocking {
        val inbox = Channel<Playback.() -> Unit>(Channel.UNLIMITED)
        val waits = mutableListOf<Long>()
        with(Playback(clock) { waits += it }) {
            visible = pin
            receipts.sent(2100)
            queue.add(ViewingStep<Playback>(7, cue) { fail("lost focus") })
            viewWait = {
                suspendCancellableCoroutine<Unit> { sleep ->
                    sleep.invokeOnCancellation {
                        now += 500
                        visible = null
                    }
                }
            }
            pump(this@runBlocking, inbox)
            yield()
            now = 1900
            viewing.pause()
            assertNull(visible)
            assertEquals(200L, receipts.nextDelayMs)
            assertTrue(current.receipts.isEmpty())
            now += 90000
            viewWait = sleeper::sleep
            viewing.resume(visible)
            pump(this@runBlocking, inbox)
            yield()
            assertEquals(listOf(200L), waits)
            now += 200
            inbox.tryReceive().getOrThrow().invoke(this)
            assertEquals(Receipt.DELIVERED, current.receipts[1])
            assertEquals(17900L, viewing.capture()?.remaining?.fallbackLeftMs)
        }
    }
}
