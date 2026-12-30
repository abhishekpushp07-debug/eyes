package studio.surfaces.timeline

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.drawscope.Stroke as Pen

/** Where one thread hangs in this frame, in px. [shift] is how far the night has been pulled up, in dp. */
internal class ThreadSpot(
    val x: Float,
    val shift: Double,
    val ink: Float,
)

/** How far a strand hangs beside the thread, in dp. */
internal const val PART = 7f

/** Draws one thread. A path is kept from frame to frame, so a frame costs nothing that grows with the night. */
internal class ThreadPainter(
    private val inks: NightInks,
) {
    private val path = Path()

    fun DrawScope.thread(
        strand: Strand,
        spot: ThreadSpot,
    ) {
        if (strand.lane.things.isEmpty()) return
        hairline(spot, strand.span, strand.splits)
        meant(spot, strand)
        for (stroke in strand.strokes) ink(spot, stroke)
        for (split in strand.splits) {
            for (side in listOf(Side.FIRST, Side.SECOND)) strandOf(split, side, spot)
        }
        for (ghost in strand.ghosts) ghost(spot, ghost)
        // What hangs between the strands clears the thread around it, so it goes first and hides no other knot.
        for (knot in strand.knots) if (knot.lean == MIDDLE) knot(spot, knot)
        for (knot in strand.knots) if (knot.lean != MIDDLE) knot(spot, knot)
    }

    private fun DrawScope.y(
        spot: ThreadSpot,
        height: Double,
    ): Float = ((height - spot.shift) * density).toFloat()

    /** The bare thread. It hangs from its name and frays out under the last thing, where nobody has asked yet. */
    private fun DrawScope.hairline(
        spot: ThreadSpot,
        span: ClosedFloatingPointRange<Double>,
        splits: List<Split>,
    ) {
        val fine = HAIR.dp.toPx()
        val color = inks.bare
        val end = y(spot, maxOf(span.endInclusive, splits.lastOrNull()?.end ?: span.endInclusive))
        drawLine(color, Offset(spot.x, START), Offset(spot.x, y(spot, span.start)), fine, alpha = spot.ink * LOOSE)
        var from = y(spot, span.start)
        for (split in splits) {
            val (start, close) = y(spot, split.start) to y(spot, split.end)
            drawLine(color, Offset(spot.x, from), Offset(spot.x, start), fine, alpha = spot.ink)
            // Before the strands stand apart the thread is still one.
            val whole = spot.ink * (FULL - split.open).toFloat()
            if (whole > START) drawLine(color, Offset(spot.x, start), Offset(spot.x, close), fine, alpha = whole)
            from = close
        }
        if (end > from) drawLine(color, Offset(spot.x, from), Offset(spot.x, end), fine, alpha = spot.ink)
        val piece = FRAY.dp.toPx()
        repeat(PIECES) {
            val at = end + piece * it
            val left = LOOSE * (PIECES - it) / PIECES
            drawLine(color, Offset(spot.x, at), Offset(spot.x, at + piece), fine, alpha = spot.ink * left)
        }
    }

    private fun DrawScope.ink(
        spot: ThreadSpot,
        stroke: Stroke,
    ) {
        val wide = if (stroke.thing == null) QUIET else STAY
        bar(spot, stroke.from to stroke.to, wide.dp.toPx(), inks.ink, stroke.ink.toFloat())
    }

    /** Where a time is only about right he may have meant any of these minutes: a stay, but a pale one. */
    private fun DrawScope.meant(
        spot: ThreadSpot,
        strand: Strand,
    ) {
        fun pale(
            at: ThreadSpot,
            from: Double,
            to: Double,
            things: List<Thing>,
        ) {
            val about = things.maxOf { it.fact.about } * strand.scale
            if (about > MIDDLE) bar(at, from - about to to + about, STAY.dp.toPx(), inks.ink, VAGUE)
        }
        for (knot in strand.knots) pale(beside(spot, knot), knot.from, knot.to, knot.things)
        for (stroke in strand.strokes) stroke.thing?.let { pale(spot, stroke.from, stroke.to, listOf(it)) }
    }

    private fun DrawScope.bar(
        spot: ThreadSpot,
        span: Pair<Double, Double>,
        wide: Float,
        color: Color,
        ink: Float,
    ) {
        val top = y(spot, span.first)
        val tall = y(spot, span.second) - top
        if (tall <= START || top > size.height || top + tall < START) return
        val round = CornerRadius(minOf(wide, tall) / HALF)
        drawRoundRect(color.seen(spot), Offset(spot.x - wide / HALF, top), Size(wide, tall), round, alpha = ink)
    }

    private fun DrawScope.strandOf(
        split: Split,
        side: Side,
        spot: ThreadSpot,
    ) {
        val x = spot.x + (side.lean * split.open).toFloat() * PART.dp.toPx()
        val (start, from) = y(spot, split.start) to y(spot, split.from)
        val (to, end) = y(spot, split.to) to y(spot, split.end)
        if (end < START || start > size.height) return
        path.rewind()
        path.moveTo(spot.x, start)
        val above = (start + from) / HALF
        path.cubicTo(spot.x, above, x, above, x, from)
        path.lineTo(x, to)
        val below = (to + end) / HALF
        path.cubicTo(x, below, spot.x, below, spot.x, end)
        val color = if (split.bare) inks.bare else sideInk(side.lean)
        val wide = if (split.bare) HAIR else TWINE
        val ink = split.open.toFloat()
        drawPath(path, color.seen(spot), ink, Pen(wide.dp.toPx()))
        if (split.bare) return
        for (bare in split.silent) {
            val (top, foot) = Offset(x, y(spot, bare.from)) to Offset(x, y(spot, bare.to))
            drawLine(inks.ground, top, foot, (TWINE + HAIR).dp.toPx(), alpha = ink)
            drawLine(inks.bare.seen(spot), top, foot, HAIR.dp.toPx(), alpha = ink)
        }
    }

    private fun DrawScope.ghost(
        spot: ThreadSpot,
        ghost: Ghost,
    ) {
        val y = y(spot, ghost.y)
        val half = TICK.dp.toPx()
        val ink = spot.ink * ghost.ink.toFloat() * PALE
        drawLine(inks.ink, Offset(spot.x - half, y), Offset(spot.x + half, y), HAIR.dp.toPx(), alpha = ink)
    }

    private fun DrawScope.beside(
        spot: ThreadSpot,
        knot: Knot,
    ) = ThreadSpot(spot.x + knot.lean.toFloat() * PART.dp.toPx(), spot.shift, spot.ink)

    private fun DrawScope.knot(
        spot: ThreadSpot,
        knot: Knot,
    ) {
        val at = beside(spot, knot)
        val span = knot.from - knot.above to knot.to + knot.below
        val wide = BEAD.toFloat() * HALF
        if (knot.lean == MIDDLE) {
            val clear = span.first - CLEAR to span.second + CLEAR
            bar(at, clear, (wide + CLEAR * HALF).dp.toPx(), inks.ground, FULL.toFloat())
        }
        bar(at, span, wide.dp.toPx(), sideInk(knot.lean), FULL.toFloat())
        if (knot.things.size > ALONE) {
            drawCircle(inks.ground, EYE.dp.toPx(), Offset(at.x, y(at, (span.first + span.second) / HALF)))
        }
    }

    /** Paler by mixing with the ground, so that the bare thread does not shine through what lies on it. */
    private fun Color.seen(spot: ThreadSpot): Color = lerp(inks.ground, this, spot.ink)

    private fun sideInk(lean: Double): Color = lerp(inks.ink, inks.second, lean.coerceAtLeast(MIDDLE).toFloat())

    private companion object {
        const val START = 0f
        const val MIDDLE = 0.0
        const val HALF = 2f
        const val QUIET = 2f
        const val TWINE = 3f
        const val STAY = 6f
        const val TICK = 7f
        const val CLEAR = 1.5f
        const val PALE = 0.45f
        const val VAGUE = 0.3f
        const val LOOSE = 0.45f
        const val FRAY = 8f
        const val PIECES = 5
        const val EYE = 1.75f
        const val ALONE = 1
    }
}
