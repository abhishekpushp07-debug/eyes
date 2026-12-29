package studio.apps.files.doc

import java.util.concurrent.Executor
import java.util.concurrent.RejectedExecutionException
import kotlin.math.ceil

/** One document and theme. Only recording a detail runs off the viewer thread. */
internal class PageCache(
    private val backend: Backend,
    private val worker: Executor,
    private val viewer: Executor,
    val budget: Long = 12L * 1024 * 1024,
) : AutoCloseable {
    init { require(budget > 0) }

    data class Key(val page: Int, val width: Int, val scaleBucket: Float)
    data class Scan(val width: Int, val height: Int)
    data class Layout(val sheet: Sheet, val bytes: Long, val scan: Scan? = null)
    data class Clip(val left: Int, val top: Int, val right: Int, val bottom: Int)
    data class Request(val area: Clip, val zoom: Float, val decode: Scan?)

    interface Backend {
        fun measure(key: Key): Layout?
        fun record(key: Key, layout: Layout, request: Request): Picture?
    }

    interface Picture {
        val bytes: Long
        /** Page coordinates with recording resolution and crop already compensated. */
        fun replay(zoom: Float, dx: Float, dy: Float)
        fun release()
    }

    private class Entry(val key: Key, val layout: Layout, val base: Picture) {
        @Volatile var requested: Request? = null
        var detail: Picture? = null
    }

    private val pages = LinkedHashMap<Key, Entry>(16, .75f, true)
    private var closed = false
    var bytes = 0L
        private set

    private fun discardDetail(entry: Entry) {
        entry.requested = null
        entry.detail?.let {
            entry.detail = null
            bytes -= it.bytes
            it.release()
        }
    }

    private fun evictOldest() {
        val iterator = pages.values.iterator()
        val old = iterator.next()
        iterator.remove()
        discardDetail(old)
        bytes -= old.layout.bytes + old.base.bytes
        old.base.release()
    }

    private fun request(layout: Layout, clip: Clip, zoom: Float): Request {
        val size = layout.scan?.let { image ->
            fun dimension(span: Int, limit: Int): Int {
                val max = if (zoom > 1f) limit else (limit - 1).coerceAtLeast(1)
                return ceil(span * zoom.toDouble()).toInt().coerceIn(1, max)
            }
            Scan(dimension(clip.right - clip.left, image.width), dimension(clip.bottom - clip.top, image.height))
        }
        return Request(clip, zoom, size)
    }

    /** Prepare outside draw. A miss or oversized page leaves the previous cache intact. */
    fun prepare(page: Int, width: Int, scaleBucket: Float): Key? {
        if (closed || page < 1 || width < 1 || !scaleBucket.isFinite() || scaleBucket <= 0f) return null
        val key = Key(page, width, scaleBucket)
        pages[key]?.let { return it.key }
        val layout = backend.measure(key) ?: return null
        if (layout.bytes !in 0 until budget || layout.sheet.height <= 0) return null
        if (layout.scan != null && (layout.scan.width < 1 || layout.scan.height < 1)) return null
        val area = Clip(0, 0, width, layout.sheet.height)
        val base = backend.record(key, layout, request(layout, area, 1f)) ?: return null
        if (base.bytes !in 1..(budget - layout.bytes)) {
            base.release()
            return null
        }
        val cost = base.bytes + layout.bytes
        while (bytes > budget - cost) evictOldest()
        pages[key] = Entry(key, layout, base)
        bytes += cost
        return key
    }

    /** Call before drawing a changed viewport. Retired results cannot replace a newer tile. */
    fun viewport(key: Key, zoom: Float, visible: Clip) {
        val entry = pages[key] ?: return
        if (entry.key !== key) return
        if (!zoom.isFinite() || zoom <= 2f || visible.left < 0 || visible.top < 0 ||
            visible.right !in 1..key.width || visible.bottom !in 1..entry.layout.sheet.height ||
            visible.left >= visible.right || visible.top >= visible.bottom
        ) {
            discardDetail(entry)
            return
        }
        val job = request(entry.layout, visible, zoom)
        if (entry.requested == job) return
        discardDetail(entry)
        entry.requested = job
        try {
            worker.execute {
                if (entry.requested !== job) return@execute
                val picture = try {
                    backend.record(key, entry.layout, job)
                } catch (_: RuntimeException) {
                    null
                }
                try {
                    viewer.execute { install(entry, job, picture) }
                } catch (_: RejectedExecutionException) {
                    picture?.release()
                }
            }
        } catch (_: RejectedExecutionException) {
            entry.requested = null
        }
    }

    private fun install(entry: Entry, job: Request, picture: Picture?) {
        if (entry.requested !== job) {
            picture?.release()
            return
        }
        val available = budget - entry.layout.bytes - entry.base.bytes
        if (picture == null || picture.bytes !in 1..available) {
            entry.requested = null
            picture?.release()
            return
        }
        while (bytes > budget - picture.bytes) {
            if (pages.values.first() === entry) {
                entry.requested = null
                picture.release()
                return
            }
            evictOldest()
        }
        bytes += picture.bytes
        entry.detail = picture
    }

    /** Keys are retained between frames. No scheduling, measurement or transform allocation. */
    fun draw(key: Key, zoom: Float, dx: Float, dy: Float): Boolean {
        if (!zoom.isFinite() || zoom <= 0f || !dx.isFinite() || !dy.isFinite()) return false
        val entry = pages[key] ?: return false
        if (entry.key !== key) return false
        val requested = entry.requested
        val detail = if (requested != null && requested.zoom == zoom) entry.detail else null
        (detail ?: entry.base).replay(zoom, dx, dy)
        return true
    }

    override fun close() {
        closed = true
        while (pages.isNotEmpty()) evictOldest()
    }
}
