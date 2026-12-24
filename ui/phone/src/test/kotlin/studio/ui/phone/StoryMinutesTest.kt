package studio.ui.phone

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.junit.Test
import studio.kernel.StoryInstant
import studio.testkit.VirtualDirector
import studio.ui.phone.shell.MinuteWindow
import kotlin.test.assertEquals

internal class StoryMinutesTest {
    @Test
    fun midnightAndInterruptedHoldsDoNotRevealTheDestinationEarly() {
        val before = StoryInstant(BEFORE)
        val end = before + GAP
        val minutes = mutableListOf<StoryInstant>()
        VirtualDirector({ _, _ -> MutableStateFlow(before) }, { it }).use { clock ->
            val first = clock.scope.launch { MinuteWindow(before, end, WAIT).advance(before) { minutes.add(it) } }
            clock.advance(HALF)
            first.cancel()
            val paused = minutes.last()
            clock.advance(WAIT)
            assertEquals(before + TWO, paused)
            assertEquals(paused, minutes.last())
            clock.scope.launch { MinuteWindow(before, end, HALF).advance(paused) { minutes.add(it) } }
            clock.advanceUntilIdle()
            assertEquals(listOf("23:59", "00:00", "00:01"), minutes.map { it.clock.format() })
        }
    }

    private companion object {
        const val BEFORE = 1438L
        const val GAP = 4L
        const val WAIT = 800L
        const val HALF = 400L
        const val TWO = 2L
    }
}
