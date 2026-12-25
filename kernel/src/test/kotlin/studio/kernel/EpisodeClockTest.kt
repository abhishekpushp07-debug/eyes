package studio.kernel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

internal class EpisodeClockTest {
    @Test
    fun wrapsAcrossMidnight() {
        val result = assign("23:40", "23:42", "00:05", "06:00")
        assertEquals(listOf("23:40", "23:42", "00:05", "06:00"), result.value.map { it.clock.format() })
        assertEquals(listOf(TODAY, TODAY, TOMORROW, TOMORROW), result.value.map { it.date.format() })
        assertTrue(result.warnings.isEmpty())
    }

    @Test
    fun smallReversalsArePreservedAndUntimedItemsNeverClaimATimeThatIsNotWritten() {
        val result = assign(null, "10:12", null, "10:08", null)
        assertEquals(listOf("10:12", "10:12", "10:12", "10:08", "10:08"), result.value.map { it.clock.format() })
        val warning = result.warnings.single()
        assertEquals(ProblemCode.SEMANTIC_CLOCK_BACK, warning.code)
        assertEquals(Severity.WARNING, warning.severity)
        assertTrue(warning.message.contains("10:12"))
        assertTrue(warning.message.contains("10:08"))
    }

    @Test
    fun tenHoursBackIsKeptButOneMoreMinuteFromTheRunningMaximumRollsOver() {
        val result = assign("10:12", "00:12", "00:11")
        assertEquals(listOf(TODAY, TODAY, TOMORROW), result.value.map { it.date.format() })
        assertEquals(ProblemCode.SEMANTIC_CLOCK_BACK, result.warnings.single().code)
    }

    @Test
    fun dayAssignmentCanRollOverRepeatedly() {
        val result = assign("23:59", "00:00", "12:00", "23:59", "00:01")
        assertEquals(
            "25 Feb 2028",
            result.value
                .last()
                .date
                .format(),
        )
        assertTrue(result.warnings.isEmpty())
        assertTrue(assign().value.isEmpty())
    }

    private fun assign(vararg times: String?): Checked<List<StoryInstant>> {
        val date = checkNotNull(StoryDate.parse(TODAY).getOrNull())
        val clocks = times.map { time -> time?.let { checkNotNull(StoryClock.parse(it).getOrNull()) } }
        return EpisodeClock.assign(date, clocks)
    }

    private companion object {
        const val TODAY = "23 Feb 2028"
        const val TOMORROW = "24 Feb 2028"
    }
}
