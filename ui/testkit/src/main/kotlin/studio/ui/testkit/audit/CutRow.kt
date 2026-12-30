package studio.ui.testkit.audit

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.toSize
import kotlin.math.abs

/** The control as large as a finger finds it. [outer] is the slot of an embedded view, null in a window of its own. */
internal fun SemanticsNode.control(
    content: ContentSemantics,
    root: Rect,
    tree: List<SemanticsNode>,
    outer: TargetWindow?,
    density: Float,
): AuditNode {
    // Expanded touch bounds can extend outside this owner. Keep fully offscreen targets as failures.
    val touch = touchBoundsInRoot.intersect(root)
    val effective = outer?.relativeHit(touch, root) ?: if (touch.isEmpty) Rect.Zero else touch
    val seen = effective.dp(density)
    // What cuts a list in an embedded view is not known here, so there only what is seen counts.
    val whole = if (outer != null || A11yAudit.reachable(seen)) null else wholeRow(tree, root)?.dp(density)
    val cut = whole != null && A11yAudit.reachable(whole)
    return AuditNode("control$id", if (cut) whole else seen, content.copy(cutRow = cut), null, false)
}

/**
 * The whole of a row that nothing but the upper or lower edge of its own list cuts, if the list can scroll far enough
 * to show it whole. Covered, cut by anything else, at the end of the list or in doubt: null, and what is seen counts.
 * [tree] holds every node of the same root, unmerged, in the order it is drawn.
 */
private fun SemanticsNode.wholeRow(
    tree: List<SemanticsNode>,
    root: Rect,
): Rect? {
    val list =
        generateSequence(tree.firstOrNull { it.id == id }?.parent) { it.parent }
            .firstOrNull { SemanticsProperties.VerticalScrollAxisRange in it.config } ?: return null
    val edge = Rect(list.positionInRoot, list.size.toSize())
    val whole = uncut() ?: return null
    // The tree does not tell what the edge of the window cuts.
    val seen = boundsInRoot.intersect(root)
    val above = seen.isLike(whole.copy(top = edge.top))
    val onlyItsEdge = above != seen.isLike(whole.copy(bottom = edge.bottom))
    val hidden = whole.height - seen.height
    val shown = onlyItsEdge && whole.height <= edge.height && list.reaches(this, above, hidden)
    return whole.takeIf { shown && !tree.cover(list, seen) }
}

// The tree tells the size before any scaling. Scaled, it is neither what a finger meets nor what the list scrolls by.
private fun SemanticsNode.uncut(): Rect? {
    val span = Offset(size.width.toFloat(), size.height.toFloat())
    val drawn = layoutInfo.coordinates.localToRoot(span) - layoutInfo.coordinates.localToRoot(Offset.Zero)
    return if ((drawn - span).getDistance() < PIXEL) Rect(positionInRoot, size.toSize()) else null
}

private fun SemanticsNode.reaches(
    row: SemanticsNode,
    above: Boolean,
    hidden: Float,
): Boolean {
    if (SemanticsActions.ScrollBy !in config) return false
    val range = config.getOrNull(SemanticsProperties.VerticalScrollAxisRange) ?: return false
    // A reversed list counts from its lower edge.
    val room = if (above == range.reverseScrolling) range.maxValue() - range.value() else range.value()
    // A lazy list knows whether it goes on, not how far. It always goes on to the end of the item that its edge cuts.
    return if (SemanticsProperties.IndexForKey in config) room > NO_ROOM && holds(row) else room >= hidden
}

// A row drawn beyond its own item can end where no scrolling leads.
private fun SemanticsNode.holds(row: SemanticsNode): Boolean {
    val item = generateSequence(row.layoutInfo) { it.parentInfo }.first { it.parentInfo?.semanticsId == id }
    val outer = item.getModifierInfo().firstOrNull()?.coordinates ?: item.coordinates
    val top = outer.localToRoot(Offset.Zero).y
    return row.positionInRoot.y >= top - PIXEL && row.positionInRoot.y + row.size.height <= top + item.height + PIXEL
}

// A page that waits without light, like the one of the calls, covers nothing.
private fun List<SemanticsNode>.cover(
    list: SemanticsNode,
    seen: Rect,
): Boolean =
    dropWhile { it.id != list.id }.any { node ->
        node.fullyPlaced() && node.computeEffectiveAlpha() > DARK && !node.boundsInRoot.intersect(seen).isEmpty &&
            generateSequence(node) { it.parent }.none { it.id == list.id }
    }

private fun Rect.isLike(other: Rect): Boolean =
    abs(left - other.left) < PIXEL && abs(top - other.top) < PIXEL &&
        abs(right - other.right) < PIXEL && abs(bottom - other.bottom) < PIXEL

private const val NO_ROOM = 0f
private const val DARK = 0f
private const val PIXEL = 1f
