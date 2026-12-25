package studio.apps.chat.timeline

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import studio.apps.chat.live.messageTime
import studio.apps.chat.media.LocalMediaPalette
import studio.apps.chat.media.MediaTokens
import studio.apps.chat.media.mediaText
import studio.apps.chat.media.rememberPhotoTicks
import studio.apps.chat.media.rendererKey
import studio.engine.world.Item
import studio.kernel.StoryInstant
import studio.ui.kit.Studio

/** Whatever is not text wears its sender's colour. A single photo has its own stamp, all others end with this one. */
@Composable
internal fun MessageGraphics.attachmentBubble(
    item: Item.Bubble,
    selection: Selection,
    menu: String,
    modifier: Modifier,
    attachment: @Composable () -> Unit,
) {
    val key = item.seq.toLong()
    val outgoing = item.from == cast.player
    val time = item.messageTime
    val own = receipts?.takeIf { outgoing }
    val colors = Studio.colors
    val surface = if (outgoing) colors.bubbleOut else colors.bubbleIn
    val ink = if (outgoing) colors.onBubbleOut else colors.onBubbleIn
    CompositionLocalProvider(LocalMediaPalette provides LocalMediaPalette.current.copy(surface = surface, ink = ink)) {
        if (item.body.rendererKey() == "photo") {
            Box(modifier) { attachment() }
        } else {
            val whole = modifier.selectMessage(key, selection, menu).holdMessage(key, selection)
            Column(whole.clip(MediaTokens.rounded).background(surface), horizontalAlignment = Alignment.End) {
                attachment()
                if (time != null) stamp(key, time, own)
            }
        }
    }
}

@Composable
private fun stamp(
    key: Long,
    time: StoryInstant,
    own: BubbleReceipts?,
) {
    val layer = rememberPhotoTicks(own?.owner, key, own != null)
    Row(
        Modifier.padding(start = MediaTokens.inset, end = MediaTokens.inset, bottom = MediaTokens.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        mediaText(time.clock.format(), style = Studio.type.meta, color = Studio.colors.onSurfaceLow)
        if (own != null && layer != null) {
            receiptTicks(layer, own.style, true, Modifier.padding(start = MediaTokens.small))
        }
    }
}

/** A finger that rests on a control, the play button or a picture of an album, holds the message under it. */
private fun Modifier.holdMessage(
    key: Long,
    selection: Selection,
): Modifier =
    pointerInput(key, selection) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val released =
                withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                    do {
                        val finger = awaitPointerEvent().changes.firstOrNull { it.id == down.id && it.pressed }
                        val travel = finger?.let { (it.position - down.position).getDistance() }
                    } while (travel != null && travel <= viewConfiguration.touchSlop)
                }
            if (released != null) return@awaitEachGesture
            selection.longPress(key)
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                event.changes.forEach { it.consume() }
            } while (event.changes.any { it.pressed })
        }
    }
