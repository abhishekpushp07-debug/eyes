package studio.apps.social

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull

/** What a screen reader finds, in its order. A row that a list has ready but not placed has no size: nobody hears it. */
internal fun SocialHost.said(): List<String> =
    nodes()
        .filterNot {
            it.boundsInRoot.isEmpty
        }.flatMap(SemanticsNode::said)

internal fun SocialHost.press(label: String) {
    val press =
        checkNotNull(node(label).config.getOrNull(SemanticsActions.OnClick)?.action) { "'$label' does not answer" }
    check(press())
}

internal fun SocialHost.node(label: String): SemanticsNode = nodes().first { label in it.said() }

/** Every word that stands in any node, also inside of others. */
internal fun SocialHost.tree(): List<String> = nodes(merged = false).flatMap(SemanticsNode::said)

/** Where the nodes with this label stand on the screen. */
internal fun SocialHost.places(label: String): List<Rect> =
    nodes().filter { label in it.said() }.map { it.boundsInRoot }

private fun SemanticsNode.said(): List<String> {
    val described = config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
    return described.ifEmpty { config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } }
}
