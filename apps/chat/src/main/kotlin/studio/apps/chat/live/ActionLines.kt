package studio.apps.chat.live

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import studio.apps.chat.timeline.PillStyle
import studio.kernel.Lexicon
import studio.script.model.LexKeys

private const val AIR = 12
private const val INSET = 8
private const val RADIUS = 14
private const val NONE = 0

internal enum class ActionKind { OPENED, FORWARDED, CALLED, VISITED }

internal data class BoundAction(
    val kind: ActionKind,
    val glyph: String?,
    val forwardedCount: Int? = null,
)

internal data class ActionLine(
    val text: String,
    val glyph: String?,
    val compact: Boolean,
)

/** Counts and icons come only from the binding. Never infer an action by parsing prose. */
internal fun actionLine(
    text: String,
    bound: BoundAction?,
    enabled: Boolean,
    words: Lexicon,
): ActionLine? {
    if (!enabled) return null
    val count = bound?.forwardedCount ?: NONE
    if (bound?.kind == ActionKind.FORWARDED && count > NONE) {
        val label = words.text(LexKeys.LIVE_FORWARDED, "count" to count.toString())
        return ActionLine(label, bound.glyph, true)
    }
    return ActionLine(text, bound?.glyph, false)
}

@Composable
internal fun playerAction(
    line: ActionLine,
    style: PillStyle,
    icon: @Composable (String) -> Unit,
) {
    val tone =
        if (line.compact) {
            Modifier.background(style.background, RoundedCornerShape(RADIUS.dp)).padding(INSET.dp)
        } else {
            Modifier
        }
    Row(Modifier.fillMaxWidth().padding(AIR.dp), horizontalArrangement = Arrangement.End) {
        Row(tone) {
            line.glyph?.let { icon(it) }
            BasicText(line.text, style = style.text.copy(textAlign = TextAlign.End))
        }
    }
}
