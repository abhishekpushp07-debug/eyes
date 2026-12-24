package studio.apps.chat.timeline

import androidx.compose.runtime.Composable
import studio.engine.world.Item
import studio.kernel.ThreadId
import studio.ui.kit.Studio
import studio.ui.kit.components.Pill
import studio.ui.kit.icons.Icons
import studio.ui.phone.notify.callLabel

private const val DIALING = "call.dialing"
private const val ENDED = "call.ended"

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

internal fun Item.replacedByCall(
    next: Item?,
    thread: ThreadId,
): Item = if (next.endsCall(this, thread)) checkNotNull(next) else this

@Composable
internal fun conversationCall(
    item: Item.Pill,
    label: String,
) {
    Pill(label, Icons.Phone)
    if (item.event.kind != ENDED) return
    val note = item.event.fields["note"]?.takeIf { it.isNotBlank() } ?: return
    val ink = Studio.colors
    val type = Studio.type
    val body = type.bodySmall.copy(color = ink.onSurfaceMedium)
    val palette = NarrationInk(type.narration.copy(color = ink.onSurfaceHigh), body, ink.surface1, ink.outline)
    storyNarration(NarrationProgress(listOf(note), false, true), palette, "") {}
}
