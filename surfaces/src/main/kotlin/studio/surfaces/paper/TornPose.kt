package studio.surfaces.paper

import androidx.compose.runtime.Immutable
import studio.script.model.story.TornEdge
import kotlin.math.abs

/** Where the loose piece lies, seen from the held one. Lengths are parts of the tear, the turn is in degrees. */
@Immutable
internal data class TornPose(
    val slip: Float,
    val away: Float,
    val lean: Float,
) {
    companion object {
        /** A piece taken from the tray lies as a hand drops it: beside its place and a little askew. */
        val DROPPED = TornPose(SLIP, AWAY, LEAN)
        val CLOSED = TornPose(NONE, NONE, NONE)

        const val NONE = 0f
        private const val SLIP = 0.06f
        private const val AWAY = 0.22f
        private const val LEAN = 15f
    }
}

/** The part of the tear where most light comes through. */
internal enum class TornLight { NONE, START, MIDDLE, END }

/** Paper does not pass through paper: every pose this class returns leaves the two pieces side by side. */
internal class TornFit(
    private val held: TornEdge,
    private val loose: TornEdge,
) {
    private val halves = held.fits(loose)

    fun moved(
        pose: TornPose,
        slip: Float = TornPose.NONE,
        away: Float = TornPose.NONE,
        lean: Float = TornPose.NONE,
    ): TornPose {
        val turned = (pose.lean + lean).coerceIn(-STEEPEST, STEEPEST)
        return clear(TornPose((pose.slip + slip).coerceIn(-ASIDE, ASIDE), pose.away + away, turned))
    }

    /**
     * Let go close to the held piece it is pushed up, and turns until it sits as paper does against paper. Only the true
     * half then finds its teeth and closes.
     */
    fun released(
        pose: TornPose,
        reach: Float,
    ): TornPose {
        val near = pose.away - rest(pose) <= reach
        return when {
            !near -> pose
            halves && abs(pose.slip) <= reach && abs(pose.lean) <= STRAIGHT -> TornPose.CLOSED
            else -> seated(pose)
        }
    }

    private fun seated(pose: TornPose): TornPose {
        val straight = abs(pose.lean) <= STRAIGHT
        val best =
            if (straight) {
                SEATS.map { pose.copy(lean = it) }.minBy { touch(it)?.gap ?: Double.MAX_VALUE }
            } else {
                pose
            }
        return best.copy(away = rest(best))
    }

    /** The same without a drag, for a finger that cannot and for a reader that does not see. */
    fun laid(): TornPose = released(clear(TornPose.CLOSED), FARTHEST)

    /** A piece can be named as soon as it lies against the held one, whether it fits or not. */
    fun lies(pose: TornPose): Boolean = touch(pose)?.let { abs(pose.away - it.rest) <= TOUCHING } == true

    fun closed(pose: TornPose): Boolean = halves && pose == TornPose.CLOSED

    /** Turned farther than paper gives way. Between such a piece and any other there is light, and it tells of the turn alone. */
    fun crooked(pose: TornPose): Boolean = abs(pose.lean) > HALF_DEGREES / HALVES

    fun light(pose: TornPose): TornLight {
        val touch = touch(pose)
        if (touch == null || closed(pose) || touch.gap <= TornEdge.CLOSED) return TornLight.NONE
        val part =
            touch.light
                .chunked(touch.light.size / PARTS)
                .take(PARTS)
                .map(List<Double>::average)
        return TornLight.entries[part.indexOf(part.max()).inc()]
    }

    /** Deep teeth and a steep turn may keep a piece farther away than a hand would lay it. */
    private fun clear(pose: TornPose): TornPose =
        if (closed(pose)) pose else pose.copy(away = maxOf(rest(pose), minOf(pose.away, FARTHEST)))

    private fun rest(pose: TornPose): Float = touch(pose)?.rest?.toFloat() ?: TornPose.NONE

    private fun touch(pose: TornPose) = held.touch(loose, pose.slip.toDouble(), pose.lean.toDouble())

    private companion object {
        const val STEEPEST = 45f
        const val STRAIGHT = 25f
        const val FARTHEST = 0.6f

        /** Not half a length: beyond that too little of one tear lies before the other to stop it. */
        const val ASIDE = 0.49f
        const val TOUCHING = 0.002f
        const val PARTS = 3
        const val HALF_DEGREES = 12
        const val HALVES = 2f

        /** Paper pushed against paper turns by a few degrees at most. */
        val SEATS = (-HALF_DEGREES..HALF_DEGREES).map { it / HALVES }
    }
}
