package studio.media.image

import studio.kernel.ContentHash
import studio.kernel.Hash
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.Executor
import java.util.concurrent.RejectedExecutionException

/**
 * One tier's decoded images. The budget covers retained values and outstanding reservations.
 * The host supplies physical pixel bounds and pins visible images with distance zero.
 * A decoder starts with four bytes per output pixel and must call grow before each extra
 * allocation. It releases partial work before returning null or throwing. Bitmap decoders
 * supply inspectRaster from the returned bitmap, independently of the requested options.
 */
internal class SizedDecode<I : Any>(
    private val limit: Long,
    private val hardwareAllowed: Boolean,
    private val allocationBytes: (I) -> Long,
    private val aggregateLimit: Long = limit,
    private val discard: (I) -> Unit = {},
    private val inspectRaster: ((I) -> Raster)? = null,
    private val decode: (request: Request, grow: (Long) -> Boolean) -> I?,
) {
    init {
        require(limit > 0 && aggregateLimit > 0)
    }

    /** One verified parent row. Resolve metadata without opening the source. */
    data class Source(val picture: Picture, val length: Long, val open: () -> InputStream?)

    private class Growth(
        val request: Request,
        @Volatile var reserve: ((Long, Boolean) -> Boolean)?,
    ) : (Long) -> Boolean {
        override fun invoke(bytes: Long) = reserve?.invoke(bytes, false) == true
    }

    companion object {
        /** Pass directly to SizedDecode. The transient source must never enlarge the bitmap allowance. */
        fun <I : Any> streamDecode(
            resolve: (String) -> Source?,
            decode: (ByteArray, Request, (Long) -> Boolean) -> I?,
        ): (Request, (Long) -> Boolean) -> I? = checked@{ request, grow ->
            val picture = request.picture
            val expected = picture.hash ?: return@checked null
            val source = resolve(picture.uri) ?: return@checked null
            val length = source.length
            if (source.picture != picture || length !in 1L..450_000L) return@checked null
            if (!request.reserveSource(length)) return@checked null
            val bytes = source.open()?.use { input ->
                val buffer = ByteArray(length.toInt())
                var offset = 0
                while (offset < buffer.size) {
                    val remaining = buffer.size - offset
                    val count = input.read(buffer, offset, remaining)
                    if (count !in 1..remaining) return@checked null
                    offset += count
                }
                if (input.read() != -1) return@checked null
                buffer
            } ?: return@checked null
            if (Hash.sha256(bytes) != expected) return@checked null
            decode(bytes, request, grow)
        }

        /** For callers already accounting for both the supplied array and its verification copy. */
        fun <I : Any> verifiedDecode(
            read: (Picture) -> ByteArray?,
            decode: (ByteArray, Request, (Long) -> Boolean) -> I?,
        ): (Request, (Long) -> Boolean) -> I? = verified@{ request, grow ->
            val expected = request.picture.hash ?: return@verified null
            val bytes = read(request.picture)?.copyOf() ?: return@verified null
            if (Hash.sha256(bytes) != expected) return@verified null
            decode(bytes, request, grow)
        }
    }

    data class Size(
        val width: Int,
        val height: Int,
    ) {
        init {
            require(width > 0 && height > 0)
        }

        fun fit(box: Size): Size {
            val w = minOf(width, box.width)
            val h = minOf(height, box.height)
            val scaledWidth = width.toLong() * h / height
            val scaledHeight = height.toLong() * w / width
            return Size(scaledWidth.coerceIn(1, w.toLong()).toInt(), scaledHeight.coerceIn(1, h.toLong()).toInt())
        }
    }

    /** The same pack URI may resolve to different content after an edition change. */
    data class Picture(
        val uri: String,
        val source: Size,
        val hash: ContentHash?,
    ) {
        constructor(id: String, source: Size) : this(id, source, null)

        init {
            require(hash != null || !uri.startsWith("pack://")) { "Packed images require a content hash" }
        }

        val id = if (hash == null) uri else "$uri@${hash.hex}"
    }

    data class Raster(val width: Int, val height: Int, val hardware: Boolean)

    /** Half-open region in original source pixels, supplied by the viewport. */
    data class Tile(
        val left: Int,
        val top: Int,
        val size: Size,
    )

    data class Request(
        val picture: Picture,
        val output: Size,
        val tile: Tile?,
        val hardware: Boolean,
    ) {
        // A tier may wrap grow to cap backing. Only this exact live request owns the source charge.
        @Volatile private var owner: Growth? = null

        internal fun attach(grow: ((Long) -> Boolean)?) {
            owner = (grow as? Growth)?.takeIf { it.request === this }
        }

        internal fun reserveSource(bytes: Long) = owner?.reserve?.invoke(bytes, true) == true

        fun accepts(raster: Raster): Boolean {
            if (raster.hardware && !hardware) return false
            if (tile != null) return raster.width == tile.size.width && raster.height == tile.size.height
            return raster.width in 1..output.width && raster.height in 1..output.height
        }

        /** Smallest uniform integer stride whose ceil-rounded raster fits the reserved output. */
        val sampleStep: Int
            get() = if (tile != null) 1 else 1 + maxOf(
                (picture.source.width - 1) / output.width,
                (picture.source.height - 1) / output.height,
            )
    }

    private data class Entry<I>(
        val value: I,
        val bytes: Long,
        var raw: Boolean = false,
        var hosts: Int = 0,
    )

    private val lock = Any()
    private val retained = linkedMapOf<Request, Entry<I>>()
    private val pending = mutableMapOf<Request, MutableMap<Any, () -> Unit>>()
    // A failed read still needs cancellation on recycle, but must not pin a later retry.
    private val queued = mutableMapOf<Any, Request?>()
    private var distance: Map<String, Int> = emptyMap()
    private var revision = 0L
    private var otherBytes = 0L
    private var used = 0L
    private var peak = 0L

    val accountedBytes: Long get() = synchronized(lock) { used }
    val aggregateBytes: Long get() = synchronized(lock) { used + otherBytes }
    val peakBytes: Long get() = synchronized(lock) { peak }

    /** Publish distances from the nearest current use. Missing images are farthest away. */
    fun viewport(distances: Map<String, Int>) {
        val snapshot = distances.toMap()
        require(snapshot.values.all { it >= 0 })
        synchronized(lock) {
            for ((key, entry) in retained) {
                if (snapshot[key.picture.id] != 0) entry.raw = false
            }
            distance = snapshot
            revision++
            queued.clear()
            pending.values.forEach { it.clear() }
        }
    }

    /** One handle per independent pool writer. Charge before growing, refund only after releasing. */
    inner class OtherPool {
        private var charge = 0L

        fun tryBytes(total: Long): Boolean = synchronized(lock) {
            val peers = otherBytes - charge
            if (total !in 0..(aggregateLimit - peers) || !reserve(0, peers + total)) return@synchronized false
            otherBytes = peers + total
            charge = total
            true
        }
    }

    private val defaultPool = OtherPool()

    /** For a host supplying one combined total. Exclude any pools charged through separate handles. */
    fun tryOtherBytes(total: Long): Boolean = defaultPool.tryBytes(total)

    /** One reusable view. Call bind and clear on the serial host. Show must release the old image synchronously. */
    inner class Binding(
        private val worker: Executor,
        private val host: Executor,
        private val onBroken: () -> Unit,
        private val show: (I?) -> Unit,
    ) {
        constructor(worker: Executor, host: Executor, show: (I?) -> Unit) : this(worker, host, {}, show)

        private var ticket: Any? = null
        private var held: Entry<I>? = null
        private var detaching = false

        private fun enqueue(executor: Executor, token: Any, task: Runnable) {
            try {
                executor.execute(task)
            } catch (_: RejectedExecutionException) {
                synchronized(lock) { queued.remove(token) }
            }
        }

        fun clear() {
            if (detaching) return
            synchronized(lock) {
                ticket?.let { token -> pending[queued.remove(token)]?.remove(token) }
                ticket = null
            }
            val old = held ?: return
            detaching = true
            try {
                show(null)
            } finally {
                detaching = false
            }
            held = null
            synchronized(lock) { old.hosts-- }
        }

        fun bind(picture: Picture, box: Size, shader: Boolean = false) =
            bindRequest(slotRequest(picture, box, shader))

        fun bindViewer(
            picture: Picture,
            screen: Size,
            zoom: Double,
            visible: Tile? = null,
            shader: Boolean = false,
        ) = bindRequest(viewerRequest(picture, screen, zoom, visible, shader))

        private fun bindRequest(request: Request) {
            if (detaching) return
            clear()
            val token = Any()
            synchronized(lock) {
                if (distance[request.picture.id] != 0) return
                queued[token] = request
                ticket = token
            }

            // Hand the pending pin to the host without a gap or an image captured in the queue.
            fun post() {
                enqueue(host, token) {
                    val entry = synchronized(lock) {
                        if (token !in queued) return@enqueue
                        queued.remove(token)?.let { retained.getValue(it).also { image -> image.hosts++ } }
                    } ?: return@enqueue onBroken()
                    held = entry
                    show(entry.value)
                }
            }

            enqueue(worker, token) { load(request, token, ::post) }
        }
    }

    /** Retry a miss on the next bind. An old viewport must never deliver into a new one. */
    fun visibleSlot(picture: Picture, box: Size, shader: Boolean = false): I? =
        read(slotRequest(picture, box, shader), visibleOnly = true)

    // Even a synchronous host delivery can replace the viewport before load returns.
    private fun read(request: Request, visibleOnly: Boolean = false): I? {
        val start = synchronized(lock) {
            if (visibleOnly && distance[request.picture.id] != 0) return null
            revision
        }
        val image = load(request) ?: return null
        return synchronized(lock) {
            val entry = retained[request]
            if (revision != start || entry == null || entry.value !== image) return null
            entry.raw = true
            image
        }
    }

    private fun slotRequest(picture: Picture, box: Size, shader: Boolean) =
        Request(picture, picture.source.fit(box), null, hardwareAllowed && !shader)

    fun slot(picture: Picture, box: Size, shader: Boolean = false): I? = read(slotRequest(picture, box, shader))

    /** Invoke from the director's decode worker for just the next picture. */
    fun duringTyping(next: Picture, box: Size, shader: Boolean = false) {
        load(slotRequest(next, box, shader))
    }

    fun viewer(
        picture: Picture,
        screen: Size,
        zoom: Double,
        visible: Tile? = null,
        shader: Boolean = false,
    ): I? = read(viewerRequest(picture, screen, zoom, visible, shader))

    private fun viewerRequest(picture: Picture, screen: Size, zoom: Double, visible: Tile?, shader: Boolean): Request {
        require(zoom.isFinite() && zoom > 0)
        if (zoom <= 2) return slotRequest(picture, screen, shader)
        val tile = requireNotNull(visible)
        require(tile.left in 0..(picture.source.width - tile.size.width))
        require(tile.top in 0..(picture.source.height - tile.size.height))
        return Request(picture, tile.size, tile, hardwareAllowed && !shader)
    }

    /** A null result can be retried after an in-flight decode or a change in available space. */
    private fun load(request: Request, token: Any? = null, post: () -> Unit = {}): I? {
        val pixels = request.output.width.toLong() * request.output.height
        val hit = synchronized(lock) {
            if (token != null && token !in queued) return null
            retained[request]?.let { return@synchronized it.value }
            // Join before the worker can finish, including when the result is a failed read.
            val running = request in pending
            if (!running && (pixels > limit / 4L || !reserve(pixels * 4L))) {
                queued.remove(token)
                return null
            }
            val waiting = pending.getOrPut(request) { mutableMapOf() }
            if (token != null) waiting[token] = post
            if (running) return null
            null
        }
        if (hit != null) {
            post()
            return hit
        }

        // Decoding can block or start other work. Only the accounting transitions share a lock.
        var charged = pixels * 4L
        var temporary = 0L
        var decoding = true
        var refused = false
        var committed = false
        var unreadable = false
        try {
            val growth = Growth(request) { extra, transient ->
                synchronized(lock) {
                    if (!decoding || refused || (transient && temporary != 0L)) return@synchronized false
                    refused = extra <= 0 || !reserve(extra)
                    if (refused) return@synchronized false
                    if (transient) temporary = extra else charged += extra
                    true
                }
            }
            request.attach(growth)
            val image = try {
                decode(request, growth)
            } catch (_: IOException) {
                null
            } finally {
                // Measurement and discard must see the final reservation, even on re-entry.
                synchronized(lock) {
                    decoding = false
                    request.attach(null)
                    growth.reserve = null
                    used -= temporary
                }
            }
            if (image == null) {
                unreadable = true
                return null
            }
            try {
                val actual = allocationBytes(image)
                val raster = inspectRaster?.invoke(image)
                synchronized(lock) {
                    if (raster != null && !request.accepts(raster)) {
                        unreadable = true
                        return null
                    }
                    if (refused || actual !in 1..charged) return null
                    retained[request] = Entry(image, actual)
                    used -= charged - actual
                    committed = true
                }
                return image
            } finally {
                if (!committed) discard(image)
            }
        } finally {
            val waiters = synchronized(lock) {
                val broken = unreadable && !refused
                if (!committed) used -= charged
                val waiting = checkNotNull(pending.remove(request))
                if (broken) waiting.keys.forEach { queued[it] = null }
                if (!committed && !broken) {
                    waiting.keys.forEach { queued.remove(it) }
                    waiting.clear()
                }
                waiting.values
            }
            waiters.forEach { it() }
        }
    }

    /** Called with lock held. Plan the complete eviction before dropping any retained value. */
    private fun reserve(bytes: Long, others: Long = otherBytes): Boolean {
        val available = minOf(limit, aggregateLimit - others)
        if (bytes > available) return false
        var room = available - used
        if (bytes > room) {
            // Raw readers rely on the viewport. A bound viewer pins only the current tile.
            val requested = queued.values.toSet()
            val victims = retained.filter { (key, entry) ->
                entry.hosts == 0 && key !in requested && !(entry.raw && distance[key.picture.id] == 0)
            }.keys.sortedByDescending { distance[it.picture.id] ?: Int.MAX_VALUE }
            var count = 0
            for (key in victims) {
                room += retained.getValue(key).bytes
                count++
                if (room >= bytes) break
            }
            if (room < bytes) return false
            for (index in 0 until count) used -= checkNotNull(retained.remove(victims[index])).bytes
        }
        used += bytes
        peak = maxOf(peak, used)
        return true
    }
}
