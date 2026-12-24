package studio.apps.chat.media

import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import studio.apps.chat.ChatLoopAssets
import studio.apps.chat.ChatMedia
import studio.apps.chat.SessionImages
import studio.engine.world.Item
import studio.script.model.LexKeys
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body

private const val FIRST_ANIMATED_API = 28
private const val FRAME_PAIR_BYTES = 8L
private const val SECOND_MS = 1_000L

/** No buffer is held in the lazy row. Only the visible winner's decoder asks the verified slot for bytes. */
internal class SessionLoops(
    private val assets: ChatLoopAssets,
    private val images: SessionImages,
) : LoopBudget {
    val runtime by lazy { LoopRuntime(this) }

    override fun reserve(bytes: Long): Boolean = assets.reserveLoop(bytes)

    override fun release(bytes: Long) = assets.releaseLoop(bytes)

    fun available(asset: AssetRef): Boolean = !asset.placeholder && !images.unavailable(asset)

    fun failed(asset: AssetRef) = images.failed(asset)

    fun bind(
        photos: SessionPhotos,
        page: PhotoPage,
        bounds: IntSize,
    ): LoopSource? {
        val asset = photos.loopAsset(page) ?: return null
        if (!available(asset)) return null
        val message = page.item as? Item.Bubble ?: return null
        val media = message.body as? Body.Media ?: return null
        val decoded = bounds.width.toLong() * bounds.height * FRAME_PAIR_BYTES
        val clip = LoopClip(null, media.seconds?.times(SECOND_MS), decoded)
        return LoopSource(message.seq.toLong(), clip, bounds, assets.loopWorker) {
            if (photos.loopAsset(page) !== asset) {
                null
            } else {
                assets.readLoop(asset)?.takeIf { photos.loopAsset(page) === asset }
            }
        }
    }
}

@Composable
internal fun sessionLoop(
    media: ChatMedia,
    page: PhotoPage,
    size: IntSize,
    reduced: Boolean,
) {
    val photos = media.photos
    val asset = photos.visibleLoop(page) ?: return
    val loops = media.loops
    val frame = with(LocalDensity.current) { Modifier.size(size.width.toDp(), size.height.toDp()) }
    val still = reduced || Build.VERSION.SDK_INT < FIRST_ANIMATED_API
    if (still || loops == null || !loops.available(asset)) {
        Box(frame) {
            photos.thumbnail(page, size)
            val label = LocalMediaWords.current.text(LexKeys.MEDIA_LOOP_BADGE)
            mediaText(label, Modifier.align(Alignment.BottomEnd).padding(MediaTokens.gap), MediaTokens.label)
        }
    } else {
        val source = remember(photos, page, size, loops) { loops.bind(photos, page, size) } ?: return
        loopClipView(source, loops.runtime, { loops.failed(asset) }, frame) { photos.thumbnail(page, size) }
    }
}
