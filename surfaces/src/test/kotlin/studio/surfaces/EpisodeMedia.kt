package studio.surfaces

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.flow.flowOf
import studio.script.model.ir.AssetRef
import studio.ui.phone.plugin.AudioServices
import studio.ui.phone.plugin.AudioSlot
import studio.ui.phone.plugin.PhoneImage
import studio.ui.phone.plugin.PhotoServices
import studio.ui.phone.plugin.PhotoSlot
import studio.ui.phone.plugin.VoicePlayback
import studio.ui.phone.plugin.VoiceTarget

/** No decoder, network or playback is needed to exercise the surrounding chat controls. */
internal object EpisodeMedia :
    PhotoServices,
    PhotoSlot,
    AudioServices,
    AudioSlot {
    override val images: PhotoSlot = this
    override val audio: AudioSlot = this

    @Composable
    override fun Image(
        asset: PhoneImage,
        sizePx: IntSize,
        modifier: Modifier,
        contentDescription: String?,
    ) = Box(modifier)

    override fun prefetch(
        asset: AssetRef,
        sizePx: IntSize,
    ) = Unit

    override fun thumbnailSize(bounds: IntSize): IntSize = bounds

    override fun viewerSize(
        window: IntSize,
        source: IntSize,
    ): IntSize = window

    override suspend fun prefetchViewer(
        asset: AssetRef,
        sizePx: IntSize,
    ) = Unit

    override fun updates(target: VoiceTarget) = flowOf(VoicePlayback())

    override fun positionMs(target: VoiceTarget): Long = START

    override fun toggle(
        target: VoiceTarget,
        rate: Float,
    ) = error("Unexpected playback")

    override fun seek(
        target: VoiceTarget,
        positionMs: Long,
    ) = error("Unexpected seek")

    override fun speed(
        target: VoiceTarget,
        rate: Float,
    ) = error("Unexpected speed change")

    override fun close() = Unit
}

private const val START = 0L
