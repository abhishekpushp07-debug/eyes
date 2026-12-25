package studio.apps.chat.media

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import studio.script.model.LexKeys
import studio.ui.kit.tokens.minimumTouchTarget

@Composable
internal fun transcriptView(
    transcript: Transcript,
    initiallyExpanded: Boolean,
    modifier: Modifier = Modifier,
    displayed: ((String) -> Boolean)? = null,
) {
    var expanded by remember(transcript.text, initiallyExpanded) {
        mutableStateOf(initiallyExpanded && transcript.available)
    }
    val text = transcript.text
    val color = LocalMediaPalette.current
    val words = LocalMediaWords.current
    Column(modifier.fillMaxWidth()) {
        val access =
            Modifier.semantics {
                if (text != null) {
                    stateDescription = words.text(if (expanded) LexKeys.MEDIA_EXPANDED else LexKeys.MEDIA_COLLAPSED)
                    if (!expanded) contentDescription = words.text(LexKeys.MEDIA_SPOKEN, "text" to text)
                }
            }
        mediaText(
            words.text(if (text == null) LexKeys.MEDIA_NO_TRANSCRIPT else LexKeys.MEDIA_TRANSCRIPT),
            access
                .minimumTouchTarget()
                .clickable(
                    enabled = text != null,
                ) { expanded = !expanded }
                .padding(MediaTokens.inset),
            MediaTokens.detail,
            if (text == null) color.muted else color.accent,
        )
        if (expanded && text != null) {
            val reported = remember(text) { mutableStateOf(false) }
            val report = reportVisibleTranscript(text, displayed, reported)
            mediaText(text, report.padding(MediaTokens.gap), MediaTokens.detail)
        }
    }
}

/** A composed, pre-fetched or clipped row has not yet shown its full contents. */
private fun reportVisibleTranscript(
    text: String,
    displayed: ((String) -> Boolean)?,
    reported: MutableState<Boolean>,
): Modifier {
    if (displayed == null || reported.value) return Modifier
    return Modifier.onGloballyPositioned { layout ->
        val bounds = layout.boundsInWindow()
        val size = layout.size
        if (!bounds.isEmpty && bounds.width >= size.width && bounds.height >= size.height) {
            reported.value = displayed(text)
        }
    }
}
