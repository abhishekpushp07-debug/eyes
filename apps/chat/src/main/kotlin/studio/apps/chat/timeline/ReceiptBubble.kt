package studio.apps.chat.timeline

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import studio.apps.chat.LocalChatSkin
import studio.apps.chat.live.Receipts

private const val CLEAR_TINT = 0f
private const val ORIGIN = 0
private const val GLYPH = 1

@Stable
internal class BubbleReceipts(
    val owner: Receipts,
    val style: TickStyle,
    val tint: (Long) -> Float = { CLEAR_TINT },
)

/** Reserve tick space in the cached input only for outgoing rows in a receipt-enabled skin. */
@Composable
internal fun receiptBubble(
    prepared: PreparedBubble<TextLayoutResult>,
    style: BubbleStyle,
    paths: BubblePaths<Path>,
    receipts: BubbleReceipts,
    modifier: Modifier = Modifier,
) {
    val tint = { receipts.tint(prepared.input.key) }
    val reserve = TickBounds.reserve(LocalDensity.current.density)
    val frame = prepared.layout
    val free = frame.size.width - frame.name.x - frame.meta.x - prepared.meta.size.width
    if (!LocalChatSkin.current.ticks || free < reserve.width) {
        conversationBubble(prepared, style, paths, modifier, tint)
        return
    }
    val layer = rememberBubbleLayer(receipts.owner, prepared.input.key)
    val origin = frame.name
    Layout(
        content = {
            conversationBubble(prepared, style, paths, tint = tint)
            if (layer != null) receiptTicks(layer, receipts.style, true)
        },
        modifier = modifier,
    ) { children, limits ->
        val loose = limits.copy(minWidth = ORIGIN, minHeight = ORIGIN)
        val bubble = children.first().measure(loose)
        val glyph = children.getOrNull(GLYPH)?.measure(loose)
        layout(limits.constrainWidth(bubble.width), limits.constrainHeight(bubble.height)) {
            bubble.place(ORIGIN, ORIGIN)
            if (glyph != null && frame.size.width <= limits.maxWidth && frame.size.height <= limits.maxHeight) {
                val left = bubble.width - origin.x - glyph.width
                val top = bubble.height - origin.y - glyph.height
                if (left >= origin.x && top >= origin.y) glyph.place(left, top)
            }
        }
    }
}

/** Allow the director and cached row to publish in either order. Dispose on scroll or thread change. */
@Composable
private fun rememberBubbleLayer(
    receipts: Receipts,
    sequence: Long,
): TickLayer? {
    var layer by remember(receipts, sequence) { mutableStateOf<TickLayer?>(null) }
    DisposableEffect(receipts, sequence) {
        val current = receipts.observe(sequence)
        layer = current
        onDispose { receipts.release(sequence, current) }
    }
    return layer
}
