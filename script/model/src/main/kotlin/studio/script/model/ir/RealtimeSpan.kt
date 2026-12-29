package studio.script.model.ir

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import studio.kernel.StoryClock
import kotlin.math.roundToLong

/**
 * A stretch the phone keeps in real time, from the instruction at [fromIndex] to a minute of the story's day.
 * Without a cap it runs at the player's pace: the evening has a clock, but nothing in it runs out.
 */
@Serializable
public data class RealtimeSpan(
    val fromIndex: Int,
    val untilStoryMinute: Int,
    val capMs: Long,
) {
    public companion object {
        public const val FIELD: String = "realtime"
        public const val UNTIL: String = "until"
        public const val CAP: String = "cap"
        public const val PLAYERS_PACE: Long = 0L
        private const val NO_TIME = 0.0
        private const val SECOND_MS = 1_000.0

        /** Real time is direction, never story. A pack without it reads the same and keeps its structure hash. */
        public fun at(
            pack: EpisodePack,
            pc: Int,
        ): RealtimeSpan? {
            val fields = pack.direction["stage.$pc"]?.get(FIELD) as? JsonObject ?: return null
            val until = (fields[UNTIL] as? JsonPrimitive)?.content ?: return null
            val minute = StoryClock.parse(until).getOrNull()?.minuteOfDay ?: return null
            val seconds = (fields[CAP] as? JsonPrimitive)?.doubleOrNull?.takeIf { it > NO_TIME && it.isFinite() }
            return RealtimeSpan(pc, minute, seconds?.let { (it * SECOND_MS).roundToLong() } ?: PLAYERS_PACE)
        }
    }
}
