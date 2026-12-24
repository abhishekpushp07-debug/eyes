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

@Composable
internal fun assetUnavailableView(
    failure: AssetResult.Unavailable<DpSize>,
    kindLabel: String,
    modifier: Modifier = Modifier,
    transcript: Transcript? = null,
) {
    val palette = LocalMediaPalette.current
    Column(modifier) {
        Box(
            Modifier
                .size(failure.reserved)
                .semantics {
                    stateDescription = "Unavailable"
                }.background(palette.surface, MediaTokens.rounded),
            contentAlignment = Alignment.Center,
        ) {
            mediaText(kindLabel, style = MediaTokens.title)
            mediaText(
                "Unavailable",
                Modifier.align(Alignment.BottomEnd).padding(MediaTokens.small),
                MediaTokens.label,
                palette.muted,
            )
        }
        if (failure.expandTranscript && transcript != null) transcriptView(transcript, initiallyExpanded = true)
    }
}
