package studio.engine.director

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import studio.script.model.ir.EpisodePack
import kotlin.math.roundToLong

internal data class HoldPlan(
    val fixedMs: Long,
    val skippableMs: Long,
)

/** The fixed budget belongs to the whole response, regardless of the number of staged items. */
internal class Holds(
    private val pacing: PacingMath,
) {
    private var available = MAX_FIXED_MS

    fun reset() {
        available = MAX_FIXED_MS
    }

    fun before(
        pack: EpisodePack,
        pc: Int,
    ): HoldPlan {
        val stage = pack.direction["stage.$pc"] ?: return NO_HOLD
        val requested = stage.ms("hold")
        val fixed = minOf(available, requested)
        available -= fixed
        val excess = requested - fixed
        val pause = stage.ms("pause").coerceAtMost(Long.MAX_VALUE - excess)
        return HoldPlan(fixed, excess + pause)
    }

    /** A single written minute is the profile's silence. Longer silences follow the same compressed curve. */
    fun silence(
        storyMinutes: Int,
        pace: Pace = Pace.NORMAL,
    ): Long {
        val minute = pacing.compressed(ONE_MINUTE)
        val base = pacing.profile.silenceMs
        val duration =
            if (storyMinutes <= ONE_MINUTE || minute == NONE) {
                base
            } else {
                (base.toDouble() * pacing.compressed(storyMinutes.toLong()) / minute).roundToLong()
            }
        return pacing.scale(duration, pace)
    }

    private fun JsonObject.ms(key: String): Long {
        val seconds = (get(key) as? JsonPrimitive)?.doubleOrNull ?: return NONE
        if (!seconds.isFinite() || seconds < NONE) return NONE
        return (seconds * SECOND_MS).roundToLong()
    }

    private companion object {
        const val MAX_FIXED_MS = 12_000L
        const val NONE = 0L
        const val ONE_MINUTE = 1L
        const val SECOND_MS = 1_000L
        val NO_HOLD = HoldPlan(NONE, NONE)
    }
}
