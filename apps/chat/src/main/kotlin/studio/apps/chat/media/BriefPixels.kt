package studio.apps.chat.media

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.round

private const val BRIEF_LINES = 7

/** Optional development shot metrics. No text, reference or layout result leaves the canvas. */
internal val LocalBriefCanvas = staticCompositionLocalOf<((IntRect, List<IntRange>, Boolean) -> Unit)?> { null }

/** Draw developer guidance without creating a text, selection or accessibility node. */
@Composable
internal fun briefPixels(
    brief: String,
    color: Color,
    modifier: Modifier,
) {
    val measure = rememberTextMeasurer()
    val textStyle = MediaTokens.detail.copy(color = color)
    val height = with(LocalDensity.current) { (textStyle.lineHeight * BRIEF_LINES).toDp() }
    val report = LocalBriefCanvas.current
    val panel = modifier.fillMaxWidth().height(height)
    val canvas =
        if (report == null) {
            panel
        } else {
            panel.onGloballyPositioned { coordinates ->
                val bounds = IntRect(coordinates.positionInRoot().round(), coordinates.size)
                // drawText(size = size) fixes both dimensions to the placed canvas.
                val layout =
                    measure.measure(
                        text = brief,
                        style = textStyle,
                        maxLines = BRIEF_LINES,
                        overflow = TextOverflow.Ellipsis,
                        constraints = Constraints.fixed(bounds.width, bounds.height),
                    )
                val visible = List(layout.lineCount) { layout.getLineStart(it) until layout.getLineEnd(it, true) }
                report(bounds, visible, layout.isLineEllipsized(visible.lastIndex))
            }
        }
    Canvas(canvas) {
        drawText(
            textMeasurer = measure,
            text = brief,
            style = textStyle,
            maxLines = BRIEF_LINES,
            overflow = TextOverflow.Ellipsis,
            size = size,
        )
    }
}
