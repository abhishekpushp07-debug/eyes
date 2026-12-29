package studio.surfaces.timeline

import kotlin.math.abs

/**
 * The words of what he has touched come to the front. The ones that stand in their way go, and come back when he lets
 * go, so that a knot without words says what it is to the thumb that asks.
 */
internal fun Strands.speaking(
    strand: Strand,
    held: List<Thing>,
): List<Caption> {
    val silent = held.filter { asked -> asked in strand.lane.things && strand.captions.none { it.names(asked) } }
    if (silent.isEmpty()) return strand.captions
    val front = mutableListOf<Caption>()
    for (thing in silent) {
        val y = height(thing.from)
        val side = strand.splits.firstOrNull { y >= it.from && y <= it.to }?.sideOf(thing) ?: Side.MIDDLE
        if (front.all { abs(it.y - y) >= words.caption }) front.add(Caption(y, thing, side))
    }
    val stay =
        strand.captions.filter { old ->
            val room = words.caption + if (old.tall) words.line else NONE
            front.all { abs(it.y - old.y) >= room }
        }
    return stay + front
}

private fun Caption.names(asked: Thing): Boolean = thing === asked || other === asked

private const val NONE = 0.0
