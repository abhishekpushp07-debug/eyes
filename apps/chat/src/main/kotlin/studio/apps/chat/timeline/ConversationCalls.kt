package studio.apps.chat.timeline

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import studio.apps.chat.LocalChatSkin
import studio.engine.world.Item
import studio.kernel.ThreadId
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Pill
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.phone.notify.callLabel

private const val DIALING = "call.dialing"
private const val ENDED = "call.ended"
private const val MISSED = "call.missed"
private const val ONE_PIXEL = 1

/** Adjacent call events may share a row only after both have been revealed to the same conversation. */
internal fun Item?.endsCall(
    previous: Item?,
    thread: ThreadId,
): Boolean {
    if (this !is Item.Pill || previous !is Item.Pill) return false
    if (event.kind != ENDED || previous.event.kind != DIALING) return false
    val caller = event.fields["who"]?.trim()?.takeIf { it.isNotEmpty() } ?: return false
    return caller == previous.event.fields["who"]?.trim() && callLabel(thread) != null
}

/** The height of a row whose words stand in the row above. A list takes a row without any for one that has scrolled away. */
@Composable
internal fun hair(): Dp = with(LocalDensity.current) { ONE_PIXEL.toDp() }

/** The space under a row. The hair of a call that has ended is taken from it, so nothing moves by a pixel. */
@Composable
internal fun MessageRow.gap(thread: ThreadId): Dp {
    val gap = if (last) Studio.dimens.space8 + Studio.dimens.space2 else Studio.dimens.space2
    return if (next.endsCall(item, thread)) gap - hair() else gap
}

internal fun Item.replacedByCall(
    next: Item?,
    thread: ThreadId,
): Item = if (next.endsCall(this, thread)) checkNotNull(next) else this

/** Somebody wanted to reach the player: as large as a message and on the same side. */
@Composable
private fun missedCall(label: String) {
    val space = Studio.dimens
    val shape = RoundedCornerShape(LocalChatSkin.current.radiusDp.dp)
    Row(
        Modifier.background(Studio.colors.bubbleIn, shape).padding(space.space12, space.space8),
        horizontalArrangement = Arrangement.spacedBy(space.space8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Phone, null, Modifier.size(space.space24), Studio.colors.danger)
        Text(label, style = Studio.type.body, color = Studio.colors.onBubbleIn)
    }
}

@Composable
internal fun conversationCall(
    item: Item.Pill,
    label: String,
) {
    if (item.event.kind == MISSED) return missedCall(label)
    Pill(label, Icons.Phone)
    if (item.event.kind != ENDED) return
    val note = item.event.fields["note"]?.takeIf { it.isNotBlank() } ?: return
    val ink = Studio.colors
    val type = Studio.type
    val body = type.bodySmall.copy(color = ink.onSurfaceMedium)
    val palette = NarrationInk(type.narration.copy(color = ink.onSurfaceHigh), body, ink.surface1, ink.outline)
    storyNarration(NarrationProgress(listOf(note), false, true), palette, "") {}
}
