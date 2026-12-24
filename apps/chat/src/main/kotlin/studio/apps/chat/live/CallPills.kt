package studio.apps.chat.live

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import studio.apps.chat.timeline.NarrationInk
import studio.apps.chat.timeline.NarrationProgress
import studio.apps.chat.timeline.PillContent
import studio.apps.chat.timeline.PillStyle
import studio.apps.chat.timeline.storyNarration
import studio.apps.chat.timeline.systemPill
import studio.ui.kit.tokens.Dimens

private const val PHONE = "phone"

internal enum class CallPhase { MISSED, RINGING, ENDED }

/** Pass through the notification layer's formatted wording, including counts and duration. */
internal data class CallPill(
    val key: Long,
    val phase: CallPhase,
    val notificationText: String,
    val narration: String? = null,
) {
    val content: PillContent get() = PillContent(notificationText, PHONE)

    fun ended(
        text: String,
        line: String?,
    ): CallPill {
        if (phase != CallPhase.RINGING) return this
        return copy(phase = CallPhase.ENDED, notificationText = text, narration = line?.takeIf { it.isNotBlank() })
    }
}

@Composable
internal fun callPill(
    row: CallPill,
    style: PillStyle,
    ink: NarrationInk,
    glyph: @Composable (String) -> Unit,
) {
    Column {
        systemPill(row.content, style) { icon ->
            Box(Modifier.padding(end = Dimens.space4)) { glyph(icon) }
        }
        if (row.phase == CallPhase.ENDED && row.narration != null) {
            val history = NarrationProgress(listOf(row.narration), hasNextBeat = false, history = true)
            storyNarration(history, ink, "") {}
        }
    }
}
