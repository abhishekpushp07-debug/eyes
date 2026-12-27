package studio.ui.testkit.audit

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.toSize

/** The clip is geometry in this Compose root. It does not establish paint or touch dispatch. */
internal fun SemanticsNode.reportTarget(
    audit: JourneyAudit,
    root: Int,
    observation: Int,
    bounds: Rect,
    density: Float,
) {
    val ancestors = generateSequence(parent) { it.parent }
    val viewport = ancestors.firstOrNull { SemanticsProperties.VerticalScrollAxisRange in it.config }?.boundsInRoot
    val layout = Rect(positionInRoot, size.toSize())
    val focused = config.getOrNull(SemanticsProperties.Focused) == true
    audit.reportTarget(
        "target=control$id layout.dp=${layout.coordinates(density)} " +
            "visible.dp=${boundsInRoot.coordinates(density)} touch.dp=${touchBoundsInRoot.coordinates(density)} " +
            "viewport.dp=${viewport?.coordinates(density) ?: "none"} focused=$focused " +
            "placed=${layoutInfo.isPlaced} observation=$observation",
    )

    val placed = generateSequence(layoutInfo) { it.parentInfo }.all { it.isPlaced }
    val visible = boundsInRoot.intersect(bounds)
    val clipped = if (viewport == null) visible else visible.intersect(viewport)
    val clip = if (clipped.isEmpty) Rect.Zero else clipped
    val tap = SemanticsActions.OnClick in config
    val hold = SemanticsActions.OnLongClick in config
    val custom = config.getOrNull(SemanticsActions.CustomActions).orEmpty().size
    val action = ancestors.firstOrNull { it.hasAction() }?.id ?: NO_PARENT
    audit.reportTargetContext(
        "targetContext=control$id root=$root observation=$observation placed=$placed " +
            "root.dp=${bounds.coordinates(density)} clip.dp=${clip.coordinates(density)} " +
            "tap=$tap hold=$hold custom=$custom parent=$action",
    )
}

private fun SemanticsNode.hasAction(): Boolean =
    SemanticsActions.OnClick in config || SemanticsActions.OnLongClick in config ||
        config.getOrNull(SemanticsActions.CustomActions).orEmpty().isNotEmpty() ||
        SemanticsActions.SetText in config || SemanticsActions.SetProgress in config

private const val NO_PARENT = -1
