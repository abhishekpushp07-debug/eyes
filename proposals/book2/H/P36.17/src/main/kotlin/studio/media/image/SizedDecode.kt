package studio.media.image

import java.util.concurrent.Executor
import java.util.concurrent.RejectedExecutionException

/**
 * One tier's decoded images. The budget covers retained values and outstanding reservations.
 * The host supplies physical pixel bounds and pins visible images with distance zero.
 * A decoder starts with four bytes per output pixel and must call grow before each extra
 * allocation. It releases partial work before returning null or throwing.
 */
internal class SizedDecode<I : Any>(
    private val limit: Long,
    private val hardwareAllowed: Boolean,
    private val allocationBytes: (I) -> Long,
    private val aggregateLimit: Long = limit,
    private val discard: (I) -> Unit = {},
    private val decode: (request: Request, grow: (Long) -> Boolean) -> I?,
) {
    init {
        require(limit > 0 && aggregateLimit > 0)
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

    data class Picture(
        val id: String,
        val source: Size,
    )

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
    )

    private data class Entry<I>(
        val value: I,
        val bytes: Long,
        var hosts: Int = 0,
    )

    private val lock = Any()
    private val retained = linkedMapOf<Request, Entry<I>>()
    private val pending = mutableMapOf<Request, MutableMap<Binding, () -> Unit>>()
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
            distance = snapshot
            revision++
        }
    }

    /** Submit the entire non-image charge before changing other pools on the same owner. */
    fun tryOtherBytes(total: Long): Boolean = synchronized(lock) {
        if (total !in 0..aggregateLimit || !reserve(0, total)) return@synchronized false
        otherBytes = total
        true
    }

    /** One reusable view. Call bind and clear on the serial host. Show must release the old image synchronously. */
    inner class Binding(
        private val worker: Executor,
        private val host: Executor,
        private val show: (I?) -> Unit,
    ) {
        private var ticket: Any? = null
        private var target: Request? = null
        private var held: Entry<I>? = null
        private var detaching = false

        private fun enqueue(executor: Executor, task: Runnable) {
            try {
                executor.execute(task)
            } catch (_: RejectedExecutionException) {
                // Shutdown drops only this delivery. Other waiters may still have live hosts.
            }
        }

        fun clear() {
            if (detaching) return
            synchronized(lock) {
                ticket = null
                target?.let { pending[it]?.remove(this) }
                target = null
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

        fun bind(picture: Picture, box: Size, shader: Boolean = false) {
            if (detaching) return
            clear()
            val request = slotRequest(picture, box, shader)
            val token = Any()
            val start = synchronized(lock) {
                if (distance[picture.id] != 0) return
                target = request
                ticket = token
                revision
            }
            fun active() = ticket === token && revision == start

            // Queue only the lookup. A delayed callback must never hold an uncharged image.
            fun post() {
                enqueue(host) {
                    val entry = synchronized(lock) {
                        if (!active()) return@enqueue
                        retained[request]?.also { it.hosts++ }
                    } ?: return@enqueue
                    held = entry
                    show(entry.value)
                }
            }

            enqueue(worker) {
                if (!synchronized(lock) { active() }) return@enqueue
                load(request)
                synchronized(lock) {
                    if (!active()) return@enqueue
                    if (request !in retained) {
                        pending[request]?.put(this, ::post)
                        return@enqueue
                    }
                }
                post()
            }
        }
    }

    /** Retry a miss on the next bind. An old viewport must never deliver into a new one. */
    fun visibleSlot(picture: Picture, box: Size, shader: Boolean = false): I? {
        val start = synchronized(lock) {
            if (distance[picture.id] != 0) return null
            revision
        }
        val image = slot(picture, box, shader)
        return synchronized(lock) { if (revision == start) image else null }
    }

    private fun slotRequest(picture: Picture, box: Size, shader: Boolean) =
        Request(picture, picture.source.fit(box), null, hardwareAllowed && !shader)

    fun slot(picture: Picture, box: Size, shader: Boolean = false): I? = load(slotRequest(picture, box, shader))

    /** Invoke from the director's decode worker for just the next picture. */
    fun duringTyping(next: Picture, box: Size, shader: Boolean = false) {
        slot(next, box, shader)
    }

    fun viewer(
        picture: Picture,
        screen: Size,
        zoom: Double,
        visible: Tile? = null,
        shader: Boolean = false,
    ): I? {
        require(zoom.isFinite() && zoom > 0)
        if (zoom <= 2) return slot(picture, screen, shader)
        val tile = requireNotNull(visible)
        require(tile.left in 0..(picture.source.width - tile.size.width))
        require(tile.top in 0..(picture.source.height - tile.size.height))
        return load(Request(picture, tile.size, tile, hardwareAllowed && !shader))
    }

    /** A null result can be retried after an in-flight decode or a change in available space. */
    private fun load(request: Request): I? {
        val pixels = request.output.width.toLong() * request.output.height
        if (pixels > limit / 4L) return null
        var charged = pixels * 4L
        var open = true
        synchronized(lock) {
            retained[request]?.let { return it.value }
            if (request in pending || !reserve(charged)) return null
            pending[request] = mutableMapOf()
        }

        // Decoding can block or start other work. Only the accounting transitions share a lock.
        var committed = false
        try {
            val image =
                decode(request) { extra ->
                    synchronized(lock) {
                        if (!open) return@synchronized false
                        open = extra > 0 && reserve(extra)
                        if (open) charged += extra
                        open
                    }
                } ?: return null
            try {
                val actual = allocationBytes(image)
                synchronized(lock) {
                    if (!open || actual !in 1..charged) return null
                    open = false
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
                open = false
                if (!committed) used -= charged
                checkNotNull(pending.remove(request))
            }
            if (committed) waiters.values.forEach { it() }
        }
    }

    /** Called with lock held. Plan the complete eviction before dropping any retained value. */
    private fun reserve(bytes: Long, others: Long = otherBytes): Boolean {
        val available = minOf(limit, aggregateLimit - others)
        if (bytes > available) return false
        var room = available - used
        if (bytes > room) {
            val victims = retained.filterValues { it.hosts == 0 }.keys
                .sortedByDescending { distance[it.picture.id] ?: Int.MAX_VALUE }
            var count = 0
            for (key in victims) {
                if (distance[key.picture.id] == 0) break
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
