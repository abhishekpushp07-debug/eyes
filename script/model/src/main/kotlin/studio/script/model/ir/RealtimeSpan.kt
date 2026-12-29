package studio.script.model.ir

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import kotlin.math.roundToLong

/**
 * A stretch the phone keeps in real time, from the instruction at [fromIndex] to a minute of the story's day.
 * Without a cap it runs at the player's pace: the evening has a clock, but nothing in it runs out.
 */
public data class RealtimeSpan(
    val fromIndex: Int,
    val untilStoryMinute: Int,
    val capMs: Long?,
) {
    /** The next time the clock shows the end. Earlier in the day means tomorrow, the same minute is no stretch. */
    public fun endAfter(start: StoryInstant): StoryInstant? {
        val minutes = (untilStoryMinute - start.clock.minuteOfDay).mod(DAY_MINUTES)
        return if (minutes == SAME_MINUTE) null else start + minutes.toLong()
    }

    public companion object {
        public const val FIELD: String = "realtime"
        public const val UNTIL: String = "until"
        public const val CAP: String = "cap"
        private const val DAY_MINUTES = 1_440
        private const val SAME_MINUTE = 0
        private const val NO_TIME = 0.0
        private const val SECOND_MS = 1_000.0

        /** Real time is direction, never story. A pack without it reads the same and keeps its structure hash. */
        public fun at(
            pack: EpisodePack,
            pc: Int,
        ): RealtimeSpan? = (pack.direction["stage.$pc"]?.get(FIELD) as? JsonObject)?.let { read(it, pc) }

        /** The table a binder wrote. Null when no end can be read from it. */
        public fun read(
            fields: JsonObject,
            pc: Int,
        ): RealtimeSpan? {
            val until = (fields[UNTIL] as? JsonPrimitive)?.content ?: return null
            val minute = StoryClock.parse(until).getOrNull()?.minuteOfDay ?: return null
            val seconds = (fields[CAP] as? JsonPrimitive)?.doubleOrNull?.takeIf { it > NO_TIME && it.isFinite() }
            return RealtimeSpan(pc, minute, seconds?.let { (it * SECOND_MS).roundToLong() })
        }
    }
}
