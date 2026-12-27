package studio.ui.testkit.audit

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.toSize

internal fun SemanticsNode.fullyPlaced(): Boolean = generateSequence(layoutInfo) { it.parentInfo }.all { it.isPlaced }

// Resolve both ends in this observation. A banner can move an already placed label
// without updating its cached window position. A scaled label also changes line length.
internal fun SemanticsNode.visibleLines(
    layout: TextLayoutResult,
    density: Float,
): List<Bounds> {
    val label = layoutInfo.coordinates
    val root = label.findRootCoordinates()
    val clip = boundsInRoot.intersect(Rect(Offset.Zero, root.size.toSize()))
    return (FIRST_LINE until layout.lineCount).mapNotNull { line ->
        val local = layout.localLine(line)
        if (local.isEmpty) return@mapNotNull null
        val first = root.localPositionOf(label, local.topLeft)
        val last = root.localPositionOf(label, local.bottomRight)
        val projected =
            Rect(
                minOf(first.x, last.x),
                minOf(first.y, last.y),
                maxOf(first.x, last.x),
                maxOf(first.y, last.y),
            )
        projected.intersect(clip).takeUnless { it.isEmpty }?.dp(density)
    }
}

// Keep the paragraph alignment correction in local pixels, before the transform.
private fun TextLayoutResult.localLine(line: Int): Rect {
    val spare = multiParagraph.width - size.width
    val ink = getLineRight(line) - getLineLeft(line)
    val gap = multiParagraph.width - ink
    val offset = if (gap > NO_SPACE) getLineLeft(line) / gap * spare else NO_SPACE
    return Rect(getLineLeft(line) - offset, getLineTop(line), getLineRight(line) - offset, getLineBottom(line))
}

private const val FIRST_LINE = 0
private const val NO_SPACE = 0f
