package studio.services.core

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test
import studio.services.core.access.CadenceMath

class CadenceMathTest {
    private fun ms(value: String) = Instant.parse(value).toEpochMilli()

    private fun opening(zone: String, finish: String, expected: String, hour: String = "08:30", start: String = "04:00") {
        val actual = CadenceMath.nextOpen(ms(finish), ZoneId.of(zone), LocalTime.parse(hour), LocalTime.parse(start))
        assertEquals("$zone $finish $hour", ms(expected), actual)
    }

    @Test fun localDayStartsAtFourNotMidnight() {
        opening("UTC", "2024-02-28T21:00:00Z", "2024-02-29T08:30:00Z")
        opening("UTC", "2024-02-29T01:30:00Z", "2024-02-29T08:30:00Z")
        opening("UTC", "2024-02-29T03:59:59.999Z", "2024-02-29T08:30:00Z")
        opening("UTC", "2024-02-29T04:00:00Z", "2024-03-01T08:30:00Z")
        opening("UTC", "2024-02-29T08:00:00Z", "2024-03-01T08:30:00Z")
    }

    @Test fun twelveFixedUtcExpectationsAcrossTwoDaylightSavingZones() {
        val ny = "America/New_York"
        val de = "Europe/Berlin"
        opening(ny, "2024-03-10T02:00:00Z", "2024-03-10T12:30:00Z")
        opening(ny, "2024-03-10T06:30:00Z", "2024-03-10T12:30:00Z")
        opening(ny, "2024-03-10T08:00:00Z", "2024-03-11T12:30:00Z")
        opening(ny, "2024-11-03T01:00:00Z", "2024-11-03T13:30:00Z")
        opening(ny, "2024-03-10T02:00:00Z", "2024-03-10T07:00:00Z", "02:30", "00:00")
        opening(ny, "2024-11-03T01:00:00Z", "2024-11-03T05:30:00Z", "01:30", "00:00")
        opening(de, "2024-03-30T20:00:00Z", "2024-03-31T06:30:00Z")
        opening(de, "2024-03-31T00:30:00Z", "2024-03-31T06:30:00Z")
        opening(de, "2024-03-31T02:00:00Z", "2024-04-01T06:30:00Z")
        opening(de, "2024-10-26T19:00:00Z", "2024-10-27T07:30:00Z")
        opening(de, "2024-03-30T20:00:00Z", "2024-03-31T01:00:00Z", "02:30", "00:00")
        opening(de, "2024-10-26T19:00:00Z", "2024-10-27T00:30:00Z", "02:30", "00:00")
    }

    @Test fun repeatingAnHourCannotUndoTheDayBoundary() {
        // 01:15 EST is already after the first 01:30 EDT.
        opening("America/New_York", "2024-11-03T06:15:00Z", "2024-11-04T13:30:00Z", start = "01:30")
    }

    @Test fun anOpeningEarlierThanTheDayBoundaryBelongsToTheEndOfThatLogicalDay() {
        opening("UTC", "2024-03-01T07:30:00Z", "2024-03-02T07:00:00Z", hour = "07:00", start = "08:00")
        opening("UTC", "2024-03-01T08:00:00Z", "2024-03-03T07:00:00Z", hour = "07:00", start = "08:00")
    }

    @Test fun fiveHourRollbackCapsTheWaitAndForwardJumpKeepsThePastDeadline() {
        val hour = 3_600_000L
        val set = 10 * hour
        val until = 18 * hour
        assertEquals(13 * hour, CadenceMath.effectiveEnd(set, until, set - 5 * hour))
        assertEquals(until, CadenceMath.effectiveEnd(set, until, 12 * hour))
        assertEquals(until, CadenceMath.effectiveEnd(set, until, 20 * hour))
        assertEquals(0L, CadenceMath.effectiveEnd(set, set, 0L))
    }

    @Test fun aMissingDayBoundaryIsTheFirstInstantAfterTheGap() {
        val ny = "America/New_York"
        opening(ny, "2024-03-10T06:59:59.999Z", "2024-03-10T12:30:00Z", start = "02:30")
        opening(ny, "2024-03-10T07:00:00Z", "2024-03-11T12:30:00Z", start = "02:30")
    }

    @Test fun aHalfHourGapDoesNotShiftAnOpeningByThirtyMinutes() {
        opening("Australia/Lord_Howe", "2024-10-05T10:00:00Z", "2024-10-05T15:30:00Z", "02:15", "00:00")
    }

    @Test fun rollbackAcrossEpochOrNearLongLimitCannotExtendTheWait() {
        assertEquals(-10L, CadenceMath.effectiveEnd(-5L, 5L, -20L))
        assertEquals(Long.MAX_VALUE - 1, CadenceMath.effectiveEnd(0, Long.MAX_VALUE, -1))
        assertEquals(Long.MAX_VALUE, CadenceMath.effectiveEnd(1, Long.MAX_VALUE, 2))
    }
}
