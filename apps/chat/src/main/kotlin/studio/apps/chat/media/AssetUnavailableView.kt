package studio.apps.chat.media

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.DpSize
import studio.script.model.LexKeys

@Composable
internal fun assetUnavailableView(
    reserved: DpSize,
    kindLabel: String,
    modifier: Modifier = Modifier,
    transcript: Transcript? = null,
) {
    val palette = LocalMediaPalette.current
    val missing = LocalMediaWords.current.text(LexKeys.MEDIA_UNAVAILABLE)
    Column(modifier) {
        Box(
            Modifier
                .size(reserved)
                .semantics {
                    stateDescription = missing
                }.background(palette.surface, MediaTokens.rounded),
            contentAlignment = Alignment.Center,
        ) {
            mediaText(kindLabel, style = MediaTokens.title)
            mediaText(
                missing,
                // The time of a photo has the lower corner.
                Modifier.align(Alignment.TopEnd).padding(MediaTokens.small),
                MediaTokens.label,
                palette.muted,
            )
        }
        if (transcript != null) transcriptView(transcript, initiallyExpanded = true)
    }
}
