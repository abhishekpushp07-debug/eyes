package studio.apps.files.find

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import studio.ui.kit.Studio
import kotlin.math.abs

/**
 * The whole paper at one glance: a mark for every place, so the reader sees where in the book a name stands and where it stops.
 * A touch goes to the nearest place. For a screen reader the two arrows do the same.
 */
@Composable
internal fun findRail(
    view: FindView?,
    lines: Int,
    go: (Int) -> Unit,
) {
    if (view == null) return
    val line = Studio.colors.outline
    val mark = Studio.colors.accent
    val thin = Studio.dimens.outline
    val high = Studio.dimens.space2
    Spacer(
        Modifier
            .fillMaxHeight()
            .width(Studio.dimens.space24)
            .background(Studio.colors.surface0)
            .clearAndSetSemantics {}
            .pointerInput(view, lines) {
                detectTapGestures { touch -> view.nearest(touch.y / size.height, lines)?.let(go) }
            }.drawBehind {
                val middle = size.width / HALF
                drawLine(line, Offset(middle, NONE), Offset(middle, size.height), thin.toPx())
                for ((index, place) in view.found.places.withIndex()) {
                    val wide = if (index == view.at) size.width else middle
                    val top = size.height * share(place.line, lines)
                    drawRect(mark, Offset(middle - wide / HALF, top), Size(wide, high.toPx()))
                }
            },
    )
}

/** Where a line stands between the top of the paper and its end. */
internal fun share(
    line: Int,
    lines: Int,
): Float = (line - HALF_LINE) / lines.coerceAtLeast(ONE_LINE)

internal fun FindView.nearest(
    share: Float,
    lines: Int,
): Int? = found.places.indices.minByOrNull { abs(share(found.places[it].line, lines) - share) }

private const val HALF = 2f
private const val NONE = 0f
private const val HALF_LINE = .5f
private const val ONE_LINE = 1
