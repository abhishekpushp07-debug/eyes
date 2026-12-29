package studio.apps.files.doc

import java.util.concurrent.Executor
import java.util.concurrent.RejectedExecutionException
import kotlin.math.ceil
import kotlin.math.floor
import studio.apps.files.scan.Region
import studio.apps.files.scan.ScanPage
import studio.script.model.ir.Document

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
    data class Layout(
        val sheet: Sheet, val bytes: Long, val scan: Scan? = null,
        val image: String? = null, val measured: PageLayout? = null,
    )
    data class Clip(val left: Int, val top: Int, val right: Int, val bottom: Int)
    data class Request(val area: Clip, val zoom: Float, val decode: Scan?) {
        @Volatile internal var undelivered = false
    }

    interface Backend {
        fun measure(key: Key, sibling: Layout?): Layout?
        fun record(key: Key, layout: Layout, request: Request): Picture?
    }

    /** Snapshot only image identities. Selection and the live dispatcher stay on the viewer thread. */
    class DocumentPages(
        val document: Document,
        private val templates: TemplateLayout,
        scans: List<ScanPage>,
        private val dimensions: (String) -> Scan?,
        private val retainedBytes: (PageLayout) -> Long,
        private val recordSheet: (Key, Sheet, Request) -> Picture?,
        private val recordScan: (String, Clip, Request) -> Picture?,
    ) : Backend {
        private val images = scans.associate {
            require(it.transcript.fallback === document)
            it.transcript.page to it.image
        }.also { require(it.size == scans.size) }

        override fun measure(key: Key, sibling: Layout?): Layout? {
            if (key.page > document.pages.size) return null
            val image = images[key.page]
            if (image != null) {
                val size = dimensions(image) ?: return null
                if (size.width <= 0 || size.height <= 0 || (size.width == 1 && size.height == 1)) return null
                val height = (size.height.toLong() * key.width + size.width - 1) / size.width
                if (height > Int.MAX_VALUE) return null
                val sheet = Sheet(null, height.toInt(), emptyList())
                return Layout(sheet, retainedBytes(PageLayout(key.width, listOf(sheet))), size, image)
            }
            val measured = sibling?.measured ?: templates.measure(document, key.width, key.scaleBucket)
            if (measured.width != key.width || measured.sheets.size != document.pages.size) return null
            val bytes = sibling?.bytes ?: retainedBytes(measured)
            return Layout(measured.sheets[key.page - 1], bytes, measured = measured)
        }

        override fun record(key: Key, layout: Layout, request: Request): Picture? {
            val area = request.area
            val size = layout.scan
            if (size == null) {
                val sheet = layout.sheet
                val visible = if (request.zoom == 1f) sheet else sheet.copy(lines = sheet.lines.filter {
                    it.top < area.bottom && it.top.toLong() + it.height > area.top
                })
                return recordSheet(key, visible, request)
            }
            // Round source edges outwards. A small crop never needs a whole-image decode.
            fun edge(x: Int, span: Int, source: Int, up: Boolean = false): Int =
                ((x.toLong() * source + if (up) span - 1 else 0) / span).toInt()
            val height = layout.sheet.height
            val crop = Clip(
                edge(area.left, key.width, size.width), edge(area.top, height, size.height),
                edge(area.right, key.width, size.width, true), edge(area.bottom, height, size.height, true),
            )
            val target = request.decode ?: return null
            val decode = Scan(minOf(target.width, crop.right - crop.left), minOf(target.height, crop.bottom - crop.top))
            return recordScan(layout.image ?: return null, crop, request.copy(decode = decode))
        }
    }

    interface Picture {
        val bytes: Long
        /** Page coordinates with recording resolution and crop already compensated. */
        fun replay(zoom: Float, dx: Float, dy: Float)
        fun release()
    }

    private class Charge { var users = 0 }

    private class Entry(val key: Key, val layout: Layout, val base: Picture, val charge: Charge) {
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
        bytes -= old.base.bytes
        if (--old.charge.users == 0) bytes -= old.layout.bytes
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
        val sibling = pages.values.firstOrNull {
            it.layout.measured != null && it.key.width == width && it.key.scaleBucket == scaleBucket
        }
        val layout = backend.measure(key, sibling?.layout) ?: return null
        if (layout.bytes !in 0 until budget || layout.sheet.height <= 0) return null
        if (layout.scan != null && (layout.scan.width < 1 || layout.scan.height < 1)) return null
        val area = Clip(0, 0, width, layout.sheet.height)
        val base = backend.record(key, layout, request(layout, area, 1f)) ?: return null
        if (closed || base.bytes !in 1..(budget - layout.bytes)) {
            base.release()
            return null
        }
        // Pin the shared layout before evicting. Its previous last user may be the LRU page.
        val charge = if (sibling != null && layout.measured === sibling.layout.measured) sibling.charge else Charge()
        val cost = base.bytes + if (charge.users++ == 0) layout.bytes else 0L
        while (bytes > budget - cost) evictOldest()
        pages[key] = Entry(key, layout, base, charge)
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
        val pending = entry.requested
        if (pending == job && !pending.undelivered) return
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
                    job.undelivered = true
                    picture?.release()
                }
            }
        } catch (_: RejectedExecutionException) {
            entry.requested = null
        }
    }

    /** Compute overlay geometry on selection change. Draw it after replay under the same transform. */
    fun outline(key: Key, page: ScanPage, words: Region? = null): Clip? {
        val document = (backend as? DocumentPages)?.document ?: return null
        if (page.transcript.fallback !== document || page.transcript.page != key.page) return null
        val entry = pages[key] ?: return null
        if (entry.key !== key || entry.layout.image != page.image) return null
        val sheet = entry.layout.sheet
        if (page.image == null) {
            if (words != null) return null
            val source = page.selected?.line ?: return null
            val box = sheet.lines.firstOrNull { it.source == source } ?: return null
            val left = box.slots.minOf { it.left }
            val right = box.slots.maxOf { it.left + it.width }
            return Clip(floor(left).toInt(), box.top, ceil(right).toInt().coerceAtMost(key.width), box.top + box.height)
        }
        val line = page.outline ?: return null
        val box = words ?: line
        if (words != null && (page.selected == null || !box.valid() || box.left < line.left || box.right > line.right ||
                box.top < line.top || box.bottom > line.bottom)) return null
        return Clip(
            floor(box.left * key.width).toInt(), floor(box.top * sheet.height).toInt(),
            ceil(box.right * key.width).toInt(), ceil(box.bottom * sheet.height).toInt(),
        )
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
