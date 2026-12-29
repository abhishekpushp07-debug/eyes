package studio.surfaces.paper

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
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
        val path = Path()

        fun point(
            along: Float,
            across: Float,
        ) = if (level) path.lineTo(along, across) else path.lineTo(across, along)
        path.moveTo(if (level) NONE else far, if (level) far else NONE)
        edge.teeth.forEachIndexed { index, tooth ->
            point(length * index / edge.teeth.lastIndex, (line + tooth.toFloat()) * length)
        }
        point(length, far)
        path.close()
        return path
    }

    private companion object {
        const val NONE = 0f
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
    val fibre = Studio.colors.onAccent.copy(alpha = FIBRE)
    val paper = Studio.colors.paper
    Box(
        modifier
            .graphicsLayer {
                this.shape = shape
                clip = true
                shadowElevation = LIFT.dp.toPx()
            }.background(paper)
            .drawWithCache {
                val outline = piece.outline(size)
                val edge = Stroke(EDGE.dp.toPx())
                onDrawWithContent {
                    drawContent()
                    drawPath(outline, fibre, style = edge)
                }
            },
    ) { face() }
}

private const val FIBRE = 0.55f
private const val EDGE = 3
private const val LIFT = 3
