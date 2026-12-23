package studio.apps.chat.timeline

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.clearAndSetSemantics
import studio.apps.chat.LocalChatSkin
import studio.apps.chat.live.ChatPlayback

/** Place in the newest typing slot. A departing bubble never leaves a second TalkBack node. */
@Composable
internal fun typingSlot(
    playback: ChatPlayback,
    swap: TypingSwap,
    style: TypingStyle,
) {
    if (!LocalChatSkin.current.typing) return
    val presence = swap.presence
    val frame = presence.frame.value
    if (!frame.active) {
        val previous = swap.exit ?: return
        if (previous.row == null) fadingDots(previous, style, Modifier, previous::elapsed)
        return
    }
    Column {
        for (speaker in frame.speakers) {
            key(speaker.id) {
                val row = remember(presence, speaker, style) { style.copy(description = presence.description(speaker)) }
                val measure =
                    Modifier.onSizeChanged {
                        val state = playback.session.state.value
                        if (playback.owns(state)) swap.measured(speaker, PixelSize(it.width, it.height), state)
                    }
                typingRow(speaker.name.takeIf { presence.group }, row, measure, still = swap.still)
            }
        }
    }
}

/** Keep the original list key and layout. Only the matching row draws the dots above its bubble. */
@Composable
internal fun typingArrival(
    swap: TypingSwap,
    row: Long,
    style: TypingStyle,
    content: @Composable (Modifier) -> Unit,
) {
    val previous = remember(swap, row) { derivedStateOf { swap.exit?.takeIf { it.row == row } } }.value
    typingLayers(previous, style, { previous?.elapsed() ?: REPLACE_MS.toLong() }, content)
}

@Composable
internal fun typingLayers(
    previous: DotExit?,
    style: TypingStyle,
    elapsed: () -> Long,
    content: @Composable (Modifier) -> Unit,
) {
    if (previous == null) {
        content(Modifier)
        return
    }
    Box(contentAlignment = Alignment.BottomStart) {
        content(Modifier.replaceTyping(previous.size, elapsed))
        val bounds = Modifier.matchParentSize().wrapContentSize(Alignment.BottomStart, unbounded = true)
        fadingDots(previous, style, bounds, elapsed)
    }
}

@Composable
internal fun fadingDots(
    previous: DotExit,
    style: TypingStyle,
    modifier: Modifier,
    elapsed: () -> Long,
) {
    val exit = modifier.clearAndSetSemantics {}.dismissTyping(previous.row != null, elapsed)
    typingRow(previous.name, style, exit, still = true)
}
