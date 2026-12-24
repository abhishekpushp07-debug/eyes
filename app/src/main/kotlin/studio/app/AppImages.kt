package studio.app

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import studio.apps.chat.ChatImageErrors
import studio.apps.chat.ChatLoopAssets
import studio.apps.chat.media.LocalPhotoViewer
import studio.engine.session.PackSource
import studio.kernel.AssetId
import studio.kernel.ContentHash
import studio.media.image.PackImageStore
import studio.media.image.PackedImage
import studio.media.image.Pixels
import studio.media.image.Sizing
import studio.platform.AssetPackSource
import studio.script.model.ir.AssetRef
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack
import studio.ui.phone.plugin.PhoneImage
import studio.ui.phone.plugin.PhotoServices
import studio.ui.phone.plugin.PhotoSlot
import java.io.DataInputStream
import java.io.IOException
import java.io.InputStream

/** One lazy loader for the graph. A title switch only binds a new slot. */
internal class AppImages(
    context: Context,
    private val packs: PackSource,
    private val worker: CoroutineDispatcher,
    floorTier: Boolean,
) : AutoCloseable {
    private val store = PackImageStore(context, packs::openAsset, worker, floorTier)

    fun forTitle(title: TitlePack): PhotoServices = BoundImages(store, title, packs, worker)

    /** Bind once per playback. The image request is keyed by the verified source and current viewport. */
    fun forComparison(
        title: TitlePack,
        episode: EpisodePack,
    ): @Composable (String) -> ImageBitmap? {
        val assets by lazy { title.comparisonImages(episode) }
        return layer@{ name ->
            val source = assets[name] ?: return@layer null
            val size = Sizing.thumbnail(LocalWindowInfo.current.containerSize.pixels()) ?: return@layer null
            key(store, source, size) {
                DisposableEffect(store, source, size) {
                    val handle = store.track(source, size.width, size.height, viewer = false)
                    onDispose(handle::close)
                }
                val bitmap by produceState<Bitmap?>(null) { value = store.load(source, size.width, size.height) }
                bitmap?.asImageBitmap()
            }
        }
    }

    fun trim() = store.trim()

    override fun close() = store.close()
}

private class BoundImages(
    private val store: PackImageStore,
    private val title: TitlePack,
    private val packs: PackSource,
    override val loopWorker: CoroutineDispatcher,
) : PhotoServices,
    ChatImageErrors,
    ChatLoopAssets,
    PhotoSlot {
    private val frames = PackImageStore.FrameOwner()
    override var onImageUnavailable: ((AssetRef) -> Unit)? = null

    override fun reserveLoop(bytes: Long): Boolean = store.reserveFrames(frames, bytes)

    override fun releaseLoop(bytes: Long) = store.releaseFrames(frames, bytes)

    override fun readLoop(asset: AssetRef): ByteArray? {
        val image = title.resolve(asset) ?: return null
        val input = packs.openVerifiedMedia(image.title, image.asset, image.hash).getOrNull() ?: return null
        return input.readBoundedLoop()
    }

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
        asset: PhoneImage,
        sizePx: IntSize,
        modifier: Modifier,
        contentDescription: String?,
    ) {
        val image = title.resolve(asset.ref)
        val viewer = LocalPhotoViewer.current
        key(this, asset, sizePx) {
            if (image != null) {
                DisposableEffect(image, viewer) {
                    val handle = store.track(image, sizePx.width, sizePx.height, viewer)
                    onDispose(handle::close)
                }
            }
            val loaded =
                produceState<Bitmap?>(null) {
                    if (asset.ref.placeholder) return@produceState
                    val frame = image?.let { store.load(it, sizePx.width, sizePx.height) }
                    ensureActive()
                    if (frame == null) onImageUnavailable?.invoke(asset.ref)
                    value = frame
                }
            LoadedPhoto(loaded, modifier, contentDescription) {
                val map by produceState<Bitmap?>(null) { value = image?.let { loadDepth(it) } }
                map
            }
        }
    }

    private suspend fun loadDepth(image: PackedImage): Bitmap? {
        val source = packs as? AssetPackSource ?: return null
        val hash = title.depthHash(image.asset) ?: return null
        return withContext(loopWorker) {
            sampledBitmap(MAP_LIMIT) { source.openDepth(image.title, image.asset, hash).getOrNull() }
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

/** Reusing a verified still is valid. One conflicting or invalid reference rules out that name. */
internal fun TitlePack.comparisonImages(episode: EpisodePack): Map<String, PackedImage?> {
    if (episode.header.title != manifest.id) return emptyMap()
    return buildMap {
        for (ref in episode.header.assetRefs) {
            val image = resolve(ref)
            put(ref.id, if (containsKey(ref.id) && get(ref.id) != image) null else image)
        }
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

private const val MIN_MEDIA_BYTES = 1
private const val MAP_LIMIT = 768
private const val MAX_LOOP_BYTES = 2_000_000
private const val END_OF_STREAM = -1

/** Verified pack streams report their exact size. Reject a short or unexpectedly longer replacement. */
internal fun InputStream.readBoundedLoop(): ByteArray? = readPackBytes(MAX_LOOP_BYTES)

internal fun InputStream.readPackBytes(limit: Int): ByteArray? =
    try {
        DataInputStream(this).use { input ->
            val size = input.available()
            if (size !in MIN_MEDIA_BYTES..limit) return@use null
            val bytes = ByteArray(size)
            input.readFully(bytes)
            bytes.takeIf { input.read() == END_OF_STREAM }
        }
    } catch (_: IOException) {
        null
    }
