package studio.app

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.CoroutineDispatcher
import studio.engine.session.PackSource
import studio.kernel.AssetId
import studio.kernel.ContentHash
import studio.media.image.PackImageStore
import studio.media.image.PackedImage
import studio.media.image.Pixels
import studio.media.image.Sizing
import studio.script.model.ir.AssetRef
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack
import studio.ui.phone.plugin.PhotoServices
import studio.ui.phone.plugin.PhotoSlot

/** One lazy loader for the graph. A title switch only binds a new slot. */
internal class AppImages(
    context: Context,
    packs: PackSource,
    worker: CoroutineDispatcher,
    floorTier: Boolean,
) : AutoCloseable {
    private val store = PackImageStore(context, packs::openAsset, worker, floorTier)

    fun forTitle(title: TitlePack): PhotoServices = BoundImages(store, title)

    /** Both comparison layers use the same viewport, verified title hash and bounded image cache. */
    @Composable
    fun comparison(
        title: TitlePack,
        episode: EpisodePack,
        name: String,
    ): ImageBitmap? {
        val source =
            remember(title, episode, name) {
                if (episode.header.title != title.manifest.id) {
                    null
                } else {
                    episode.header.assetRefs
                        .firstOrNull { it.id == name }
                        ?.let { title.resolve(it) }
                }
            } ?: return null
        val size = Sizing.thumbnail(LocalWindowInfo.current.containerSize.pixels()) ?: return null
        return key(store, source, size) {
            val bitmap by produceState<Bitmap?>(null) { value = store.load(source, size.width, size.height) }
            bitmap?.asImageBitmap()
        }
    }

    override fun close() = store.close()
}

private class BoundImages(
    private val store: PackImageStore,
    private val title: TitlePack,
) : PhotoServices,
    PhotoSlot {
    override val images: PhotoSlot get() = this

    override fun thumbnailSize(bounds: IntSize): IntSize? = Sizing.thumbnail(bounds.pixels())?.size()

    override fun viewerSize(
        window: IntSize,
        source: IntSize,
    ): IntSize? = Sizing.viewer(window.pixels(), source.pixels())?.size()

    override suspend fun prefetchViewer(
        asset: AssetRef,
        sizePx: IntSize,
    ) {
        val image = title.resolve(asset) ?: return
        store.prefetchViewer(image, sizePx.width, sizePx.height)
    }

    @Composable
    override fun Image(
        asset: AssetRef,
        sizePx: IntSize,
        modifier: Modifier,
        contentDescription: String?,
    ) {
        val image = title.resolve(asset)
        key(store, image, sizePx) {
            val loaded by produceState<Bitmap?>(null) {
                if (image != null) value = store.load(image, sizePx.width, sizePx.height)
            }
            val bitmap = loaded
            if (bitmap == null) Box(modifier) else Image(bitmap.asImageBitmap(), contentDescription, modifier)
        }
    }

    override fun prefetch(
        asset: AssetRef,
        sizePx: IntSize,
    ) {
        val image = title.resolve(asset) ?: return
        store.prefetch(image, sizePx.width, sizePx.height)
    }
}

internal fun TitlePack.resolve(asset: AssetRef): PackedImage? {
    if (asset.kind != "image" || asset.placeholder) return null
    val hash = asset.hash ?: return null
    if (assets[asset.id] != hash) return null
    val id = AssetId.of(asset.id).getOrNull() ?: return null
    return try {
        PackedImage(manifest.id, id, ContentHash(hash))
    } catch (_: IllegalArgumentException) {
        null
    }
}

private fun IntSize.pixels(): Pixels = Pixels(width, height)

private fun Pixels.size(): IntSize = IntSize(width, height)
