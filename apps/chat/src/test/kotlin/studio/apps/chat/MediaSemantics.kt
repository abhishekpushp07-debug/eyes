package studio.apps.chat

import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull

private const val ROOT_INDEX = 0

internal fun ComposeView.mediaNodes(merged: Boolean = false): List<SemanticsNode> {
    val root = getChildAt(ROOT_INDEX) as RootForTest
    root.measureAndLayoutForTest()
    return root.semanticsOwner.getAllSemanticsNodes(merged)
}

internal fun ComposeView.mediaLabels(merged: Boolean = false): List<String> =
    mediaNodes(merged).flatMap { node ->
        val text =
            node.config
                .getOrNull(SemanticsProperties.Text)
                .orEmpty()
                .map { it.text }
        text + node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
    }
