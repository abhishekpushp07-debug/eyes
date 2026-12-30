package studio.script.compiler.film

import studio.script.model.ir.ImageRegion
import studio.script.model.story.FilmTable
import studio.script.model.story.LanePart
import studio.script.model.story.WallClock
import studio.script.model.story.WallLanes
import studio.script.model.story.WallSpec

private const val RIGHT_MS = 0L
private const val SHORTEST_HOLE_MS = 120_000L
private const val RECT = 4
private const val PAIR = 2
private const val FIRST_OF_PAIR = 0

/** The holes a player finds once he has set every clock right. */
internal fun WallSpec.holes(films: FilmTable): List<LanePart> = WallLanes(WallClock(this, films).right()).holes

/**
 * What nobody could be asked about this wall. A hole that is there before the clocks are right gives its minutes away: a
 * piece of the true one is accepted as the true one.
 */
internal fun WallSpec.unfair(films: FilmTable): List<Unfair> {
    val wrong = feeds.any { it.camera.fastMs != RIGHT_MS && !it.camera.known }
    val early = wrong && WallLanes(WallClock(this, films)).holes.isNotEmpty()
    val short = holes(films).any { it.until - it.from < SHORTEST_HOLE_MS }
    return listOfNotNull(Unfair.BIND_HOLE_EARLY.takeIf { early }, Unfair.BIND_HOLE_SHORT.takeIf { short })
}

/** The rectangle around a region, in parts of the picture. */
internal class Box(
    private val x: ClosedFloatingPointRange<Double>,
    private val y: ClosedFloatingPointRange<Double>,
) {
    fun meets(other: Box?): Boolean = other != null && x.meets(other.x) && y.meets(other.y)

    private fun ClosedFloatingPointRange<Double>.meets(other: ClosedFloatingPointRange<Double>) =
        start <= other.endInclusive && other.start <= endInclusive
}

internal fun ImageRegion.box(): Box {
    if (coords.size == RECT) {
        val (left, top, width, height) = coords
        return Box(left..left + width, top..top + height)
    }
    val (across, down) = coords.withIndex().partition { it.index % PAIR == FIRST_OF_PAIR }
    return Box(across.minOf { it.value }..across.maxOf { it.value }, down.minOf { it.value }..down.maxOf { it.value })
}
