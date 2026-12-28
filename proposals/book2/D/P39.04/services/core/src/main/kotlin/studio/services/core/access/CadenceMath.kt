package studio.services.core.access

import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

object CadenceMath {
    fun nextOpen(
        finishedAtEpochMs: Long,
        zone: ZoneId,
        openHour: LocalTime,
        dayStartsAt: LocalTime,
    ): Long {
        val finish = Instant.ofEpochMilli(finishedAtEpochMs)
        val date = finish.atZone(zone).toLocalDate()
        val boundary = firstInstant(date.atTime(dayStartsAt), zone)
        val nextDay = if (finish < boundary) date else date.plusDays(1)
        // An opening before the day boundary belongs to the morning ending that logical day.
        val openingDate = if (openHour < dayStartsAt) nextDay.plusDays(1) else nextDay
        return firstInstant(openingDate.atTime(openHour), zone).toEpochMilli()
    }

    internal fun firstInstant(local: LocalDateTime, zone: ZoneId): Instant {
        val rules = zone.rules
        // Index zero is the earlier occurrence. A gap ends at the transition itself.
        val offset = rules.getValidOffsets(local).firstOrNull()
        return if (offset != null) local.toInstant(offset) else checkNotNull(rules.getTransition(local)).instant
    }

    /** On each change pass the original interval. Retain the earlier of this cap and the current deadline. */
    fun effectiveEnd(setAtEpochMs: Long, untilEpochMs: Long, nowEpochMs: Long): Long {
        require(untilEpochMs >= setAtEpochMs)
        if (nowEpochMs >= setAtEpochMs) return untilEpochMs
        return nowEpochMs + (untilEpochMs - setAtEpochMs)
    }
}
