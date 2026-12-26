package studio.apps.chat.media

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.DpSize
import studio.apps.chat.list.fitExcerpt

private const val SIDES = 2
private const val UNAVAILABLE = "Unavailable"

@Composable
internal fun assetUnavailableView(
    reserved: DpSize,
    kindLabel: String,
    modifier: Modifier = Modifier,
    transcript: Transcript? = null,
) {
    val palette = LocalMediaPalette.current
    Column(modifier) {
        BoxWithConstraints(
            Modifier
                .size(reserved)
                .semantics { stateDescription = UNAVAILABLE }
                .background(palette.surface, MediaTokens.rounded),
            contentAlignment = Alignment.Center,
        ) {
            val measure = rememberTextMeasurer()
            val limits = Constraints(maxWidth = constraints.maxWidth)
            val title = measure.measure(kindLabel, MediaTokens.title, constraints = limits)
            val status = measure.measure(UNAVAILABLE, MediaTokens.label, constraints = limits)
            val height = title.size.height + status.size.height
            val time = LocalPhotoTime.current
            if (time != null) {
                val stamp = measure.measure(time, MediaTokens.detail).size
                val padding = with(LocalDensity.current) { MediaTokens.inset.roundToPx() }
                if (height + SIDES * (stamp.height + padding) > constraints.maxHeight) {
                    shallowPhoto(UNAVAILABLE, kindLabel, kindLabel, stamp.width, measure)
                    return@BoxWithConstraints
                }
            }
            val fits = height <= constraints.maxHeight
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (fits) {
                    mediaText(kindLabel, style = MediaTokens.title)
                } else {
                    val label = measure.fitExcerpt(kindLabel, MediaTokens.label, limits.maxWidth)
                    val spoken = Modifier.semantics { text = AnnotatedString(kindLabel) }
                    mediaText(label, spoken, MediaTokens.label)
                }
                mediaText(UNAVAILABLE, style = MediaTokens.label, color = palette.muted)
            }
        }
        if (transcript != null) transcriptView(transcript, initiallyExpanded = true)
    }
}
