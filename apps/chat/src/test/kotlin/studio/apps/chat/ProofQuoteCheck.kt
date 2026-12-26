package studio.apps.chat

import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private const val LATEST = 0
private const val TRANSPARENT = 0f
private const val SINGLE_LINE = 1
private const val ROUNDING_PX = 1f

internal fun ComposeView.checkPickerQuote(
    words: String,
    label: String,
    speech: String,
) {
    // The reverse list can initially stop one message before the anchor on compact screens.
    val list = chatNodes().single { SemanticsActions.ScrollToIndex in it.config }
    assertTrue(assertNotNull(list.config[SemanticsActions.ScrollToIndex].action)(LATEST))
    layoutChat()
    val target =
        chatNodes().single {
            !it.boundsInRoot.isEmpty && SemanticsActions.CustomActions in it.config && it.containsQuote(words)
        }
    assertTrue(target.config[SemanticsActions.CustomActions].single { it.label == label }.action())
    layoutChat()
    layoutChat()
    val collapsed = pickerQuote(words, speech, expanded = false)
    val expand = assertNotNull(collapsed.config[SemanticsActions.Expand].action)
    TimelineFinger(this, collapsed.boundsInRoot.center).lift()
    layoutChat()
    val expanded = pickerQuote(words, speech, expanded = true)
    assertEquals(collapsed.id, expanded.id)
    assertTrue(!expand())
    TimelineFinger(this, expanded.boundsInRoot.center).lift()
    layoutChat()
    assertEquals(collapsed.id, pickerQuote(words, speech, expanded = false).id)
}

private fun SemanticsNode.containsQuote(words: String): Boolean =
    config.getOrNull(SemanticsProperties.Text).orEmpty().any { words in it.text } ||
        config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().any { words in it } ||
        children.any { it.containsQuote(words) }

private fun SemanticsNode.within(owner: SemanticsNode): Boolean =
    generateSequence(this) { it.parent }.any { it.id == owner.id }

private fun ComposeView.pickerQuote(
    words: String,
    speech: String,
    expanded: Boolean,
): SemanticsNode {
    val nodes = mediaNodes().filter { !it.boundsInRoot.isEmpty && it.computeEffectiveAlpha() > TRANSPARENT }
    val pane = nodes.last { SemanticsProperties.PaneTitle in it.config }
    val action = if (expanded) SemanticsActions.Collapse else SemanticsActions.Expand
    val quote =
        nodes.single { node ->
            action in node.config && node.within(pane) && node.chatLabel() == speech
        }
    nodes.checkQuoteLayout(quote, words, expanded)
    return quote
}

internal fun ComposeView.tapSentQuote(
    words: String,
    speech: String,
) {
    val nodes = mediaNodes().filter { !it.boundsInRoot.isEmpty && it.computeEffectiveAlpha() > TRANSPARENT }
    val quote = nodes.single { it.chatLabel() == speech && SemanticsActions.OnClick in it.config }
    assertTrue(SemanticsActions.Expand !in quote.config && SemanticsActions.Collapse !in quote.config)
    nodes.checkQuoteLayout(quote, words, expanded = false)
    TimelineFinger(this, quote.boundsInRoot.center).lift()
}

private fun List<SemanticsNode>.checkQuoteLayout(
    quote: SemanticsNode,
    words: String,
    expanded: Boolean,
) {
    val layouts = mutableListOf<TextLayoutResult>()
    for (node in filter { it.within(quote) }) {
        val read = node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action ?: continue
        assertTrue(read(layouts))
    }
    layouts.forEach { it.checkQuoteLines() }
    if (expanded) {
        val full = layouts.single { it.layoutInput.text.text == words }
        assertEquals(words.length, full.getLineEnd(full.lineCount.dec()))
    } else {
        val preview =
            layouts.single {
                it.layoutInput.text.text
                    .isExcerptOf(words)
            }
        assertEquals(SINGLE_LINE, preview.lineCount)
    }
}

private fun String.isExcerptOf(words: String): Boolean {
    val prefix = removeSuffix("…")
    return prefix.isNotBlank() && prefix != this && this != words && words.startsWith(prefix)
}

private fun TextLayoutResult.checkQuoteLines() {
    assertTrue(!didOverflowHeight)
    repeat(lineCount) {
        assertTrue(!isLineEllipsized(it))
        assertTrue(getLineRight(it) - getLineLeft(it) <= size.width + ROUNDING_PX)
    }
}
