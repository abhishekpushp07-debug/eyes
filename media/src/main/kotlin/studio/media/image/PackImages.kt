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
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.yield
import okio.BufferedSource
import okio.buffer
import okio.source
import studio.kernel.ContentHash
import java.io.IOException

/** The private data type prevents Coil's generic URI mappers from interpreting an untrusted path. */
private data class PackInput(
    val uri: String,
    val expected: ContentHash?,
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
                validate(source, data.expected)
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
    private fun validate(
        source: BufferedSource,
        expected: ContentHash?,
    ) {
        val headerSize = WebpBounds.HEADER_BYTES.toLong()
        source.request(headerSize)
        val header = source.peek().use { it.readByteArray(minOf(headerSize, source.buffer.size)) }
        val length = WebpBounds.encodedLength(header) ?: throw IOException("Invalid WebP header")
        if (!source.request(length) || source.request(length + NEXT_BYTE)) throw IOException("Invalid WebP length")
        // A newly installed edition may reuse an asset name between title selection and this read.
        if (expected != null && source.buffer.sha256().hex() != expected.hex) throw IOException("Pack image changed")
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
    private val warmups = Semaphore(MAX_VIEWERS)
    private val budget by lazy {
        val memory = app.getSystemService(ActivityManager::class.java).memoryClass
        ImageSetup.cacheBytes(memory, floorTier)
    }

    private var frameOwner: PackImageStore.FrameOwner? = null

    @Volatile private var frameBytes = NO_FRAMES

    /** Resize the real cache, including entries already resident. Never retain the requesting screen. */
    @Synchronized
    fun reserveFrames(
        token: PackImageStore.FrameOwner,
        bytes: Long,
    ): Boolean {
        if (closed || frameOwner != null || bytes <= NO_FRAMES || bytes >= budget) return false
        instance?.memoryCache?.maxSize = budget - bytes
        frameBytes = bytes
        frameOwner = token
        return true
    }

    @Synchronized
    fun releaseFrames(
        token: PackImageStore.FrameOwner,
        bytes: Long,
    ) {
        if (frameOwner !== token || frameBytes != bytes) return
        instance?.memoryCache?.maxSize = budget
        frameOwner = null
        frameBytes = NO_FRAMES
    }

    val memory: MemoryCache? get() = synchronized(this) { instance?.memoryCache }
    val hasDiskCache: Boolean get() = synchronized(this) { instance?.diskCache != null }

    suspend fun load(
        uri: String,
        widthPx: Int,
        heightPx: Int,
        expected: ContentHash? = null,
    ): ImageResult? {
        val request = request(uri, widthPx, heightPx, expected) ?: return null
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

    /** Visible loads bypass this queue. Warm one viewer at a time after existing reads drain. */
    suspend fun prefetchViewer(
        uri: String,
        widthPx: Int,
        heightPx: Int,
        expected: ContentHash,
    ) {
        if (!ImageSetup.fitsViewer(widthPx, heightPx, budget - frameBytes)) return
        warmups.withPermit {
            yield()
            synchronized(this) { active.toList() }.joinAll()
            currentCoroutineContext().ensureActive()
            load(uri, widthPx, heightPx, expected)
        }
    }

    @Synchronized
    fun prefetch(
        uri: String,
        widthPx: Int,
        heightPx: Int,
        expected: ContentHash? = null,
    ): Disposable? {
        val request = request(uri, widthPx, heightPx, expected) ?: return null
        val work = loader()?.enqueue(request) ?: return null
        active.add(work.job)
        work.job.invokeOnCompletion { synchronized(this) { active.remove(work.job) } }
        return work
    }

    @Synchronized
    private fun loader(): ImageLoader? {
        if (closed) return null
        return instance ?: create().also { instance = it }
    }

    private fun create(): ImageLoader =
        ImageLoader
            .Builder(app)
            .serviceLoaderEnabled(false)
            .components { add(PackFactory(packs)) }
            .memoryCache {
                MemoryCache
                    .Builder()
                    .maxSizeBytes(budget - frameBytes)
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

    private fun request(
        uri: String,
        widthPx: Int,
        heightPx: Int,
        expected: ContentHash?,
    ): ImageRequest? {
        if (widthPx !in MIN_PIXEL..MAX_SIDE || heightPx !in MIN_PIXEL..MAX_SIDE) return null
        val key = PackKey.parse(uri) ?: return null
        return ImageRequest
            .Builder(app)
            .data(PackInput(key.uri, expected))
            .memoryCacheKey(imageMemoryKey(key.uri, widthPx, heightPx, expected))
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
            frameOwner = null
            frameBytes = NO_FRAMES
            owned = instance
            instance = null
            pending = active.toList()
            active.clear()
        }
        pending.forEach { it.cancel() }
        owned?.shutdown()
    }

    private companion object {
        const val NO_FRAMES = 0L
        const val MAX_VIEWERS = 1
        const val MIN_PIXEL = 1
        const val MAX_SIDE = 4096
    }
}

internal fun imageMemoryKey(
    uri: String,
    widthPx: Int,
    heightPx: Int,
    expected: ContentHash?,
): String = "${uri}@${widthPx}x$heightPx${expected?.hex.orEmpty()}"
