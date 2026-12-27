package studio.apps.chat.media

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import studio.apps.chat.LocalChatSkin
import studio.apps.chat.PressBounds
import studio.apps.chat.list.Receipt
import studio.apps.chat.live.Receipts
import studio.apps.chat.rememberControlAction
import studio.apps.chat.timeline.TickBounds
import studio.apps.chat.timeline.TickLayer
import studio.apps.chat.timeline.TickStyle
import studio.apps.chat.timeline.receiptTicks
import studio.ui.kit.components.Icon

@Stable
internal data class PhotoActions(
    val open: (PhotoBounds) -> Unit,
    val select: () -> Unit,
    val ticks: TickLayer? = null,
    val description: String? = null,
    val current: () -> Boolean = { true },
)

@Stable
private class BubbleOrigin {
    var coordinates by mutableStateOf<LayoutCoordinates?>(null)
}

/** A failed image must leave the overlaid time and ticks readable. Grids and viewers have no stamp. */
internal val LocalPhotoTime = staticCompositionLocalOf<String?> { null }

internal const val STAMP_ALPHA = 0.68f

@Composable
internal fun photoBubbleView(
    bubble: PhotoBubble,
    reserved: DpSize,
    actions: PhotoActions,
    modifier: Modifier = Modifier,
    image: @Composable () -> Unit,
) {
    val origin = remember { BubbleOrigin() }
    val palette = LocalMediaPalette.current
    val tap = photoGestures(origin, actions)
    Column(modifier.clip(MediaTokens.rounded).background(palette.surface).then(tap)) {
        if (bubble.forwarded) {
            mediaText("Forwarded", Modifier.padding(MediaTokens.gap), MediaTokens.detail, palette.muted)
        }
        Box(
            Modifier.size(reserved).clip(MediaTokens.rounded).onPlaced { origin.coordinates = it },
        ) {
            Box(Modifier.fillMaxSize(), propagateMinConstraints = true) {
                CompositionLocalProvider(LocalPhotoTime provides bubble.time, content = image)
            }
            val stamp =
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(MediaTokens.small)
                    .background(Color.Black.copy(alpha = STAMP_ALPHA), MediaTokens.badge)
                    .padding(MediaTokens.small)
            photoStamp(bubble, actions.ticks, stamp)
        }
        bubble.caption?.takeUnless { it.isBlank() }?.let {
            mediaText(it, Modifier.padding(MediaTokens.gap))
        }
    }
}

@Composable
private fun photoGestures(
    origin: BubbleOrigin,
    actions: PhotoActions,
): Modifier {
    val press = remember(origin) { PressBounds(mutableStateOf(null)) }
    val open =
        rememberControlAction {
            val coordinates = origin.coordinates
            if (coordinates != null && coordinates.isAttached && actions.current()) {
                val rect = coordinates.boundsInWindow()
                actions.open(PhotoBounds(rect.left, rect.top, rect.width, rect.height))
                true
            } else {
                false
            }
        }
    val select =
        rememberControlAction {
            val active = actions.current()
            if (active) actions.select()
            active
        }
    // combinedClickable uses the latest callback even when DOWN belonged to another photo.
    DisposableEffect(press, actions.open, actions.select) {
        onDispose { press.interrupt() }
    }
    return Modifier
        .semantics {
            actions.description?.let { contentDescription = it }
            val issued = press.token
            onClick { press.active(issued) && open() }
            onLongClick { press.active(issued) && select() }
        }.then(press.modifier)
        .combinedClickable(
            hapticFeedbackEnabled = false, // Selection owns the tick, including for accessibility.
            onClick = { if (!press.accepts() || !press.active() || !open()) return@combinedClickable },
            onLongClick = { if (!press.accepts() || !press.active() || !select()) return@combinedClickable },
        )
}

// A photo may leave the viewport without its enclosing message being unplaced.
private fun PressBounds.active(issued: Any? = token): Boolean = issued != null && issued === token && visible()

/** Observe outgoing rows before registration and release only the layer owned by this node. */
@Composable
internal fun rememberPhotoTicks(
    receipts: Receipts?,
    sequence: Long,
    outgoing: Boolean,
): TickLayer? {
    if (!outgoing || receipts == null || !LocalChatSkin.current.ticks) return null
    var layer by remember(receipts, sequence) { mutableStateOf<TickLayer?>(null) }
    DisposableEffect(receipts, sequence) {
        val attached = receipts.observe(sequence)
        layer = attached
        onDispose { receipts.release(sequence, attached) }
    }
    return layer
}

@Composable
private fun photoStamp(
    bubble: PhotoBubble,
    layer: TickLayer?,
    modifier: Modifier,
) {
    val show = bubble.outgoing && LocalChatSkin.current.ticks
    // Only a stored fallback needs to recompose when the first live status appears.
    val stored = bubble.receipt?.takeIf { show && layer?.hasLiveStamp() != true }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        mediaText(bubble.time, style = MediaTokens.detail, color = Color.White)
        val gap = Modifier.padding(start = MediaTokens.small)
        if (stored != null) {
            val tint = if (stored == Receipt.READ) Color.Cyan else Color.White
            Icon(stored.icon, null, gap.size(TickBounds.WIDTH_DP.dp, TickBounds.HEIGHT_DP.dp), tint)
        } else if (show && layer != null) {
            receiptTicks(layer, TickStyle(Color.White, Color.Cyan), show, gap)
        }
    }
}

@Composable
private fun TickLayer.hasLiveStamp(): Boolean = remember(this) { derivedStateOf { hasReceipt } }.value
