package studio.surfaces.hearing

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import studio.ui.kit.Studio
import studio.ui.kit.components.Text

/** The words he answers, torn from the record: two sentences are compared when both can be seen. Off his paper it needs a [ground]. */
@Composable
internal fun tornStrip(
    row: RecordRow,
    look: RecordLook,
    ground: Color = Color.Transparent,
) {
    val said = Studio.lexicon.text(AGAINST, "number" to row.number.toString(), "words" to row.words)
    val lines = if (LocalDensity.current.fontScale < LARGE) ONE else TWO
    Row(
        Modifier
            .fillMaxWidth()
            .drawWithCache {
                val torn = tornEdge()
                val x = look.margin.toPx()
                val edge = Stroke(HAIR.dp.toPx())
                onDrawBehind {
                    drawPath(torn, ground)
                    drawPath(torn, look.ink.held)
                    drawPath(torn, look.ink.hair, style = edge)
                    drawLine(look.ink.hair, Offset(x, START), Offset(x, size.height - TOOTH.dp.toPx()), edge.width)
                }
            }.padding(top = COLUMN.dp, bottom = (COLUMN + GAP).dp)
            .clearAndSetSemantics { contentDescription = said },
    ) {
        Text(
            row.number.toString(),
            Modifier.alignByBaseline().width(look.margin).padding(end = GAP.dp),
            look.number,
            look.ink.quiet,
        )
        Text(
            row.words,
            Modifier.alignByBaseline().padding(start = COLUMN.dp, end = EDGE_ROOM.dp),
            remember(look, row) { look.words(row.words) },
            look.ink.words,
            maxLines = lines,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Paper does not tear along a ruler. The teeth follow one another without a pattern, and always the same. */
private fun CacheDrawScope.tornEdge(): Path {
    val step = TOOTH.dp.toPx()
    val torn = Path()
    torn.lineTo(size.width, START)
    val teeth = (size.width / step).toInt() + ONE
    for (at in teeth downTo NONE) torn.lineTo(at * step, size.height - step * TEETH[at % TEETH.size])
    torn.close()
    return torn
}

/** A sheet from which a piece was torn: the corner is gone. */
internal object TornCorner : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val step = with(density) { TOOTH.dp.toPx() }
        val left = Path()
        left.lineTo(size.width - CORNER * step, START)
        for (at in ONE until CORNER) {
            val deep = step * TEETH[at]
            left.lineTo(size.width - (CORNER - at) * step - deep, at * step + deep)
        }
        left.lineTo(size.width, CORNER * step)
        left.lineTo(size.width, size.height)
        left.lineTo(START, size.height)
        left.close()
        return Outline.Generic(left)
    }
}

private const val AGAINST = "hearing.paper.against"
private const val LARGE = 1.3f
private const val TWO = 2
private const val GAP = 4
private const val TOOTH = 5
private const val CORNER = 4

@Suppress("MagicNumber") // How deep each tooth of the tear is.
private val TEETH = floatArrayOf(0.1f, 0.5f, 0.3f, 0.7f, 0.2f, 0.4f, 0.1f, 0.6f, 0.4f, 0.8f, 0.3f)
