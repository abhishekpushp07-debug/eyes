package studio.surfaces.timeline

import kotlin.math.abs
import kotlin.math.pow

/**
 * The first and the last minute there is something to see, and the [height] in dp it is seen through. [foot] of it is
 * covered from below, so the night may be pulled up that much further.
 */
internal data class NightReach(
    val first: Double,
    val last: Double,
    val height: Double,
    val foot: Double = NOTHING,
) {
    init {
        require(last >= first && height > NOTHING && (last - first).isFinite())
    }

    /** A whole day at most, and never more than the night itself: nobody needs to look at empty hours. */
    val widest: Double
        get() {
            val room = (height - FINGER * SIDES).coerceAtLeast(height / SIDES)
            return maxOf(height / DAY, room / maxOf(last - first, SHORTEST_NIGHT)).coerceAtMost(CLOSEST)
        }
}

/** Time falls: [top] is the minute at the upper edge and [scale] the dp one minute takes. */
internal data class LaneAxis(
    val reach: NightReach,
    val top: Double,
    val scale: Double,
) {
    val bottom: Double get() = top + reach.height / scale

    fun y(minute: Double): Double = (minute - top) * scale

    fun minute(y: Double): Double = top + y / scale

    /** The minute that was under the fingers at [from] is under them at [to]. It may leave the ends until they lift. */
    fun spread(
        from: Double,
        to: Double,
        factor: Double,
    ): LaneAxis {
        if (!factor.isFinite() || factor <= NOTHING) return this
        val next = (scale * factor).coerceIn(reach.widest, CLOSEST)
        return copy(top = minute(from) - to / next, scale = next)
    }

    /** One step nearer or further, the same for two quick taps at [at] and for the buttons. */
    fun step(
        at: Double,
        nearer: Boolean,
    ): LaneAxis = spread(at, at, if (nearer) STEP else WHOLE / STEP).settled()

    fun steps(nearer: Boolean): Boolean = if (nearer) scale < CLOSEST else !isWhole

    /** All of the night is in sight. */
    val isWhole: Boolean get() = scale <= reach.widest + SAME

    fun pan(shift: Double): LaneAxis = copy(top = top - shift / scale).settled()

    /** The furthest down and the furthest up it may be pulled, with room for a finger over the first and the last thing. */
    private val highest: Double get() = reach.first - FINGER / scale
    private val lowest: Double get() = reach.last + (FINGER + reach.foot - reach.height) / scale

    /** There is more of the night than he can see. */
    val moves: Boolean get() = lowest > highest + SAME

    /** Back inside the night. One that is smaller than its place hangs in the middle of it. */
    fun settled(): LaneAxis =
        copy(top = if (lowest > highest) top.coerceIn(highest, lowest) else (highest + lowest) / SIDES)

    /** The same look at another reach: a turned phone, a sheet that rises, something new beyond the ends. */
    fun within(next: NightReach): LaneAxis {
        val middle = minute(reach.height / SIDES)
        val near = if (isWhole) next.widest else scale.coerceIn(next.widest, CLOSEST)
        return LaneAxis(next, middle - next.height / SIDES / near, near).settled()
    }

    /** Minutes between two marks of the rail, at least a [line] of the reader's text apart. A day always fits. */
    fun tick(line: Double): Int {
        val room = maxOf(line, NEAREST_TICKS)
        return ticks.firstOrNull { it * scale >= room } ?: DAY.toInt()
    }

    /** The finest marks come in half inked and darken while the fingers spread. Paler ones look like dirt by day. */
    fun tickInk(line: Double): Double {
        val room = maxOf(line, NEAREST_TICKS)
        return HALF_INK + (WHOLE - HALF_INK) * ((tick(line) * scale - room) / (room * ARRIVES)).coerceIn(NOTHING, WHOLE)
    }

    /** What lies at the foot covers [foot] dp from now on. */
    fun footed(foot: Double): LaneAxis = copy(reach = reach.copy(foot = foot)).settled()

    /** Pulled only as far as it takes to read the words at [minute] over what lies at the foot. */
    fun seeing(minute: Double): LaneAxis {
        val y = y(minute)
        return pan(y.coerceIn(READS, maxOf(READS, reach.height - reach.foot - READS)) - y)
    }

    /** On the way to [other]. Coming closer to one spot keeps the minute of that spot in its place all the way. */
    fun toward(
        other: LaneAxis,
        part: Double,
    ): LaneAxis {
        val near = scale * (other.scale / scale).pow(part)
        val far = WHOLE / scale - WHOLE / other.scale
        val way = if (abs(far) < SAME) part else (WHOLE / scale - WHOLE / near) / far
        return other.copy(top = top + (other.top - top) * way, scale = near)
    }

    companion object {
        fun whole(reach: NightReach): LaneAxis = LaneAxis(reach, reach.first, reach.widest).settled()

        /** The stretch from [from] to [to] with a quarter of the screen around it. */
        fun near(
            reach: NightReach,
            from: Double,
            to: Double,
        ): LaneAxis {
            val room = reach.height * SHARE / maxOf(to - from, SHORTEST_NIGHT)
            val scale = room.coerceIn(reach.widest, CLOSEST)
            return LaneAxis(reach, (from + to) / SIDES - reach.height / scale / SIDES, scale).settled()
        }
    }
}

/** The height of a finger in dp: room at both ends, and one minute at the closest look. */
internal const val FINGER = 48.0

/** Half the height of the words beside a thing at the largest type. */
private const val READS = 32.0

private const val MINUTE = 1
private const val FIVE = 5
private const val QUARTER = 15
private const val HOUR = 60
private const val THREE_HOURS = 180
private const val SIX_HOURS = 360
private val ticks = intArrayOf(MINUTE, FIVE, QUARTER, HOUR, THREE_HOURS, SIX_HOURS)
private const val CLOSEST = FINGER
private const val DAY = 1_440.0
private const val NEAREST_TICKS = 24.0
private const val SHORTEST_NIGHT = 1.0
private const val STEP = 2.5
private const val SHARE = 0.75
private const val ARRIVES = 0.5
private const val HALF_INK = 0.5
private const val SAME = 0.000_001
private const val SIDES = 2.0
private const val WHOLE = 1.0
private const val NOTHING = 0.0
