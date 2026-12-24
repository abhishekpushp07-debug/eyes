package studio.media.image

internal data class ImageRequest(
    val asset: PackKey,
    val size: Pixels,
    val bytes: Long,
)

/** A single-writer ownership policy. Evict before decoding, with at most one additional viewer lease. */
internal class Trim<T : Any>(
    private val budget: Long,
    private val decode: (ImageRequest) -> T?,
    private val release: (T) -> Unit,
    private val schedule: (Long, () -> Unit) -> Unit,
) {
    private val cache = linkedMapOf<ImageRequest, T>()
    private var viewer: Pair<ImageRequest, T>? = null
    private var expiry = START
    var cachedBytes: Long = START
        private set
    val keys: Set<ImageRequest> get() = cache.keys.toSet()

    fun thumbnail(
        request: ImageRequest,
        visible: Set<ImageRequest>,
    ): T? {
        if (!request.size.valid || request.bytes <= START || request.bytes > budget) return null
        cache.remove(request)?.let { value ->
            cache[request] = value
            return value
        }
        while (cachedBytes > budget - request.bytes) {
            val candidate = cache.keys.firstOrNull { it !in visible } ?: return null
            evict(candidate)
        }
        val image = decode(request) ?: return null
        cache[request] = image
        cachedBytes += request.bytes
        return image
    }

    fun open(request: ImageRequest): T? {
        if (!request.size.valid || request.bytes <= START) return null
        expiry++
        val held = viewer
        if (held?.first == request) return held.second
        releaseViewer()
        val image = decode(request) ?: return null
        viewer = request to image
        return image
    }

    /** A stale delayed close must never release a reopened image or the next photograph. */
    fun closeViewer() {
        if (viewer == null) return
        val ticket = ++expiry
        schedule(GRACE_MS) {
            if (expiry == ticket) releaseViewer()
        }
    }

    fun onTrim(
        visible: Set<ImageRequest>,
        viewerOnScreen: Boolean,
    ) {
        for (request in keys) if (request !in visible) evict(request)
        if (!viewerOnScreen) releaseViewer()
    }

    private fun evict(request: ImageRequest) {
        val value = cache.remove(request) ?: return
        cachedBytes -= request.bytes
        release(value)
    }

    private fun releaseViewer() {
        viewer?.let { release(it.second) }
        viewer = null
    }

    private companion object {
        const val START = 0L
        const val GRACE_MS = 1000L
    }
}
