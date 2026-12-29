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
            receipts.nextDelayMs = 2000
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
            assertEquals(1500L, current.receipts)
            inbox.tryReceive().getOrThrow().invoke(this)
            assertEquals(2000L, current.receipts)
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
            assertEquals(0L, rebuilt.current.receipts)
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
                receipts.nextDelayMs = 500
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
}
