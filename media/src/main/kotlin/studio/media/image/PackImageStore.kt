package studio.media.image

import android.content.Context
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import coil3.BitmapImage
import coil3.memory.MemoryCache
import coil3.request.Disposable
import coil3.request.SuccessResult
import kotlinx.coroutines.CoroutineDispatcher
import studio.kernel.AssetId
import studio.kernel.ContentHash
import studio.kernel.Outcome
import studio.kernel.TitleId
import java.io.InputStream

/** A title and its immutable content identity, independent of file locations. */
public data class PackedImage(
    public val title: TitleId,
    public val asset: AssetId,
    public val hash: ContentHash,
) {
    internal val uri: String get() = PackKey(title, asset).uri
}

/** App-scoped owner. Callers receive cache-owned, read-only bitmaps and never access Coil. */
public class PackImageStore(
    context: Context,
    openAsset: (TitleId, AssetId) -> Outcome<InputStream>,
    worker: CoroutineDispatcher,
    floorTier: Boolean,
) : AutoCloseable {
    public class FrameOwner

    private data class Target(
        val image: PackedImage,
        val width: Int,
        val height: Int,
    )

    private val pending = mutableMapOf<Target, Disposable>()
    private val fetcher = PackFetcher { title, asset -> openAsset(title, asset).getOrNull() }
    private val images = PackImages(context, fetcher, worker, floorTier)

    private val expiry = lazy { Handler(Looper.getMainLooper()) }
    private val retention =
        PackImageRetention({ images.memory }) { delay, task ->
            expiry.value.postDelayed({ task() }, delay)
        }

    /** Attach before decoding on the UI thread. Disposing the handle twice is harmless. */
    public fun track(
        image: PackedImage,
        widthPx: Int,
        heightPx: Int,
        viewer: Boolean,
    ): AutoCloseable = retention.track(image.key(widthPx, heightPx), viewer)

    /** Drop offscreen entries and speculative reads without starting a cold loader. */
    public fun trim() {
        val hidden =
            synchronized(pending) {
                pending.filterKeys { !retention.visible(it.image.key(it.width, it.height)) }.values.toList()
            }
        hidden.forEach(Disposable::dispose)
        retention.onTrim()
    }

    private fun PackedImage.key(
        widthPx: Int,
        heightPx: Int,
    ): MemoryCache.Key = MemoryCache.Key(imageMemoryKey(uri, widthPx, heightPx, hash))

    public suspend fun load(
        image: PackedImage,
        widthPx: Int,
        heightPx: Int,
    ): Bitmap? {
        val work = synchronized(pending) { pending[Target(image, widthPx, heightPx)] }
        val response = work?.job?.await() ?: images.load(image.uri, widthPx, heightPx, image.hash)
        val result = response as? SuccessResult ?: return null
        return (result.image as? BitmapImage)?.bitmap
    }

    public fun prefetch(
        image: PackedImage,
        widthPx: Int,
        heightPx: Int,
    ) {
        val target = Target(image, widthPx, heightPx)
        synchronized(pending) {
            if (target in pending) return
            val work = images.prefetch(image.uri, widthPx, heightPx, image.hash) ?: return
            pending[target] = work
            work.job.invokeOnCompletion { synchronized(pending) { pending.remove(target, work) } }
        }
    }

    public suspend fun prefetchViewer(
        image: PackedImage,
        widthPx: Int,
        heightPx: Int,
    ) {
        images.prefetchViewer(image.uri, widthPx, heightPx, image.hash)
    }

    /** A caller owns a single reservation, identified by a private token and its exact byte count. */
    public fun reserveFrames(
        token: FrameOwner,
        bytes: Long,
    ): Boolean = images.reserveFrames(token, bytes)

    public fun releaseFrames(
        token: FrameOwner,
        bytes: Long,
    ): Unit = images.releaseFrames(token, bytes)

    override fun close() {
        retention.detach()
        if (expiry.isInitialized()) expiry.value.removeCallbacksAndMessages(null)
        images.close()
        val warm = synchronized(pending) { pending.values.toList().also { pending.clear() } }
        warm.forEach(Disposable::dispose)
    }
}
