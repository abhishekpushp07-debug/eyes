package studio.kernel

import java.time.LocalDate
import java.time.YearMonth

private const val MINUTES_PER_HOUR = 60
private const val HOURS_PER_DAY = 24
internal const val MINUTES_PER_DAY = HOURS_PER_DAY * MINUTES_PER_HOUR
private const val CLOCK_DIGITS = 2
private const val YEAR_DIGITS = 4
private const val FIRST_YEAR = 1
private const val FIRST_MONTH = 1

private fun invalidTime(expected: String): Outcome.Err =
    Outcome.Err(listOf(Problem(ProblemCode.PARSE_TIME, Severity.ERROR, "Expected $expected")))

public data class StoryDate(
    val year: Int,
    val month: Int,
    val day: Int,
) {
    public fun format(): String = "$day ${months[month - FIRST_MONTH]} ${year.toString().padStart(YEAR_DIGITS, '0')}"

    override fun toString(): String = format()

    public companion object {
        private val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
        private val syntax = Regex("""([0-9]{1,2}) ([A-Z][a-z]{2}) ([0-9]{4})""")
        private const val EXPECTED = "a valid date in the form 22 Feb 2028"

        public fun parse(raw: String): Outcome<StoryDate> {
            val (dayText, name, yearText) = syntax.matchEntire(raw)?.destructured ?: return invalidTime(EXPECTED)
            val year = yearText.toInt()
            val month = months.indexOf(name) + FIRST_MONTH
            val day = dayText.toInt()
            if (year < FIRST_YEAR || month < FIRST_MONTH || !YearMonth.of(year, month).isValidDay(day)) {
                return invalidTime(EXPECTED)
            }
            return Outcome.Ok(StoryDate(year, month, day))
        }
    }
}

@JvmInline
public value class StoryClock(
    public val minuteOfDay: Int,
) {
    public fun format(): String {
        val hour = minuteOfDay / MINUTES_PER_HOUR
        val minute = minuteOfDay % MINUTES_PER_HOUR
        return hour.toString().padStart(CLOCK_DIGITS, '0') + ":" + minute.toString().padStart(CLOCK_DIGITS, '0')
    }

    override fun toString(): String = format()

    public companion object {
        private val syntax = Regex("""([0-9]{1,2})[:.]([0-9]{2})""")
        private const val EXPECTED = "a 24-hour time such as 7:31 or 21.15"

        public fun parse(raw: String): Outcome<StoryClock> {
            val (hourText, minuteText) = syntax.matchEntire(raw)?.destructured ?: return invalidTime(EXPECTED)
            val hour = hourText.toInt()
            val minute = minuteText.toInt()
            if (hour >= HOURS_PER_DAY || minute >= MINUTES_PER_HOUR) return invalidTime(EXPECTED)
            return Outcome.Ok(StoryClock(hour * MINUTES_PER_HOUR + minute))
        }
    }
}

/** Story minutes since 1 Jan 1970, without time zones or daylight-saving adjustments. */
@JvmInline
public value class StoryInstant(
    public val epochMinute: Long,
) : Comparable<StoryInstant> {
    public constructor(date: StoryDate, clock: StoryClock) : this(
        LocalDate.of(date.year, date.month, date.day).toEpochDay() * MINUTES_PER_DAY + clock.minuteOfDay,
    )

    public val date: StoryDate
        get() {
            val local = LocalDate.ofEpochDay(epochMinute.floorDiv(MINUTES_PER_DAY))
            return StoryDate(local.year, local.monthValue, local.dayOfMonth)
        }

    public val clock: StoryClock
        get() = StoryClock(epochMinute.mod(MINUTES_PER_DAY))

    public operator fun plus(minutes: Long): StoryInstant = StoryInstant(epochMinute + minutes)

    public operator fun minus(other: StoryInstant): Long = epochMinute - other.epochMinute

    override fun compareTo(other: StoryInstant): Int = epochMinute.compareTo(other.epochMinute)
}
