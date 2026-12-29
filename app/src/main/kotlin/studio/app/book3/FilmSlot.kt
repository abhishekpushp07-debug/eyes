package studio.app.book3

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntSize
import studio.kernel.AssetId
import studio.media.video.api.ClipPlayback
import studio.media.video.api.ClipRef
import studio.media.video.api.ClipRole
import studio.media.video.api.VideoEngine
import studio.media.video.host.ClipSurface
import studio.ui.phone.plugin.PhoneClip
import studio.ui.phone.plugin.PhoneImage
import studio.ui.phone.plugin.PhotoSlot
import studio.ui.phone.plugin.VideoSlot

/** A film in a page that sees no player. Its poster stands wherever and whenever the film does not move. */
internal class FilmSlot(
    private val engine: VideoEngine,
    private val images: PhotoSlot,
) : VideoSlot {
    @Composable
    override fun Clip(
        clip: PhoneClip,
        running: Boolean,
        modifier: Modifier,
        contentDescription: String?,
    ) {
        var playback by remember(engine, clip) { mutableStateOf<ClipPlayback?>(null) }
        DisposableEffect(engine, clip, running) {
            if (running) playback = engine.open(clip.film(), ClipRole.MAIN).also(ClipPlayback::play)
            onDispose {
                playback?.close()
                playback = null
            }
        }
        BoxWithConstraints(modifier) {
            val size = images.thumbnailSize(IntSize(constraints.maxWidth, constraints.maxHeight))
            val still = @Composable { says: String? ->
                if (size != null) images.Image(PhoneImage(clip.poster), size, Modifier.fillMaxSize(), says)
            }
            still(contentDescription)
            playback?.let { film -> ClipSurface(film, Modifier.fillMaxSize()) { still(null) } }
        }
    }
}

private fun PhoneClip.film() =
    ClipRef(AssetId(film.id), hasSmall = true, hasLarge = false, frameCount = frames, fps = fps)
