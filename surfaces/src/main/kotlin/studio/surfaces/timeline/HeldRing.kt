package studio.surfaces.timeline

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.drawscope.Stroke as Pen

/** The ink of one held thing: from where to where, how far beside the thread, and [parted] when strands run through it. */
internal class HeldInk(
    val from: Double,
    val to: Double,
    val lean: Double,
    val parted: Boolean = false,
)

/** Null when it hangs on another thread. A knot is held as a whole, whichever of its things he took. */
internal fun Strands.inkOf(
    strand: Strand,
    thing: Thing,
): HeldInk? {
    if (thing !in strand.lane.things) return null
    val knot = strand.knots.firstOrNull { thing in it.things }
    if (knot != null) return HeldInk(knot.from - knot.above, knot.to + knot.below, knot.lean)
    val off = strand.off(thing)
    val (from, to) = height(thing.from) + off to height(thing.to) + off
    val inside = strand.splits.firstOrNull { from >= it.from && to <= it.to }
    if (inside != null) return HeldInk(from, to, inside.sideOf(thing).lean)
    return HeldInk(from, to, Side.MIDDLE.lean, strand.splits.any { it.from >= from && it.to <= to })
}

/** A ring around each thing he holds, so that he finds it again while he reads its slip. */
internal fun DrawScope.rings(
    strands: Strands,
    hung: HungThread,
    held: List<Thing>,
    color: Color,
) {
    val pen = Pen(FINE.dp.toPx())
    for (thing in held) {
        val ink = strands.inkOf(hung.strand, thing) ?: continue
        val x = hung.spot.x + ink.lean.toFloat() * PART.dp.toPx()
        val half = (if (ink.parted) AROUND + PART else AROUND).dp.toPx()
        val top = ((ink.from - hung.spot.shift - CLEAR) * density).toFloat()
        val foot = ((ink.to - hung.spot.shift + CLEAR) * density).toFloat()
        drawRoundRect(color, Offset(x - half, top), Size(half + half, foot - top), CornerRadius(half), pen)
    }
}

/** Two rings side by side on a split do not touch. */
private const val AROUND = 6.25f
private const val CLEAR = 1.75
private const val FINE = 1.5f
