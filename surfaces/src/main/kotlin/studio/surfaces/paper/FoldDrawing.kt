package studio.surfaces.paper

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** The page is drawn once and laid down panel by panel, so the writing turns with its paper. */
internal fun Modifier.foldedPaper(
    table: FoldTable,
    paper: Color,
    ink: Color,
): Modifier =
    drawWithCache {
        val page = obtainGraphicsLayer()
        val painter = FoldPainter(table, page, paper, ink)
        onDrawWithContent {
            page.record { this@onDrawWithContent.drawContent() }
            with(painter) { paint() }
        }
    }

private class FoldPainter(
    private val table: FoldTable,
    private val page: GraphicsLayer,
    private val paper: Color,
    private val ink: Color,
) {
    private val across = FoldAxis(table.sheet, across = true)
    private val down = FoldAxis(table.sheet, across = false)

    fun DrawScope.paint() {
        for (step in NEXT..SHADOW) shadow(step * density)
        nest(down, false) { turned, upright ->
            nest(across, turned) { back, level ->
                drawLayer(page)
                // The writing of the other side shows through a little.
                if (back) drawRect(paper, alpha = COVER)
                drawRect(ink, style = Stroke(density), alpha = LINE)
                level()
                upright()
            }
        }
    }

    /** Soft at its rim, because many of them lie on each other. */
    private fun DrawScope.shadow(reach: Float) {
        val covered = table.sheet.place(table.pose)
        val from = Offset((covered.x * size.width).toFloat(), (covered.y * size.height).toFloat())
        val area = Size((covered.width * size.width).toFloat(), (covered.height * size.height).toFloat())
        val rim = CornerRadius(reach)
        drawRoundRect(
            ink,
            Offset(from.x - reach, from.y - reach * HALF),
            Size(
                area.width + reach / HALF,
                area.height + reach / HALF,
            ),
            rim,
            alpha = SOFT,
        )
    }

    /**
     * Seen from its back a packet shows the middle panel last, because the others lie behind it. Shade and creases of a panel
     * go to [paint] and not on top of it: what is folded the other way takes them along.
     */
    private fun DrawScope.nest(
        axis: FoldAxis,
        turned: Boolean,
        paint: DrawScope.(Boolean, creased: DrawScope.() -> Unit) -> Unit,
    ) {
        val middle = { panel(axis, axis.base) { paint(turned) { } } }
        if (!turned) middle()
        for (step in listOf(-NEXT, NEXT)) flap(axis, axis.base, step, turned, paint)
        if (turned) middle()
    }

    /** The panel beyond [from], and everything that hangs on it. */
    private fun DrawScope.flap(
        axis: FoldAxis,
        from: Int,
        step: Int,
        turned: Boolean,
        paint: DrawScope.(Boolean, creased: DrawScope.() -> Unit) -> Unit,
    ) {
        val next = from + step
        val crease = axis.crease(from, next) ?: return
        val part = table.turn(crease)
        val back = turned != (part > HALF)
        val angle = part * PI.toFloat()
        withTransform({ transform(turned(axis.across, axis.edge(maxOf(from, next)), step, angle, size)) }) {
            if (back) flap(axis, next, step, back, paint)
            panel(axis, next) {
                paint(back) {
                    drawRect(ink, alpha = sin(angle) * SHADE)
                    edges(axis, next)
                }
            }
            if (!back) flap(axis, next, step, back, paint)
        }
    }

    private fun DrawScope.panel(
        axis: FoldAxis,
        index: Int,
        paint: DrawScope.() -> Unit,
    ) {
        val from = axis.edge(index)
        val to = axis.edge(index + NEXT)
        if (axis.across) {
            clipRect(top = from * size.height, bottom = to * size.height, block = paint)
        } else {
            clipRect(left = from * size.width, right = to * size.width, block = paint)
        }
    }

    /** A crease stays visible in the open sheet, and the edge of a turned panel stands off from the paper below. */
    private fun DrawScope.edges(
        axis: FoldAxis,
        index: Int,
    ) {
        for (edge in listOf(index, index + NEXT)) {
            val at = axis.edge(edge)
            val start = if (axis.across) Offset(NONE, at * size.height) else Offset(at * size.width, NONE)
            val end = if (axis.across) Offset(size.width, start.y) else Offset(start.x, size.height)
            drawLine(ink, start, end, strokeWidth = CREASE * density, alpha = LINE)
        }
    }
}

/** The panels in one direction. Panel n lies between edge n and edge n + 1. */
private class FoldAxis(
    sheet: FoldedSheet,
    val across: Boolean,
) {
    private val creases = sheet.creases.filter { it.across == across }
    private val edges = listOf(NONE) + creases.map { sheet.at(it).toFloat() } + UNIT

    val base = edges.dropLast(NEXT).indexOfLast { it <= FoldedSheet.MIDDLE }

    fun edge(index: Int): Float = edges[index]

    fun crease(
        from: Int,
        next: Int,
    ): Crease? = creases.getOrNull(minOf(from, next))
}

/** Turns what lies beyond the crease at [line] towards the player and over, seen from a hand's distance above the table. */
internal fun turned(
    across: Boolean,
    line: Float,
    side: Int,
    angle: Float,
    size: Size,
): Matrix {
    val crease = line * (if (across) size.height else size.width)
    val centre = (if (across) size.width else size.height) * HALF
    val near = side * sin(angle) / (size.maxDimension * DISTANCE)
    val turn = Matrix()
    turn.values[if (across) Matrix.ScaleY else Matrix.ScaleX] = cos(angle) - crease * near
    turn.values[if (across) Matrix.TranslateY else Matrix.TranslateX] = crease * (UNIT + near * crease - cos(angle))
    turn.values[if (across) Matrix.SkewX else Matrix.SkewY] = -centre * near
    turn.values[if (across) Matrix.TranslateX else Matrix.TranslateY] = centre * near * crease
    turn.values[if (across) Matrix.Perspective1 else Matrix.Perspective0] = -near
    turn.values[Matrix.Perspective2] = UNIT + near * crease
    return turn
}

private const val NEXT = 1
private const val NONE = 0f
private const val HALF = 0.5f
private const val UNIT = 1f
private const val DISTANCE = 2.5f
private const val COVER = 0.92f
private const val SHADE = 0.28f
private const val LINE = 0.2f
private const val SOFT = 0.014f
private const val SHADOW = 8
private const val CREASE = 1f
