package studio.apps.chat.timeline

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.util.lerp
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
    val measure = Modifier.onSizeChanged { swap.measuredSlot(it.height) }
    typingRows(presence, style, swap.still, measure) { speaker ->
        Modifier.onSizeChanged {
            val state = playback.session.state.value
            if (playback.owns(state)) swap.measured(speaker, PixelSize(it.width, it.height), state)
        }
    }
}

/** Grow the whole list slot with the replacement. The bubble itself keeps its final text layout. */
@Composable
internal fun Modifier.growFromDots(
    swap: TypingSwap?,
    row: Long,
    gap: Dp,
    joined: Dp?,
): Modifier {
    if (swap == null || swap.still) return this
    val exit = remember(swap, row) { swap.replacementFor(row) } ?: return this
    val active = remember(swap, exit) { derivedStateOf { swap.exit === exit } }
    val crop =
        drawWithContent {
            if (active.value) clipRect { this@drawWithContent.drawContent() } else drawContent()
        }
    return crop.layout { measurable, constraints ->
        val child = measurable.measure(constraints)
        val progress = if (active.value) exit.elapsed() / REPLACE_MS else COMPLETE
        // The previous sender's last bubble loses its outer gap when this one joins the run.
        val start = exit.slotHeight + (joined?.roundToPx() ?: ORIGIN)
        val height = constraints.constrainHeight(lerp(start, child.height, progress))
        val bottom = lerp(gap.roundToPx(), ORIGIN, progress)
        layout(child.width, height) { child.place(ORIGIN, height - child.height + bottom) }
    }
}

private const val ORIGIN = 0
private const val COMPLETE = 1f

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
