package studio.apps.chat.timeline

import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import kotlin.math.ceil

private const val LINE_HEIGHT_SP = 16
private const val NONE = 0

internal fun TextLayoutResult.textBounds(): TextBounds {
    val last = lineCount.dec()
    if (last < NONE) return TextBounds(PixelSize(size.width, size.height), NONE, NONE)
    val right = ceil(getLineRight(last)).toInt()
    val height = (getLineBottom(last) - getLineTop(last)).toInt()
    return TextBounds(PixelSize(size.width, size.height), right, height)
}

/** Single-line labels use the shared line grid. RowLayouts uses actual measured heights for wrapped labels. */
internal fun BubbleSpec.measure(
    text: TextLayoutResult?,
    nameWidth: Int,
    metaWidth: Int,
    maxWidth: Int,
    density: Density,
): BubbleLayout {
    val lineHeight = with(density) { LINE_HEIGHT_SP.sp.roundToPx() }
    val name = PixelSize(nameWidth, if (nameWidth > NONE) lineHeight else NONE)
    val meta = PixelSize(metaWidth, lineHeight)
    return measure(text?.textBounds(), name, meta, maxWidth, density.density)
}
