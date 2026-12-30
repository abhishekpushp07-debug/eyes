package studio.script.compiler.bind

import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt

// The narrowest phone, the smallest thing a thumb hits on it, and the room around what was drawn, in dp.
private const val PHONE = 360.0
private const val THUMB = 48
private const val ROOM = 8

/** Places are typed in hundredths of the picture. */
private const val FULL = 100
private const val EDGE = 0
private const val ONE = 1
private const val PAIR = 2
private const val TRIANGLE = 3

/** Less than this is a matter of arithmetic. */
private const val HAIR = 1e-6

/** How much of a thumb must lie on a place, for hands do not draw straight lines. */
private const val MOST = 0.9

/**
 * What a hand drew on a picture of this [aspect] beside the places that are [near], made fit for a thumb. It is worked out in
 * hundredths: left, top, right and bottom of a rectangle, or across and down of every corner of an outline.
 */
internal class Drawing(
    aspect: String?,
    private val near: List<Region>,
) {
    private val phone = listOf(PHONE, PHONE / ArtBinding.ratio(aspect))
    private val room = phone.map { ceil(ROOM * FULL / it).toInt() }
    private val thumb = phone.map { ceil(THUMB * FULL / it).toInt().coerceAtMost(FULL) }

    fun region(
        id: String,
        corners: List<Corner>,
        ref: SourceRef,
    ): Outcome<Region> {
        val shape = if (corners.size > PAIR) "polygon" else "rect"
        val marks = if (corners.size > PAIR) outline(corners) else box(corners)
        val drawn = marks.region(id, shape)
        val grown = marks.indices.fold(marks) { grown, index -> pushed(grown, index, drawn) }
        val region = grown.region(id, shape)
        val over = near.find { Geometry.validate(listOf(it, region)) == ProblemCode.BIND_REGION_OVERLAP }
        val (code, words) =
            when {
                over != null -> {
                    ProblemCode.BIND_REGION_OVERLAP to "This lies over the place '${over.altLabel ?: over.id}'"
                }

                !hit(grown, region) -> {
                    val sides = "${grown.dp(EDGE)} by ${grown.dp(ONE)} dp"
                    ProblemCode.BIND_REGION_BOUNDS to "On a small phone this is $sides. A thumb needs $THUMB by $THUMB"
                }

                else -> {
                    return Outcome.Ok(region)
                }
            }
        return Outcome.Err(listOf(invalid(ref, words, code)))
    }

    private fun List<Int>.dp(axis: Int): Int =
        ((along(axis).last - along(axis).first) * phone[axis] / FULL).roundToInt()

    /** One side moves out as far as there is room, not onto a neighbour, and never into what was drawn. */
    private fun pushed(
        marks: List<Int>,
        index: Int,
        drawn: Region,
    ): List<Int> {
        val along = marks.along(index % PAIR)
        val side = (marks[index] * PAIR).compareTo(along.first + along.last)
        return (room[index % PAIR] downTo ONE)
            .map { step -> marks.toMutableList().also { it[index] = (it[index] + side * step).coerceIn(EDGE, FULL) } }
            .find { free(it.region(drawn.id, drawn.shape), drawn) } ?: marks
    }

    private fun free(
        grown: Region,
        drawn: Region,
    ): Boolean =
        Geometry.common(grown, drawn) > Geometry.common(drawn, drawn) - HAIR &&
            near.none { Geometry.common(grown, it) > Geometry.common(drawn, it) + HAIR }

    /** Whether a thumb fits on it somewhere. */
    private fun hit(
        marks: List<Int>,
        region: Region,
    ): Boolean {
        val (wide, high) = thumb
        val across = marks.along(EDGE)
        val down = marks.along(ONE)
        val enough = MOST * wide * high / FULL / FULL
        return (across.first..across.last - wide).any { x ->
            (down.first..down.last - high).any { y ->
                Geometry.common(listOf(x, y, x + wide, y + high).region("", "rect"), region) >= enough
            }
        }
    }

    /** From the lowest mark of one direction to the highest. */
    private fun List<Int>.along(axis: Int): IntRange {
        val marks = filterIndexed { index, _ -> index % PAIR == axis }
        return marks.min()..marks.max()
    }

    private fun List<Int>.region(
        id: String,
        shape: String,
    ): Region {
        val coords = if (shape == "rect") take(PAIR) + drop(PAIR).zip(this) { far, start -> far - start } else this
        return Region(id, shape, coords.map { it.toDouble() / FULL }, null)
    }

    /** In hundredths, and never outside the picture. */
    private fun inside(part: Double): Double = (part * FULL).coerceIn(EDGE.toDouble(), FULL.toDouble())

    private fun box(corners: List<Corner>): List<Int> {
        val across = corners.map { inside(it.x) }
        val down = corners.map { inside(it.y) }
        val start = listOf(across.min(), down.min()).map { floor(it + HAIR).toInt() }
        return start + listOf(across.max(), down.max()).map { ceil(it - HAIR).toInt() }
    }

    private fun outline(corners: List<Corner>): List<Int> {
        val dots =
            corners.map { listOf(inside(it.x).roundToInt(), inside(it.y).roundToInt()) }
        return thin(dots + listOf(dots.first())).dropLast(ONE).flatten()
    }

    /** Only the corners a person would type. The others lie on the straight line between two of them. */
    private fun thin(dots: List<List<Int>>): List<List<Int>> {
        if (dots.size < TRIANGLE) return dots
        val far = (ONE until dots.lastIndex).maxBy { off(dots[it], dots.first(), dots.last()) }
        if (off(dots[far], dots.first(), dots.last()) <= ONE) return listOf(dots.first(), dots.last())
        return thin(dots.take(far.inc())).dropLast(ONE) + thin(dots.drop(far))
    }

    private fun off(
        dot: List<Int>,
        from: List<Int>,
        to: List<Int>,
    ): Double {
        val (x, y) = dot.zip(from) { a, b -> (a - b).toDouble() }
        val (across, down) = to.zip(from) { a, b -> (a - b).toDouble() }
        val length = hypot(across, down)
        return if (length > EDGE) abs(across * y - down * x) / length else hypot(x, y)
    }
}
