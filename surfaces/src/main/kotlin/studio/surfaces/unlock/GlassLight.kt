package studio.surfaces.unlock

import kotlin.math.abs

/**
 * How strongly the grease of a finger answers the light, from 0 to 1. The lamp passes over the glass once, from the
 * upper left to the lower right, when the phone wakes: that is when the player sees the marks. Afterwards they stay just visible.
 *
 * @param light where the lamp is: 0 before the glass, 1 when it has gone.
 * @param place how far this key lies on the way of the lamp, 0 to 1.
 * @param marks how often the code holds this key. Two fingers leave more than one.
 */
internal fun shine(
    light: Float,
    place: Float,
    marks: Int,
): Float {
    if (marks <= NONE) return DARK
    val near = (WHOLE - abs(light * WAY - EDGE - place) / EDGE).coerceAtLeast(DARK)
    val rest = if (marks > ONCE) HEAVY else FAINT
    return rest + (WHOLE - rest) * near
}

/** Where a key of a grid with [rows] rows lies on that way. */
internal fun lampPlace(
    row: Int,
    column: Int,
    rows: Int,
): Float = (row + column).toFloat() / (rows + PadState.SIDE - ENDS)

private const val NONE = 0
private const val ONCE = 1
private const val ENDS = 2
private const val DARK = 0f
private const val WHOLE = 1f
private const val FAINT = 0.34f
private const val HEAVY = 0.62f

/** Half the width of the light on the glass. */
private const val EDGE = 0.35f

/** The lamp starts and ends outside, so nothing jumps at either end. */
private const val WAY = WHOLE + EDGE + EDGE
