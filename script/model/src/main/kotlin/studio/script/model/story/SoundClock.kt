package studio.script.model.story

import studio.kernel.StoryClock
import studio.script.model.ir.Target

/**
 * A known hour laid on a place in a recording gives every other place its time. It never knows whether the hour belongs there:
 * a gong laid on the wrong sound gives a wrong beginning, and that is the player's to notice.
 *
 * What comes out is the true minute, counted from the hour. The clock of the phone that recorded has no part in it, so nobody adds
 * its error to an answer of the bench a second time.
 */
public data class SoundClock(
    val hour: SoundHour,
    val laidAtMs: Long,
) {
    /** The minute in which the recording began. The player reads it on the button before he answers with it. */
    public val begins: StoryClock get() = at(START)

    public val answer: Target.Time get() = Target.Time(begins, begins)

    public fun at(ms: Long): StoryClock {
        val day = hour.clock.minuteOfDay * MINUTE_MS + ms - laidAtMs
        return StoryClock(day.floorDiv(MINUTE_MS).mod(DAY_MINUTES))
    }

    private companion object {
        const val START = 0L
        const val MINUTE_MS = 60_000L
        const val DAY_MINUTES = 1_440
    }
}
