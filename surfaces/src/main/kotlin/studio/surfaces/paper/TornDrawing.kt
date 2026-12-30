package studio.surfaces.paper

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import studio.script.model.story.PaperSize
import studio.script.model.story.TornEdge
import studio.ui.kit.Studio

/**
 * One torn piece on the table, for a tear of the length one. The mean line of the tear is where the two halves were one sheet,
 * so two pieces whose lines meet are the whole sheet again.
 */
@Immutable
internal class TornPiece(
    val edge: TornEdge,
    size: PaperSize,
) {
    val level = edge.side == TornEdge.Side.TOP || edge.side == TornEdge.Side.BOTTOM

    /** The tear closes this piece below or on the right. */
    val first = edge.side == TornEdge.Side.BOTTOM || edge.side == TornEdge.Side.RIGHT
    private val body = if (level) size.height.toFloat() / size.width else size.width.toFloat() / size.height
    private val out = (if (first) edge.teeth.max() else -edge.teeth.min()).toFloat().coerceAtLeast(NONE)

    /** Across the tear: the paper and its longest tooth. */
    val depth = body + out

    /** From the piece's outer side to the mean line, or for the second piece from the tip of its longest tooth. */
    val line = if (first) body else out

    fun outline(box: Size): Path {
        val length = if (level) box.width else box.height
        val far = if (first) NONE else depth * length
        val path = tear(box)
        path.lineTo(if (level) length else far, if (level) far else length)
        path.lineTo(if (level) NONE else far, if (level) far else NONE)
        path.close()
        return path
    }

    /** Paper never tears in corners. Both halves are rounded alike, so what fitted before still fits. */
    fun tear(box: Size): Path {
        val length = if (level) box.width else box.height
        val teeth = edge.teeth.map { (line + it.toFloat()) * length }
        val step = length / teeth.lastIndex
        val path = Path()
        if (level) path.moveTo(NONE, teeth.first()) else path.moveTo(teeth.first(), NONE)
        for (index in teeth.indices.drop(NEXT)) {
            val before = teeth[index - NEXT]
            val half = (index - HALF) * step
            val middle = (before + teeth[index]) * HALF
            val corner = (index - NEXT) * step
            if (level) {
                path.quadraticTo(
                    corner,
                    before,
                    half,
                    middle,
                )
            } else {
                path.quadraticTo(before, corner, middle, half)
            }
        }
        if (level) path.lineTo(length, teeth.last()) else path.lineTo(teeth.last(), length)
        return path
    }

    private companion object {
        const val NONE = 0f
        const val NEXT = 1
        const val HALF = 0.5f
    }
}

@Immutable
private class TornShape(
    private val piece: TornPiece,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline = Outline.Generic(piece.outline(size))
}

/** The sheet's own face, cut along its tear. Torn paper is lighter at the edge, where the fibres stand open. */
@Composable
internal fun tornPiece(
    piece: TornPiece,
    modifier: Modifier,
    face: @Composable () -> Unit,
) {
    val shape = remember(piece) { TornShape(piece) }
    val paper = Studio.colors.paper
    val fibre = lerp(paper, Color.White, FIBRE)
    Box(
        modifier
            .graphicsLayer {
                this.shape = shape
                clip = true
                shadowElevation = LIFT.dp.toPx()
            }.background(paper)
            .drawWithCache {
                val tear = piece.tear(size)
                val edge = Stroke(EDGE.dp.toPx())
                onDrawWithContent {
                    drawContent()
                    drawPath(tear, fibre, style = edge)
                }
            },
    ) { face() }
}

private const val FIBRE = 0.8f
private const val EDGE = 5
private const val LIFT = 3
