package studio.surfaces.hearing

import androidx.compose.foundation.ScrollState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp

/** The sign of the listening bench, on paper: where it goes on the last words fade, and an arrow in his own ink points there. */
internal fun Modifier.paperGoesOn(
    scroll: ScrollState,
    ink: RecordInk,
): Modifier =
    drawWithCache {
        val edge = Size(size.width, FADE.dp.toPx())
        val corner = Offset(START, size.height - edge.height)
        val fade = Brush.verticalGradient(listOf(ink.paper.copy(alpha = START), ink.paper), corner.y, size.height)
        val arm = ARM.dp.toPx()
        val pen = PEN.dp.toPx()
        val tip = Offset(size.width * MIDDLE, size.height - pen)

        fun DrawScope.more() {
            drawRect(fade, corner, edge)
            for (way in listOf(-arm, arm)) drawLine(ink.own, tip, tip + Offset(way, -arm), pen)
        }
        onDrawWithContent {
            drawContent()
            if (scroll.canScrollForward) more()
            if (scroll.canScrollBackward) rotate(UPSIDE_DOWN) { more() }
        }
    }

private const val FADE = 16
private const val ARM = 6
private const val PEN = 2
private const val MIDDLE = 0.5f
private const val UPSIDE_DOWN = 180f
