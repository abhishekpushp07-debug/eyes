package studio.media.video.host

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import studio.media.video.api.ClipPlayback

/** The desktop has no window for a film, so its stills are what is seen. */
@Composable
@Suppress("UNUSED_PARAMETER")
public fun ClipSurface(
    playback: ClipPlayback,
    modifier: Modifier = Modifier,
    still: @Composable (frame: () -> Int) -> Unit,
): Unit = still(playback::frame)
