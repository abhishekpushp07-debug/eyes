package studio.surfaces

import org.junit.Assert.assertEquals
import org.junit.Test
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.surfaces.search.Handle
import studio.surfaces.search.TimeControls
import studio.surfaces.search.TimeSearch

class TimeSearchTest {
    @Test
    fun handlesUseInclusiveRangeCountsAndCannotCrossOrSelectAnUnrevealedDay() {
        val day = StoryDate(YEAR, ONE, ONE)
        val times = listOf(START.dec(), START, END, END.inc()).map { StoryInstant(day, StoryClock(it)) }
        val requests = mutableListOf<ClosedRange<StoryInstant>>()
        val count = { from: StoryInstant, to: StoryInstant ->
            requests.add(from..to)
            times.count { it in from..to }
        }
        val controls = TimeControls(setOf(day), count, {}, { it.name }, { it.toString() })
        val changed = TimeSearch(day, START).moved(Handle.END, END)
        assertEquals(TWO, controls.count(changed))
        assertEquals(changed, changed.selectDay(StoryDate(YEAR, ONE, TWO), controls.days))
        val collapsed = changed.moved(Handle.START, END.inc())
        assertEquals(END, collapsed.start)
        assertEquals(ONE, controls.count(collapsed))
        assertEquals(listOf(times[ONE]..times[TWO], times[TWO]..times[TWO]), requests)
    }

    private companion object {
        const val YEAR = 2024
        const val START = 1080
        const val END = 1095
        const val TWO = 2
        const val ONE = 1
    }
}
