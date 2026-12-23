package studio.engine

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import studio.engine.director.ClockSleeper
import studio.testkit.FakeWallClock
import studio.testkit.TimedState
import studio.testkit.VirtualDirector
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class SleeperTest {
    @Test
    fun overheadDoesNotAccumulate() =
        runTest {
            val fake = FakeWallClock()
            val sleeper = ClockSleeper(fake) { fake.advanceBy(it + OVERHEAD) }
            repeat(SAMPLES) { sleeper.sleep(TICK) }
            val ideal = SAMPLES * TICK
            assertTrue(fake.monotonicMs() in ideal..ideal + ALLOWED)
            assertEquals(ideal + OVERHEAD, fake.monotonicMs())
        }

    @Test
    fun suspensionIsNeverRecoveredBySkippingTheNextWait() =
        runTest {
            val fake = FakeWallClock()
            val sleeper = ClockSleeper(fake) { fake.advanceBy(it + SUSPENSION) }
            sleeper.sleep(TICK)
            val first = fake.monotonicMs()
            sleeper.sleep(TICK)
            assertEquals(TICK + SUSPENSION, fake.monotonicMs() - first)
        }

    @Test
    fun advancesIncludeBoundaryEventsAndPreserveSameTimeChanges() {
        VirtualDirector(
            { scope, clock ->
                val state = MutableStateFlow("start")
                scope.launch {
                    val sleeper = ClockSleeper(clock)
                    sleeper.sleep(TICK)
                    state.value = "typing"
                    sleeper.sleep(TICK)
                    state.value = "revealed"
                    state.value = "idle"
                }
                state
            },
            { it },
        ).use { virtual ->
            virtual.advance(TICK.dec())
            assertEquals("start", virtual.director.value)
            virtual.advance(ONE)
            assertEquals("typing", virtual.director.value)
            val prefix = virtual.timeline()
            virtual.advanceUntilIdle()
            assertEquals(listOf(TimedState(ZERO, "start"), TimedState(TICK, "typing")), prefix)
            val end = TICK + TICK
            assertEquals(prefix + TimedState(end, "revealed") + TimedState(end, "idle"), virtual.timeline())
            assertEquals(end, virtual.clock.monotonicMs())
        }
    }

    private companion object {
        const val ZERO = 0L
        const val ONE = 1L
        const val TICK = 100L
        const val SAMPLES = 100
        const val OVERHEAD = 3L
        const val ALLOWED = 10L
        const val SUSPENSION = 600_000L
    }
}
