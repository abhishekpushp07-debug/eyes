package studio.media.image

import android.app.ActivityManager
import android.content.Context
import coil3.ImageLoader
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.memory.MemoryCache
import coil3.request.CachePolicy
import coil3.request.Disposable
import coil3.request.ImageRequest
import coil3.request.ImageResult
import coil3.request.Options
import coil3.request.allowHardware
import coil3.request.crossfade
import coil3.serviceLoaderEnabled
import coil3.size.Precision
import coil3.size.Scale
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import okio.BufferedSource
import okio.buffer
import okio.source
import java.io.IOException

/** The private data type prevents Coil's generic URI mappers from interpreting an untrusted path. */
private data class PackInput(
    val uri: String,
)

private class PackFactory(
    private val packs: PackFetcher,
) : Fetcher.Factory<PackInput> {
    override fun create(
        data: PackInput,
        options: Options,
        imageLoader: ImageLoader,
    ): Fetcher =
        Fetcher {
            val opened = packs.open(data.uri) as? PackRead.Open ?: throw IOException("Pack image unavailable")
            val source = opened.stream.source().buffer()
            var transferred = false
            try {
                currentCoroutineContext().ensureActive()
                validate(source)
                currentCoroutineContext().ensureActive()
                val result =
                    SourceFetchResult(
                        source = ImageSource(source, options.fileSystem),
                        mimeType = "image/webp",
                        dataSource = DataSource.DISK,
                    )
                transferred = true
                result
            } finally {
                if (!transferred) source.close()
            }
        }

    /** Peek a fixed-size header and buffer at most one bounded asset, without making a second payload copy. */
    private fun validate(source: BufferedSource) {
        val headerSize = WebpBounds.HEADER_BYTES.toLong()
        source.request(headerSize)
        val header = source.peek().use { it.readByteArray(minOf(headerSize, source.buffer.size)) }
        val length = WebpBounds.encodedLength(header) ?: throw IOException("Invalid WebP header")
        if (!source.request(length) || source.request(length + NEXT_BYTE)) throw IOException("Invalid WebP length")
    }

    private companion object {
        const val NEXT_BYTE = 1L
    }
}

/** No image pipeline work at graph construction. Requests and the Coil loader stay private to this owner. */
internal class PackImages(
    context: Context,
    private val packs: PackFetcher,
    private val worker: CoroutineDispatcher,
    private val floorTier: Boolean,
) : AutoCloseable {
    private val app = context.applicationContext
    private var instance: ImageLoader? = null
    private var closed = false
    private val active = mutableSetOf<Job>()

    val memory: MemoryCache? get() = synchronized(this) { instance?.memoryCache }
    val hasDiskCache: Boolean get() = synchronized(this) { instance?.diskCache != null }

    suspend fun load(
        uri: String,
        widthPx: Int,
        heightPx: Int,
    ): ImageResult? {
        val request = request(uri, widthPx, heightPx) ?: return null
        // Coil owns enqueued prefetches. Direct executions instead belong to the calling coroutine.
        return coroutineScope {
            val task = coroutineContext.job
            val reader =
                synchronized(this@PackImages) { loader()?.also { active.add(task) } }
                    ?: return@coroutineScope null
            try {
                reader.execute(request)
            } finally {
                synchronized(this@PackImages) { active.remove(task) }
            }
        }
    }

    fun prefetch(
        uri: String,
        widthPx: Int,
        heightPx: Int,
    ): Disposable? {
        val request = request(uri, widthPx, heightPx) ?: return null
        return loader()?.enqueue(request)
    }

    @Synchronized
    private fun loader(): ImageLoader? {
        if (closed) return null
        return instance ?: create().also { instance = it }
    }

    private fun create(): ImageLoader {
        val memoryClass = app.getSystemService(ActivityManager::class.java).memoryClass
        return ImageLoader
            .Builder(app)
            .serviceLoaderEnabled(false)
            .components { add(PackFactory(packs)) }
            .memoryCache {
                MemoryCache
                    .Builder()
                    .maxSizeBytes(ImageSetup.cacheBytes(memoryClass, floorTier))
                    .weakReferencesEnabled(false)
                    .build()
            }.diskCache(null)
            .diskCachePolicy(CachePolicy.DISABLED)
            .networkCachePolicy(CachePolicy.DISABLED)
            .allowHardware(true)
            .crossfade(false)
            .precision(Precision.EXACT)
            .fetcherCoroutineContext(worker)
            .decoderCoroutineContext(worker)
            .build()
    }

    private fun request(
        uri: String,
        widthPx: Int,
        heightPx: Int,
    ): ImageRequest? {
        if (widthPx !in MIN_PIXEL..MAX_SIDE || heightPx !in MIN_PIXEL..MAX_SIDE) return null
        val key = PackKey.parse(uri) ?: return null
        return ImageRequest
            .Builder(app)
            .data(PackInput(key.uri))
            .memoryCacheKey("${key.uri}@${widthPx}x$heightPx")
            .size(widthPx, heightPx)
            .scale(Scale.FIT)
            .build()
    }

    override fun close() {
        val owned: ImageLoader?
        val pending: List<Job>
        synchronized(this) {
            if (closed) return
            closed = true
            owned = instance
            instance = null
            pending = active.toList()
            active.clear()
        }
        pending.forEach { it.cancel() }
        owned?.shutdown()
    }

    private companion object {
        const val MIN_PIXEL = 1
        const val MAX_SIDE = 4096
    }
}
