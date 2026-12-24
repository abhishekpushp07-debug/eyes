package studio.surfaces

import org.junit.Assert.assertEquals
import org.junit.Test
import studio.surfaces.search.Handle
import studio.surfaces.search.TimeSearch

class TimeSearchTest {
    @Test
    fun handlesUseInclusiveRangeCountsAndCannotCrossOrSelectAnUnrevealedDay() {
        val day = "d1"
        val window = TimeSearch(day, START)
        val times = listOf(START.dec(), START, END, END.inc())
        val count = { _: String, from: Int, to: Int -> times.count { it in from..to } }
        val (changed, hits) = window.adjust(Handle.END, END, count)
        assertEquals(TWO, hits)
        assertEquals(changed, changed.selectDay("d2", setOf(day)))
        val (collapsed, single) = changed.adjust(Handle.START, END.inc(), count)
        assertEquals(END, collapsed.start)
        assertEquals(ONE, single)
    }

    private companion object {
        const val START = 1080
        const val END = 1095
        const val TWO = 2
        const val ONE = 1
    }
}
