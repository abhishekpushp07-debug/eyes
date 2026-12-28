package studio.apps.chat.media

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import studio.apps.chat.PressBounds
import studio.script.model.LexKeys

private const val SINGLE_MESSAGE = 1
private const val PREVIEW_LINES = 2

@Composable
internal fun forwardCardView(
    card: ForwardCard,
    threadVisible: Boolean,
    preview: () -> Sequence<String>,
    open: (ForwardTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    forwardPreview(card, { (card as? ForwardCard.Bundle)?.visible(threadVisible, preview) }, open, modifier)
}

@Composable
internal fun forwardPreview(
    card: ForwardCard,
    preview: () -> ForwardPreview?,
    open: (ForwardTarget) -> Unit,
    modifier: Modifier = Modifier,
    current: (ForwardTarget) -> Boolean = { true },
) {
    val visible = preview()
    key(card, visible?.target, open) {
        mountedForward(card, visible, open, modifier, current)
    }
}

@Composable
private fun mountedForward(
    card: ForwardCard,
    visible: ForwardPreview?,
    open: (ForwardTarget) -> Unit,
    modifier: Modifier,
    current: (ForwardTarget) -> Boolean,
) {
    val palette = LocalMediaPalette.current
    val words = LocalMediaWords.current
    val target = visible?.target
    val action =
        if (target == null) {
            Modifier
        } else {
            val press = remember { PressBounds(mutableStateOf(null)) }
            Modifier.mediaAction(current = { current(target) }, press = press) { open(target) }
        }
    Column(
        modifier
            .fillMaxWidth()
            .background(palette.surface, MediaTokens.rounded)
            .then(action)
            .padding(MediaTokens.inset),
    ) {
        mediaText(words.text(LexKeys.MEDIA_FORWARD_LABEL), style = MediaTokens.detail, color = palette.accent)
        when (card) {
            is ForwardCard.Bundle -> {
                mediaText(card.sourceName, style = MediaTokens.title)
                val key = if (card.count == SINGLE_MESSAGE) LexKeys.MEDIA_ONE_MESSAGE else LexKeys.MEDIA_MESSAGES
                val count = words.text(key, "count" to card.count.toString())
                mediaText(count, style = MediaTokens.detail, color = palette.muted)
                if (!visible?.lines.isNullOrEmpty()) {
                    mediaText(
                        visible.lines.joinToString("\n"),
                        style = MediaTokens.detail,
                        maxLines = PREVIEW_LINES,
                    )
                }
            }

            is ForwardCard.Items -> {
                card.titles.forEach { mediaText(it) }
            }
        }
    }
}
