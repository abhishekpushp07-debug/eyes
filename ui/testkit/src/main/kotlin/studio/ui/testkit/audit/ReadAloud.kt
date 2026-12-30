package studio.ui.testkit.audit

import android.graphics.Rect
import android.view.View
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.core.view.allViews

/**
 * What the phone's own reader finds here, in no order. Whatever lies wholly under something else that is read gets no
 * place on the screen from Compose, and the semantics tree does not tell.
 */
public fun View.readAloud(): List<String> =
    allViews
        .filter { it is RootForTest }
        .flatMap { root ->
            (root as RootForTest)
                .semanticsOwner
                .getAllSemanticsNodes(mergingEnabled = true)
                .filter { root.hasPlace(it) }
        }.map { it.words() }
        .filter(String::isNotEmpty)
        .toList()

private fun View.hasPlace(node: SemanticsNode): Boolean {
    val info = accessibilityNodeProvider?.createAccessibilityNodeInfo(node.id) ?: return false
    return !Rect().also(info::getBoundsInScreen).isEmpty
}

private fun SemanticsNode.words(): String =
    config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString()
        ?: config.getOrNull(SemanticsProperties.Text).orEmpty().joinToString { it.text }
