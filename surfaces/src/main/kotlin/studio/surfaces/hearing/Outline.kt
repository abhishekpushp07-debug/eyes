package studio.surfaces.hearing

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation

/**
 * How somebody is built, counted in heads: 1 is from crown to chin. No two people in a room are alike, and none of them is anybody:
 * a face would be one the writer never described.
 */
@Suppress("MagicNumber") // The measures of a drawing.
internal enum class Build(
    val shoulder: Float,
    val head: Float,
    val turn: Float,
    val hair: Hair,
) {
    BROAD(1.02f, 0.36f, 0f, Hair.SHORT),
    NARROW(0.84f, 0.33f, 0.07f, Hair.SHORT),
    SLIGHT(0.76f, 0.34f, -0.05f, Hair.LONG),
    HEAVY(1.1f, 0.38f, -0.06f, Hair.SHORT),
    WRAPPED(0.9f, 0.34f, 0.03f, Hair.CLOTH),
}

internal enum class Hair { SHORT, LONG, CLOTH }

/** From the front, or from behind: in the dark that is the same outline. [at] is the middle of the head, [foot] where it ends. */
@Suppress("MagicNumber") // The points of a drawing.
internal fun facing(
    build: Build,
    at: Offset,
    unit: Float,
    foot: Float,
): Path {
    val path = Path()
    val turn = build.turn
    val half = build.head
    path.moveTo(turn, -0.5f)
    path.cubicTo(turn + half * 0.8f, -0.5f, turn + half * 1.08f, -0.28f, turn + half, -0.02f)
    path.cubicTo(turn * 1.7f + half * 0.95f, 0.22f, turn * 1.7f + half * 0.55f, 0.48f, turn * 1.7f, 0.5f)
    path.cubicTo(turn * 1.7f - half * 0.55f, 0.48f, turn - half * 0.95f, 0.22f, turn - half, -0.02f)
    path.cubicTo(turn - half * 1.08f, -0.28f, turn - half * 0.8f, -0.5f, turn, -0.5f)
    path.close()
    val hair =
        when (build.hair) {
            Hair.SHORT -> Path()
            Hair.LONG -> toTheJaw(half)
            Hair.CLOTH -> cloth(half)
        }
    val body = shoulders(build.shoulder, (foot - at.y) / unit)
    return listOf(
        body,
        hair,
    ).fold(path.placed(at, unit, unit)) { whole, part -> whole.with(part.placed(at, unit, unit)) }
}

/** One outline out of two, so that the light runs around both and never between them. Only exact in the size it is drawn in. */
private fun Path.with(other: Path): Path = Path.combine(PathOperation.Union, this, other)

@Suppress("MagicNumber")
private fun shoulders(
    half: Float,
    foot: Float,
): Path =
    Path().apply {
        moveTo(-0.2f, 0.2f)
        cubicTo(-0.2f, 0.58f, -0.26f, 0.63f, -half * 0.55f, 0.74f)
        cubicTo(-half * 0.9f, 0.84f, -half, 0.98f, -half * 1.05f, 1.45f)
        lineTo(-half * 1.12f, foot)
        lineTo(half * 1.12f, foot)
        lineTo(half * 1.05f, 1.45f)
        cubicTo(half, 0.98f, half * 0.9f, 0.84f, half * 0.55f, 0.74f)
        cubicTo(0.26f, 0.63f, 0.2f, 0.58f, 0.2f, 0.2f)
        close()
    }

@Suppress("MagicNumber")
private fun toTheJaw(half: Float): Path =
    Path().apply {
        moveTo(0f, -0.55f)
        cubicTo(half * 0.95f, -0.56f, half * 1.25f, -0.25f, half * 1.28f, 0.1f)
        cubicTo(half * 1.3f, 0.32f, half * 1.22f, 0.44f, half * 1.05f, 0.5f)
        lineTo(-half * 1.05f, 0.5f)
        cubicTo(-half * 1.22f, 0.44f, -half * 1.3f, 0.32f, -half * 1.28f, 0.1f)
        cubicTo(-half * 1.25f, -0.25f, -half * 0.95f, -0.56f, 0f, -0.55f)
        close()
    }

/** Cloth over the head falls to the shoulders. */
@Suppress("MagicNumber")
private fun cloth(half: Float): Path =
    Path().apply {
        moveTo(0f, -0.56f)
        cubicTo(half * 1.3f, -0.56f, half * 1.35f, 0f, half * 1.4f, 0.4f)
        cubicTo(half * 1.5f, 0.75f, half * 1.9f, 0.85f, half * 2f, 1f)
        lineTo(-half * 2f, 1f)
        cubicTo(-half * 1.9f, 0.85f, -half * 1.5f, 0.75f, -half * 1.4f, 0.4f)
        cubicTo(-half * 1.35f, 0f, -half * 1.3f, -0.56f, 0f, -0.56f)
        close()
    }

/** From the side, with one arm on the table. [unit] is negative across for somebody who looks to the left. */
@Suppress("MagicNumber")
internal fun sideways(
    build: Build,
    at: Offset,
    unit: Float,
    toTheLeft: Boolean,
): Path {
    val back = build.shoulder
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
    path.cubicTo(-back * 0.98f, 1.7f, -back * 0.92f, 1.1f, -0.42f, 0.8f)
    path.cubicTo(-0.28f, 0.7f, -0.26f, 0.5f, -0.28f, 0.34f)
    path.cubicTo(-0.46f, 0.2f, -0.46f, -0.14f, -0.38f, -0.28f)
    path.cubicTo(-0.3f, -0.46f, -0.18f, -0.5f, -0.05f, -0.5f)
    path.close()
    val hair = Path().apply { if (build.hair == Hair.LONG) addOval(Rect(-0.58f, -0.2f, -0.2f, 0.42f)) }
    val across = if (toTheLeft) -unit else unit
    return path.placed(at, across, unit).with(hair.placed(at, across, unit))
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

private const val DEEP = 6f
