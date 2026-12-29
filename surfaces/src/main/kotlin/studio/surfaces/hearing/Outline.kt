package studio.surfaces.hearing

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation

/**
 * How somebody sits there, counted in heads: 1 is from crown to chin. Every head is the same and only the clothes and the bearing
 * differ: whatever else an outline told about a person would be something the writer never wrote.
 * [slope] is how far the shoulders fall, [height] how far the head is above the others, [lean] where it is carried.
 */
@Suppress("MagicNumber") // The measures of a drawing.
internal enum class Bearing(
    val shoulder: Float,
    val slope: Float,
    val height: Float,
    val lean: Float,
    val collar: Collar,
) {
    SQUARE(1.04f, 0f, 0.04f, 0f, Collar.POINTS),
    EASY(0.86f, 1f, -0.06f, 0.07f, Collar.NONE),
    UPRIGHT(0.9f, 0.35f, 0.18f, 0f, Collar.HIGH),
    BENT(1f, 0.7f, -0.08f, -0.06f, Collar.POINTS),
    TILTED(0.94f, 0.5f, 0.1f, 0.08f, Collar.NONE),
}

internal enum class Collar { NONE, POINTS, HIGH }

/** From the front, or from behind: in the dark that is the same outline. [at] is the middle of the head, [foot] where it ends. */
@Suppress("MagicNumber") // The points of a drawing.
internal fun facing(
    bearing: Bearing,
    at: Offset,
    unit: Float,
    foot: Float,
): Path {
    val path = Path()
    val turn = bearing.lean
    path.moveTo(turn, -0.5f)
    path.cubicTo(turn + HEAD * 0.8f, -0.5f, turn + HEAD * 1.08f, -0.28f, turn + HEAD, -0.02f)
    path.cubicTo(turn * 1.5f + HEAD * 0.95f, 0.22f, turn * 1.5f + HEAD * 0.55f, 0.48f, turn * 1.5f, 0.5f)
    path.cubicTo(turn * 1.5f - HEAD * 0.55f, 0.48f, turn - HEAD * 0.95f, 0.22f, turn - HEAD, -0.02f)
    path.cubicTo(turn - HEAD * 1.08f, -0.28f, turn - HEAD * 0.8f, -0.5f, turn, -0.5f)
    path.close()
    val head = at.copy(y = at.y - bearing.height * unit)
    return listOf(shoulders(bearing, (foot - head.y) / unit), collar(bearing.collar))
        .fold(path.placed(head, unit, unit)) { whole, part -> whole.with(part.placed(head, unit, unit)) }
}

/** One outline out of two, so that the light runs around both and never between them. Only exact in the size it is drawn in. */
private fun Path.with(other: Path): Path = Path.combine(PathOperation.Union, this, other)

@Suppress("MagicNumber")
private fun shoulders(
    bearing: Bearing,
    foot: Float,
): Path =
    Path().apply {
        val half = bearing.shoulder
        val slope = bearing.slope
        moveTo(bearing.lean - 0.19f, 0.2f)
        cubicTo(-0.19f, 0.58f, -0.26f, 0.63f, -half * 0.55f, 0.7f + slope * 0.1f)
        cubicTo(-half * 0.92f, 0.76f + slope * 0.18f, -half, 0.88f + slope * 0.24f, -half * 1.05f, 1.45f)
        lineTo(-half * 1.12f, foot)
        lineTo(half * 1.12f, foot)
        lineTo(half * 1.05f, 1.45f)
        cubicTo(half, 0.88f + slope * 0.24f, half * 0.92f, 0.76f + slope * 0.18f, half * 0.55f, 0.7f + slope * 0.1f)
        cubicTo(0.26f, 0.63f, 0.19f, 0.58f, bearing.lean + 0.19f, 0.2f)
        close()
    }

@Suppress("MagicNumber")
private fun collar(collar: Collar): Path =
    Path().apply {
        when (collar) {
            Collar.NONE -> {
                return@apply
            }

            Collar.POINTS -> {
                through(
                    -0.19f,
                    0.46f,
                    -0.33f,
                    0.56f,
                    -0.42f,
                    0.74f,
                    0.42f,
                    0.74f,
                    0.33f,
                    0.56f,
                    0.19f,
                    0.46f,
                )
            }

            Collar.HIGH -> {
                through(-0.23f, 0.4f, -0.3f, 0.74f, 0.3f, 0.74f, 0.23f, 0.4f)
            }
        }
    }

@Suppress("MagicNumber")
private fun collarFromTheSide(collar: Collar): Path =
    Path().apply {
        when (collar) {
            Collar.NONE -> return@apply
            Collar.POINTS -> through(-0.27f, 0.46f, -0.4f, 0.62f, -0.44f, 0.84f, 0.2f, 0.84f, 0.24f, 0.7f, 0.08f, 0.5f)
            Collar.HIGH -> through(-0.31f, 0.36f, -0.4f, 0.84f, 0.24f, 0.84f, 0.12f, 0.45f)
        }
    }

/** A shape with straight sides, given as across and down of each corner in turn. */
@Suppress("MagicNumber")
private fun Path.through(vararg corners: Float) {
    moveTo(corners[0], corners[ONE])
    for (at in 2 until corners.size step 2) lineTo(corners[at], corners[at + ONE])
    close()
}

/** From the side, with one arm on the table. [unit] is negative across for somebody who looks to the left. */
@Suppress("MagicNumber")
internal fun sideways(
    bearing: Bearing,
    at: Offset,
    unit: Float,
    toTheLeft: Boolean,
): Path {
    val back = bearing.shoulder
    val path = Path()
    path.moveTo(-0.05f, -0.5f)
    path.cubicTo(0.2f, -0.5f, 0.32f, -0.34f, 0.31f, -0.13f)
    path.lineTo(0.4f, 0.09f)
    path.lineTo(0.32f, 0.13f)
    path.cubicTo(0.35f, 0.2f, 0.31f, 0.24f, 0.33f, 0.29f)
    path.cubicTo(0.34f, 0.42f, 0.24f, 0.46f, 0.08f, 0.42f)
    path.cubicTo(0.06f, 0.56f, 0.12f, 0.68f, 0.3f, 0.82f)
    path.cubicTo(0.42f, 0.94f, 0.46f, 1.06f, 0.62f, 1.16f)
    path.lineTo(1.3f, 1.2f)
    path.cubicTo(1.46f, 1.21f, 1.5f, 1.32f, 1.36f, 1.36f)
    path.lineTo(0.56f, 1.46f)
    path.lineTo(0.4f, DEEP)
    path.lineTo(-back, DEEP)
    path.cubicTo(-back * 0.98f, 1.7f, -back * 0.92f, 1f + bearing.slope * 0.2f, -0.42f, 0.8f)
    path.cubicTo(-0.28f, 0.7f, -0.26f, 0.5f, -0.28f, 0.34f)
    path.cubicTo(-0.46f, 0.2f, -0.46f, -0.14f, -0.38f, -0.28f)
    path.cubicTo(-0.3f, -0.46f, -0.18f, -0.5f, -0.05f, -0.5f)
    path.close()
    val head = at.copy(y = at.y - bearing.height * unit)
    val across = if (toTheLeft) -unit else unit
    return path.placed(head, across, unit).with(collarFromTheSide(bearing.collar).placed(head, across, unit))
}

private fun Path.placed(
    at: Offset,
    across: Float,
    down: Float,
): Path {
    transform(
        Matrix().apply {
            translate(at.x, at.y)
            scale(across, down)
        },
    )
    return this
}

/** Half a head, the same for everybody. */
private const val HEAD = 0.345f
private const val DEEP = 6f
