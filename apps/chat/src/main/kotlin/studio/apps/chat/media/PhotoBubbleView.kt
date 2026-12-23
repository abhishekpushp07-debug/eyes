package studio.apps.chat.media

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.DpSize
import studio.apps.chat.LocalChatSkin
import studio.apps.chat.timeline.TickLayer
import studio.apps.chat.timeline.TickStyle
import studio.apps.chat.timeline.receiptTicks

internal data class PhotoActions(
    val open: (PhotoBounds) -> Unit,
    val select: () -> Unit,
    val ticks: TickLayer? = null,
    val description: String? = null,
)

private class BubbleOrigin {
    var bounds: PhotoBounds? = null
}

private const val STAMP_ALPHA = 0.58f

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
    val tap =
        Modifier
            .semantics {
                actions.description?.let { contentDescription = it }
            }.combinedClickable(
                onClick = { origin.bounds?.let(actions.open) },
                onLongClick = actions.select,
            )
    Column(modifier.clip(MediaTokens.rounded).background(palette.surface).then(tap)) {
        if (bubble.forwarded) {
            mediaText("Forwarded", Modifier.padding(MediaTokens.gap), MediaTokens.detail, palette.muted)
        }
        Box(
            Modifier.size(reserved).clip(MediaTokens.rounded).onGloballyPositioned {
                val rect = it.boundsInWindow()
                origin.bounds = PhotoBounds(rect.left, rect.top, rect.width, rect.height)
            },
        ) {
            Box(Modifier.fillMaxSize(), propagateMinConstraints = true) { image() }
            val shade = Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = STAMP_ALPHA)))
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .fillMaxWidth()
                    .background(shade)
                    .padding(MediaTokens.gap),
            ) {
                photoStamp(bubble, actions.ticks, Modifier.align(Alignment.BottomEnd))
            }
        }
        bubble.caption?.takeUnless { it.isBlank() }?.let {
            mediaText(it, Modifier.padding(MediaTokens.gap))
        }
    }
}

@Composable
private fun photoStamp(
    bubble: PhotoBubble,
    layer: TickLayer?,
    modifier: Modifier,
) {
    val show = bubble.outgoing && LocalChatSkin.current.ticks
    val stamp = if (show && layer == null) bubble.stamp else bubble.time
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        mediaText(stamp, style = MediaTokens.detail, color = Color.White)
        if (show && layer != null) {
            val style = TickStyle(Color.White, Color.Cyan)
            receiptTicks(layer, style, show, Modifier.padding(start = MediaTokens.small))
        }
    }
}
