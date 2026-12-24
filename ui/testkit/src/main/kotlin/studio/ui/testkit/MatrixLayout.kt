package studio.ui.testkit

import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import studio.ui.kit.tokens.Dimens
import kotlin.math.roundToInt

/** Inspect real measured nodes in the same frame that is sent to the snapshot comparator. */
internal fun ComposeView.checkMatrixLayout() {
    val root = (getChildAt(FIRST) as ViewRootForTest).semanticsOwner.unmergedRootSemanticsNode
    val minimum = (Dimens.minTouchTarget.value * resources.displayMetrics.density).roundToInt()
    root.checkLayout(minimum)
}

private fun SemanticsNode.checkLayout(minimum: Int) {
    if (SemanticsActions.OnClick in config) {
        val bounds = boundsInRoot
        check(bounds.width >= minimum && bounds.height >= minimum) {
            "Click target at $bounds needs at least $minimum px in each direction"
        }
    }
    val readText = config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action
    if (readText != null) {
        val layouts = mutableListOf<TextLayoutResult>()
        if (readText(layouts)) {
            layouts.forEach(::checkTextLayout)
        }
    }
    for (child in children) child.checkLayout(minimum)
}

internal fun checkTextLayout(layout: TextLayoutResult) {
    check(!layout.hasVisualOverflow) {
        val text = layout.multiParagraph
        "Text overflow for ${layout.layoutInput.text.length} characters in ${layout.size}, " +
            "paragraph ${text.width} x ${text.height}, lines ${text.lineCount}, " +
            "truncated ${text.didExceedMaxLines}"
    }
}

private const val FIRST = 0
