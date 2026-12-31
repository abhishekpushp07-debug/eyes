package studio.surfaces.paper

import studio.ui.phone.paper.Laid
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.tan

/** The ink of one cut in cells of one size: 0 is bare paper, 1 a full stroke. */
internal class Ink(
    private val wide: Int,
    private val dark: FloatArray,
) {
    val tall: Int = dark.size / wide

    /** One cell with ink, seen from the middle of the cut. */
    class Dot(
        val x: Float,
        val y: Float,
        val dark: Float,
    ) {
        /** Its upper part goes to the right and its lower part to the left. What is level stays level. */
        fun leaned(slope: Float): Dot = Dot(x - y * slope, y, dark)
    }

    val dots: List<Dot>
        get() =
            dark.indices.filter { dark[it] > FAINT }.map {
                Dot(it % wide - middle(wide), it / wide - middle(tall), dark[it])
            }

    /** How much ink falls on ink when the [dots] of another cut are pushed this far. */
    fun common(
        dots: List<Dot>,
        right: Int,
        down: Int,
    ): Float {
        var sum = BARE
        for (dot in dots) {
            val x = (dot.x + right + middle(wide)).roundToInt()
            val y = (dot.y + down + middle(tall)).roundToInt()
            if (x in NONE until wide && y in NONE until tall) sum += dark[y * wide + x] * dot.dark
        }
        return sum
    }

    private fun middle(cells: Int) = (cells - ONE) * HALF

    companion object {
        /** Reads the ink from the colours of a picture. [cell] is the side of a cell in pixels. */
        fun of(
            pixels: IntArray,
            width: Int,
            cell: Float,
        ): Ink {
            val light = IntArray(pixels.size) { pixels[it].light() }
            val paper = light.sorted()[light.size / PAIR].coerceAtLeast(ONE)
            val wide = (width / cell).toInt().coerceAtLeast(ONE)
            val tall = (pixels.size / width / cell).toInt().coerceAtLeast(ONE)
            val sum = FloatArray(wide * tall)
            val count = IntArray(wide * tall)
            for (at in light.indices) {
                val x = (at % width / cell).toInt().coerceAtMost(wide - ONE)
                val y = (at / width / cell).toInt().coerceAtMost(tall - ONE)
                sum[y * wide + x] += ((paper - light[at]) / (paper * FULL)).coerceIn(BARE, WHOLE)
                count[y * wide + x]++
            }
            return Ink(wide, FloatArray(sum.size) { sum[it] / count[it].coerceAtLeast(ONE) })
        }
    }
}

/**
 * Lays the second cut on the first, pushing it and leaning its letter until the most ink falls on ink. A hand that
 * disguises itself leans its stems and leaves a cross-stroke level, so a turn would never bring both together. It does
 * so for any two cuts and says nothing about them: strokes that another hand made stand out, however the letter is
 * leaned. It waits for its [turn] before each try, so that no frame has to carry the whole search. [height] is that of
 * the second in heights of the first.
 */
internal suspend fun lay(
    first: Ink,
    second: Ink,
    height: Float,
    turn: suspend () -> Unit,
): Laid {
    val dots = second.dots
    // The smallest angle comes first: of two that fit alike it is the one that is kept.
    val tries =
        (-TURNS..TURNS).sortedBy { it * it }.map {
            turn()
            first.meet(dots, it * STEP)
        }
    val best = tries.maxBy { it.common }
    val unit = WHOLE / first.tall
    return Laid(best.right * unit, best.down * unit, height, best.angle)
}

private class Meeting(
    val common: Float,
    val right: Int,
    val down: Int,
    val angle: Float,
)

private fun Ink.meet(
    dots: List<Ink.Dot>,
    angle: Float,
): Meeting {
    val arc = angle / HALF_TURN * PI.toFloat()
    val leaned = dots.map { it.leaned(tan(arc)) }
    var best = Meeting(BARE, NONE, NONE, angle)
    for (down in -SHIFT..SHIFT) {
        for (right in -SHIFT..SHIFT) {
            val common = common(leaned, right, down)
            if (common > best.common) best = Meeting(common, right, down, angle)
        }
    }
    return best
}

private fun Int.light() = (this and BYTE) + (this shr EIGHT and BYTE) + (this shr EIGHT + EIGHT and BYTE)

private const val BARE = 0f
private const val HALF = 0.5f
private const val WHOLE = 1f
private const val NONE = 0
private const val ONE = 1
private const val PAIR = 2

/** Lines printed on the paper are no ink. */
private const val FAINT = 0.3f

/** A pixel this much darker than its paper is a full stroke. */
private const val FULL = 0.6f

/** Degrees. Nobody writes the same character more than this far apart. */
private const val STEP = 5f
private const val TURNS = 9
private const val SHIFT = 12
private const val HALF_TURN = 180f
private const val BYTE = 0xff
private const val EIGHT = 8
