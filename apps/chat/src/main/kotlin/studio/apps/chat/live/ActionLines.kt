package studio.apps.chat.live

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.text.style.TextAlign
import studio.apps.chat.timeline.storyAction
import studio.kernel.Lexicon
import studio.script.model.LexKeys
import studio.ui.kit.Studio
import studio.ui.kit.icons.Icons

private const val NONE = 0

internal enum class ActionKind { OPENED, FORWARDED, CALLED, VISITED }

@Immutable
internal data class ActionLine(
    val text: String,
    val glyph: ActionKind?,
    val compact: Boolean,
)

/** Counts and icons come only from the binding. Never infer an action by parsing prose. */
internal fun actionLine(
    text: String,
    kind: String?,
    count: Int?,
    words: Lexicon,
): ActionLine {
    val glyph = ActionKind.entries.firstOrNull { it.name == kind }
    if (glyph == ActionKind.FORWARDED && count != null && count > NONE) {
        val label = words.text(LexKeys.LIVE_FORWARDED, "count" to count.toString())
        return ActionLine(label, glyph, true)
    }
    return ActionLine(text, glyph, false)
}

/** The engine has already applied TitleManifest.showActions. */
@Composable
internal fun boundAction(
    text: String,
    kind: String?,
    count: Int?,
    words: Lexicon,
) {
    val line = actionLine(text, kind, count, words)
    val palette = Studio.colors
    val label = Studio.type.bodySmall.copy(color = palette.onSurfaceMedium)
    if (!line.compact && line.glyph == null) {
        storyAction(line.text, label)
        return
    }
    val size = Studio.dimens
    val tone =
        if (line.compact) {
            Modifier.background(palette.surface1, RoundedCornerShape(size.space12)).padding(size.space8)
        } else {
            Modifier
        }
    Row(Modifier.fillMaxWidth().padding(size.space12), horizontalArrangement = Arrangement.End) {
        Row(
            tone,
            horizontalArrangement = Arrangement.spacedBy(size.space8),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            line.glyph?.let { glyph ->
                val mark =
                    when (glyph) {
                        ActionKind.OPENED -> Icons.Folder
                        ActionKind.FORWARDED -> Icons.Send
                        ActionKind.CALLED -> Icons.Phone
                        ActionKind.VISITED -> Icons.Pin
                    }
                Image(mark, null, Modifier.size(size.space16), colorFilter = ColorFilter.tint(label.color))
            }
            BasicText(line.text, style = label.copy(textAlign = TextAlign.End))
        }
    }
}
