package studio.apps.chat.media

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import kotlinx.coroutines.flow.StateFlow
import studio.script.model.LexKeys

private const val FADE_MS = 150

@Composable
internal fun rideCardView(
    sender: String,
    ride: StateFlow<RideCard>,
    modifier: Modifier = Modifier,
) {
    key(sender, ride) {
        val row by ride.collectAsState()
        val words = LocalMediaWords.current
        val palette = LocalMediaPalette.current
        Column(modifier.fillMaxWidth().background(palette.surface, MediaTokens.rounded).padding(MediaTokens.inset)) {
            val title = words.text(LexKeys.MEDIA_RIDE_SHARED, "sender" to sender)
            mediaText(title, style = MediaTokens.detail, color = palette.accent)
            Crossfade(row.current, animationSpec = tween(FADE_MS), label = "rideStatus") { current ->
                mediaText(current.status, style = MediaTokens.title)
            }
            row.earlier.forEach { status ->
                val line = words.text(LexKeys.MEDIA_RIDE_UPDATE, "time" to status.time, "status" to status.status)
                mediaText(line, style = MediaTokens.detail, color = palette.muted)
            }
        }
    }
}
