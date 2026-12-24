package studio.apps.chat

import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.Dispatchers
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.LoopBudget
import studio.apps.chat.media.LoopClip
import studio.apps.chat.media.LoopMode
import studio.apps.chat.media.LoopPlayback
import studio.apps.chat.media.LoopRuntime
import studio.apps.chat.media.LoopSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Tiny synthetic reservation, row number and visibility fractions.
class LoopRuntimeReplacementTest {
    private val first = LoopSource(7L, LoopClip(128L, 600L, 512L), IntSize(8, 8), Dispatchers.Default) { null }
    private val next = first.copy(bytes = { byteArrayOf() })
    private val budget = Reservations()
    private val runtime = LoopRuntime(budget)

    @Test
    fun compareFractionsOnlyWhileTwoLoopsAreAtLeastHalfVisible() {
        val a = LoopPlayback()
        val b = LoopPlayback()
        val other = first.copy(id = 8L)
        runtime.visible(first, a, 0.5f)
        runtime.visible(other, b, 0.49f)
        assertTrue(!runtime.competing)
        assertEquals(LoopMode.PLAYING, a.mode)
        runtime.visible(other, b, 0.75f)
        assertTrue(runtime.competing)
        assertEquals(LoopMode.PLAYING, b.mode)
        assertEquals(LoopMode.PAUSED, a.mode)
        runtime.remove(other.id, b)
        assertTrue(!runtime.competing)
        assertEquals(LoopMode.PLAYING, a.mode)
        runtime.remove(first.id, a)
        assertEquals(0L, budget.held)
    }

    @Test
    fun equalMetadataStopsTheOriginalBeforeReservingForTheReplacement() {
        val previous = LoopPlayback()
        val current = LoopPlayback()
        runtime.visible(first, previous, 1f)
        assertEquals(LoopMode.PLAYING, previous.mode)
        runtime.visible(next, current, 1f)
        assertTrue(previous.retired)
        assertEquals(LoopMode.PAUSED, previous.mode)
        assertEquals(LoopMode.PLAYING, current.mode)
        assertEquals(listOf(512L, -512L, 512L), budget.events)
        runtime.remove(first.id, previous)
        runtime.fail(first, previous)
        runtime.visible(first, previous, 1f)
        assertEquals(LoopMode.PLAYING, current.mode)
        assertEquals(512L, budget.held)
        runtime.visible(next, current, 0.2f)
        assertEquals(0L, budget.held)
        runtime.remove(next.id, current)
        assertEquals(listOf(512L, -512L, 512L, -512L), budget.events)
    }

    @Test
    fun aFailedSourceDoesNotDisableADifferentReaderAtTheSameRow() {
        val failed = LoopPlayback()
        runtime.visible(first, failed, 1f)
        runtime.fail(first, failed)
        assertEquals(LoopMode.UNAVAILABLE, failed.mode)
        assertEquals(0L, budget.held)
        val again = LoopPlayback()
        runtime.visible(first, again, 1f)
        assertEquals(LoopMode.UNAVAILABLE, again.mode)
        assertEquals(2, budget.events.size)
        val fresh = LoopPlayback()
        runtime.visible(next, fresh, 1f)
        assertEquals(LoopMode.PLAYING, fresh.mode)
        runtime.visible(first, again, 1f)
        runtime.remove(first.id, failed)
        runtime.remove(first.id, again)
        assertEquals(512L, budget.held)
        runtime.remove(next.id, fresh)
        assertEquals(0L, budget.held)
    }

    @Test
    fun aLateFailureAfterMotionWasDisabledCannotPoisonTheCurrentSource() {
        val owner = LoopPlayback()
        runtime.visible(first, owner, 1f)
        runtime.reduceMotion(true)
        runtime.fail(first, owner)
        assertEquals(LoopMode.FIRST_FRAME, owner.mode)
        assertEquals(0L, budget.held)
        runtime.reduceMotion(false)
        assertEquals(LoopMode.PLAYING, owner.mode)
        runtime.remove(first.id, owner)
        assertEquals(0L, budget.held)
    }

    private class Reservations : LoopBudget {
        val events = mutableListOf<Long>()
        var held = 0L
            private set

        override fun reserve(bytes: Long): Boolean {
            check(held == 0L)
            events.add(bytes)
            held = bytes
            return true
        }

        override fun release(bytes: Long) {
            check(bytes == held)
            events.add(-bytes)
            held = 0L
        }
    }
}
