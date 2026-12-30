package studio.ui.testkit.audit

import android.view.View
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.core.view.allViews

/**
 * What the phone's own reader finds here, in no order. Compose leaves out whatever lies wholly under something else that
 * is read, and the semantics tree does not tell. While no reader is switched on it answers for such a node with an empty
 * one instead of none, and that one has no class.
 */
public fun View.readAloud(): List<String> =
    allViews
        .filter { it is RootForTest }
        .flatMap { root ->
            (root as RootForTest)
                .semanticsOwner
                .getAllSemanticsNodes(mergingEnabled = true)
                .filter { root.accessibilityNodeProvider?.createAccessibilityNodeInfo(it.id)?.className != null }
        }.map { it.words() }
        .filter(String::isNotEmpty)
        .toList()

private fun SemanticsNode.words(): String =
    config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString()
        ?: config.getOrNull(SemanticsProperties.Text).orEmpty().joinToString { it.text }
