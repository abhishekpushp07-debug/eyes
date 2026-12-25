package studio.surfaces

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.script.model.Lexicons
import studio.surfaces.clock.ClockModel
import studio.surfaces.clock.ClockSurface

class ToolsA11yTest {
    @Test
    fun oneResultIsNotCalledOneResults() {
        assertEquals(listOf("1 result", "2 results"), listOf(FIRST.dec(), FIRST).map(Lexicons.defaults::results))
    }

    @Test
    fun burstsAnnounceOnlyLatestCountAtOneSecondIntervals() =
        runTest {
            val source = MutableStateFlow<Int?>(FIRST)
            val announced = mutableListOf<Int?>()
            val reader =
                launch(start = CoroutineStart.UNDISPATCHED) {
                    announceCounts(source) { announced.add(it) }
                }
            assertEquals(listOf(FIRST), announced)
            source.value = FIRST.inc()
            delay(SECOND_MS.dec())
            source.value = LAST
            yield()
            assertEquals(listOf(FIRST), announced)
            delay(ONE_MS)
            yield()
            assertEquals(listOf(FIRST, LAST), announced)
            source.value = ZERO
            delay(SECOND_MS)
            yield()
            assertEquals(listOf(FIRST, LAST, ZERO), announced)
            delay(SECOND_MS)
            assertEquals(listOf(FIRST, LAST, ZERO), announced)
            reader.cancel()
        }

    @Test
    fun listActionsSubmitWithoutGestures() {
        val selector = ClockSurface(ClockModel(mapOf("a" to START, "b" to DUE)))
        val submitted = mutableListOf<LongRange>()
        assertTrue(selector.begin("a"))
        assertTrue(selector.finish("b", submitted::add))
        assertEquals(listOf(START..DUE), submitted)
    }

    private companion object {
        const val ONE_MS = 1L
        const val SECOND_MS = 1_000L
        const val ZERO = 0
        const val FIRST = 2
        const val LAST = 6
        const val START = 200L
        const val DUE = 1200L
    }
}
