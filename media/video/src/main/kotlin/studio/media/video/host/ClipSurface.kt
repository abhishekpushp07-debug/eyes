package studio.media.video.host

import androidx.compose.foundation.AndroidEmbeddedExternalSurface
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import studio.media.video.api.ClipPlayback
import studio.media.video.host.rules.WindowPicture

/**
 * The window of one clip. [still] stands on top of it whenever the clip shows no picture of its own: before the first
 * one, without a decoder, after a fault. Read the frame inside a draw block, so that a playing clip recomposes nothing.
 * The clip pauses when the phone goes to the background and never starts again by itself.
 */
@Composable
public fun ClipSurface(
    playback: ClipPlayback,
    modifier: Modifier = Modifier,
    still: @Composable (frame: () -> Int) -> Unit,
) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(playback, lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_PAUSE) playback.pause() }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val live by playback.live.collectAsState()
    Box(modifier) {
        key(playback) {
            AndroidEmbeddedExternalSurface(Modifier.matchParentSize()) {
                onSurface { surface, _, _ ->
                    playback.attach(surface)
                    surface.onDestroyed {
                        if (playback is WindowPicture) {
                            playback.detach(
                                surface,
                            )
                        } else {
                            playback.detach()
                        }
                    }
                }
            }
        }
        if (!live) still(playback::frame)
    }
}
