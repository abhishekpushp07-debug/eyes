package studio.apps.chat.timeline

import androidx.compose.runtime.Composable
import studio.ui.kit.components.Pill
import studio.ui.kit.icons.Icons

/** Keep the registry's optional leading icon and the kit's ordinary text fallback. */
@Composable
internal fun systemPill(content: PillContent) {
    if (content.text.isBlank()) return
    val leading =
        when (content.glyph) {
            "phone" -> Icons.Phone
            "clock" -> Icons.Clock
            else -> null
        }
    Pill(content.text, leading)
}
