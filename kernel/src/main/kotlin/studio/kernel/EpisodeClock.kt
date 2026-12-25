package studio.kernel

import java.util.Collections

public object EpisodeClock {
    private const val MAX_BACK_MINUTES = 600
    private const val MIDNIGHT = 0

    /** Untimed items inherit the last assigned instant, or the first time of the episode before it. */
    public fun assign(
        date: StoryDate,
        clocks: List<StoryClock?>,
    ): Checked<List<StoryInstant>> {
        val start = StoryInstant(date, StoryClock(MIDNIGHT))
        var latest = start
        // Minutes are evidence. An item before every written time must not claim midnight.
        var lastAssigned = StoryInstant(date, clocks.firstNotNullOfOrNull { it } ?: StoryClock(MIDNIGHT))
        val warnings = mutableListOf<Problem>()
        val instants =
            buildList(clocks.size) {
                for (clock in clocks) {
                    if (clock != null) {
                        // First occurrence on or after the allowed lower bound, even many days into a script.
                        val earliest = maxOf(start.epochMinute, latest.epochMinute - MAX_BACK_MINUTES)
                        val offset = (clock.minuteOfDay - earliest).mod(MINUTES_PER_DAY)
                        lastAssigned = StoryInstant(earliest + offset)
                        if (lastAssigned < latest) warnings.add(backwards(latest.clock, clock))
                        latest = maxOf(latest, lastAssigned)
                    }
                    add(lastAssigned)
                }
            }
        return Checked(instants, Collections.unmodifiableList(warnings))
    }

    private fun backwards(
        from: StoryClock,
        to: StoryClock,
    ): Problem = Problem(ProblemCode.SEMANTIC_CLOCK_BACK, Severity.WARNING, "Time moved back from $from to $to")
}
