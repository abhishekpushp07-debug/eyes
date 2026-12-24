package studio.apps.chat.media

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
                    stateDescription = if (expanded) "Expanded" else "Collapsed"
                    if (!expanded) contentDescription = words.text(LexKeys.MEDIA_SPOKEN, "text" to text)
                }
            }
        mediaText(
            if (text == null) words.text(LexKeys.MEDIA_NO_TRANSCRIPT) else "Transcript",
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
            mediaText(text, Modifier.padding(MediaTokens.gap), MediaTokens.detail)
        }
    }
}
