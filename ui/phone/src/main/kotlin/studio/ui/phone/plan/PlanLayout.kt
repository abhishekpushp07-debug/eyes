package studio.ui.phone.plan

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import studio.script.model.scene.PlanFrame
import studio.script.model.scene.PlanPoint
import kotlin.math.roundToInt

/** The same margin as the camera that looks straight down, so that the model and the drawing lie on each other. */
private const val SHARE = 0.88f
private const val DECIMAL = 10
private const val SHORTEST_SHARE = 5
private const val STEP_ONE = 1
private const val STEP_TWO = 2
private const val STEP_FIVE = 5
private val roundSteps = listOf(STEP_ONE, STEP_TWO, STEP_FIVE)
internal const val NONE = 0f
internal const val HALF = 0.5f
internal const val TWICE = 2

/** The outline of a thing that is only a point. */
internal const val POINT = 1

/**
 * Where the centimetres of a plan lie in a picture of [size] pixels. The plan stands in the middle, its top at the top.
 * [band] stays free above and below it, for the north and the ruler.
 */
@Immutable
public class PlanLayout(
    frame: PlanFrame,
    public val size: Size,
    band: Float = NONE,
) {
    /** Pixels for one centimetre. */
    public val scale: Float =
        minOf(
            size.width * SHARE / frame.width,
            size.height * SHARE / frame.depth,
            (size.height - band * TWICE) / frame.depth,
        ).coerceAtLeast(Float.MIN_VALUE)

    /** The whole floor in the picture. */
    public val floor: Rect =
        Rect(
            Offset((size.width - frame.width * scale) / TWICE, (size.height - frame.depth * scale) / TWICE),
            Size(frame.width * scale, frame.depth * scale),
        )

    /** The ruler under the plan in centimetres. */
    public val ruler: Int = rulerFor(frame.width)

    public fun toPicture(point: PlanPoint): Offset =
        Offset(floor.left + point.x * scale, floor.bottom - point.y * scale)

    public fun toPlan(at: Offset): PlanPoint =
        PlanPoint(((at.x - floor.left) / scale).roundToInt(), ((floor.bottom - at.y) / scale).roundToInt())
}

/** The shortest of 1, 2, 5, 10, 20 and so on that covers a fifth of the width. It never covers more than half. */
internal fun rulerFor(width: Int): Int =
    generateSequence(STEP_ONE) { it * DECIMAL }
        .flatMap { unit -> roundSteps.map { it * unit } }
        .first { it.toLong() * SHORTEST_SHARE >= width }
