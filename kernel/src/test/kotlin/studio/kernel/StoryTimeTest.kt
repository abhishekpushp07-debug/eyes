package studio.kernel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

internal class StoryTimeTest {
    @Test
    fun episodeDatesAndLeapYears() {
        val dates = listOf("22 Feb 2028", "23 Feb 2028", "23 Feb 2028", "24 Feb 2028", "25 Feb 2028", "26 Feb 2028")
        for (raw in dates + listOf("29 Feb 2028", "29 Feb 2000", "1 Jan 0001", "31 Dec 9999")) {
            val date = date(raw)
            assertEquals(raw, date.toString())
            assertEquals(date, StoryInstant(date, clock("00:00")).date)
        }
    }

    @Test
    fun invalidCalendarDatesAreProblems() {
        for (raw in listOf("31 Feb 2028", "0 May 2001", "29 Feb 1900", "1 Jun 0000", "22 Foo 2028", "22 Feb 28")) {
            assertInvalid(StoryDate.parse(raw))
        }
    }

    @Test
    fun clocksAreFormattedAsTwentyFourHourAscii() {
        assertEquals(clock("7:31"), clock("07:31"))
        assertEquals("07:31", clock("7:31").toString())
        assertEquals("21:15", clock("21.15").format())
        assertEquals("00:00", clock("0.00").format())
    }

    @Test
    fun invalidClocksAreProblems() {
        for (raw in listOf("24:00", "10:60", "7:5", "7.5", "007:05", "-1:11", "00:00 ", "")) {
            assertInvalid(StoryClock.parse(raw))
        }
    }

    @Test
    fun addingMinutesCarriesToTheFollowingDate() {
        val start = StoryInstant(date("23 Feb 2028"), clock("23:42"))
        val next = start + DELAY_MINUTES
        assertEquals("00:02", next.clock.format())
        assertEquals(date("24 Feb 2028"), next.date)
        assertTrue(start < next)
        assertEquals(DELAY_MINUTES, next - start)
    }

    @Test
    fun negativeMinutesBelongToTheEarlierDay() {
        val before = StoryInstant(date("31 Dec 1969"), clock("23:59"))
        assertEquals(LAST_MINUTE_BEFORE_EPOCH, before.epochMinute)
        assertEquals("31 Dec 1969", before.date.format())
        assertEquals("23:59", before.clock.format())
    }

    private fun assertInvalid(outcome: Outcome<*>) {
        val problem = (outcome as Outcome.Err).problems.single()
        assertEquals(ProblemCode.PARSE_TIME, problem.code)
        assertEquals(Severity.ERROR, problem.severity)
    }

    private fun date(raw: String): StoryDate = checkNotNull(StoryDate.parse(raw).getOrNull())

    private fun clock(raw: String): StoryClock = checkNotNull(StoryClock.parse(raw).getOrNull())

    private companion object {
        const val DELAY_MINUTES = 20L
        const val LAST_MINUTE_BEFORE_EPOCH = -1L
    }
}
