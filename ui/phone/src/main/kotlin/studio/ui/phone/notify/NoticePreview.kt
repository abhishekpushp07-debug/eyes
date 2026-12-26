package studio.ui.phone.notify

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import studio.kernel.Graphemes

private const val NO_ROOM = 0
private const val NO_CACHE = 0
private const val FIRST_LINE = 0
private const val LEFT_EDGE = 0f

/** The weighted column has already made room for the icon and count. */
@Composable
internal fun noticePreview(
    text: String,
    style: TextStyle,
    maxLines: Int = Previews.MAX_LINES,
) {
    val measurer = rememberTextMeasurer(cacheSize = NO_CACHE)
    BoxWithConstraints {
        val bounds = Constraints(maxWidth = constraints.maxWidth, maxHeight = constraints.maxHeight)
        val excerpt =
            remember(text, style, bounds, maxLines, measurer) { measurer.fitPreview(text, style, bounds, maxLines) }
        // Use the same paragraph layout for drawing and accessibility as the measurer.
        if (excerpt != null) BasicText(AnnotatedString(excerpt), style = style, maxLines = maxLines)
    }
}

private fun TextMeasurer.fitPreview(
    text: String,
    style: TextStyle,
    bounds: Constraints,
    maxLines: Int,
): String? {
    if (bounds.maxWidth == NO_ROOM || bounds.maxHeight == NO_ROOM) return null
    val full =
        measure(
            text,
            style,
            overflow = TextOverflow.Ellipsis,
            maxLines = maxLines,
            constraints = bounds,
        )
    if (full.fitsPreview()) return text

    // Use the laid-out line to locate the cut, then remeasure because the shorter text can wrap differently.
    val end = full.getLineEnd(full.lineCount.dec(), visibleEnd = true)
    var capacity = Graphemes.count(text.take(end)).inc()
    while (capacity > NO_ROOM) {
        val excerpt = Previews.fit(text, capacity)
        if (excerpt != text) {
            val measured = measure(excerpt, style, maxLines = maxLines, constraints = bounds)
            if (measured.fitsPreview()) return excerpt
        }
        capacity--
    }
    return null
}

private fun TextLayoutResult.fitsPreview(): Boolean =
    !hasVisualOverflow &&
        (FIRST_LINE until lineCount).all { line ->
            !isLineEllipsized(line) && getLineLeft(line) >= LEFT_EDGE && getLineRight(line) <= size.width
        }
