package studio.ui.testkit

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult

/** The two questions the real matrix asks of every page: is each target large enough, does all text fit. */
internal fun SemanticsNode.checkLayout(minimum: Int) {
    if (SemanticsActions.OnClick in config) {
        val bounds = boundsInRoot
        check(bounds.width >= minimum && bounds.height >= minimum) { "Click target at $bounds needs at least $minimum px in each direction" }
    }
    val layouts = mutableListOf<TextLayoutResult>()
    if (config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts) == true) layouts.forEach(::checkTextLayout)
    children.forEach { it.checkLayout(minimum) }
}

/** The desktop gives a paragraph the width it was offered, not the one it took: so its lines are asked, not hasVisualOverflow. */
internal fun checkTextLayout(layout: TextLayoutResult) {
    val text = layout.multiParagraph
    val wide = (0 until text.lineCount).maxOfOrNull(text::getLineWidth) ?: 0f
    check(!text.didExceedMaxLines && wide <= layout.size.width + 1 && text.height <= layout.size.height + 1) {
        "Text overflow for ${layout.layoutInput.text.length} characters in ${layout.size}, lines $wide x ${text.height}, truncated ${text.didExceedMaxLines}"
    }
}
