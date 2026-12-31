package studio.apps.files.doc

public enum class PageLimit(public val count: Int) {
    Lite(1), Floor(3), Mid(5), Reference(7),
}

/** One document at one layout width and scale bucket. Update on the serial owner, outside draw. */
public class PageBudget<T : Any>(
    limit: PageLimit,
    heightsPx: IntArray,
    byteCeiling: Long,
    private val admit: (Long, () -> Unit) -> Boolean,
    private val sizeOf: (T) -> Long,
    private val release: (T) -> Unit,
    private val beforeRefund: () -> Unit,
) {
    /** Standalone caches without a process budget. Registered caches must supply the sampling hook. */
    public constructor(
        limit: PageLimit,
        heightsPx: IntArray,
        byteCeiling: Long,
        admit: (Long, () -> Unit) -> Boolean,
        sizeOf: (T) -> Long,
        release: (T) -> Unit,
    ) : this(limit, heightsPx, byteCeiling, admit, sizeOf, release, {})

    private val capacity = minOf(limit.count, heightsPx.size)
    private val ceiling = minOf(byteCeiling, 12_000_000L)
    private val offsets = LongArray(heightsPx.size + 1)
    private val pages = linkedMapOf<Int, T>()
    private var visible = IntRange.EMPTY
    private var charged = 0L

    init {
        require(byteCeiling >= 0)
        for (i in heightsPx.indices) {
            require(heightsPx[i] > 0)
            offsets[i + 1] = offsets[i] + heightsPx[i]
        }
    }

    public val extentPx: Long get() = offsets.last()
    public fun topPx(page: Int): Long = offsets[page]
    public fun bytes(): Long = charged
    public operator fun get(page: Int): T? = pages[page]

    /** Detach old displays first. A missing recording uses the ordinary 2D path. */
    public fun viewport(visiblePages: IntRange, quote: (Int) -> Long, record: (Int) -> T?) {
        require(!visiblePages.isEmpty() && visiblePages.first >= 0 && visiblePages.last < offsets.lastIndex)
        visible = visiblePages
        val spare = (capacity - (visible.last - visible.first + 1)).coerceAtLeast(0)
        val start = (visible.first - spare / 2).coerceIn(0, offsets.lastIndex - capacity)
        val window = start until start + capacity
        for (page in pages.keys.toList()) if (page !in window) drop(page)
        for (page in window) {
            if (page !in visible) continue
            val hit = pages.remove(page)
            if (hit != null) pages[page] = hit else load(page, quote(page), record)
        }
        for (page in window) {
            if (page !in visible && page !in pages) load(page, quote(page), record)
        }
    }

    private fun load(page: Int, reserved: Long, record: (Int) -> T?) {
        if (reserved !in 1L..ceiling) return
        if (page in visible) trim(ceiling - reserved)
        if (charged > ceiling - reserved) return
        val admitted = admit(reserved) {
            charged += reserved
            var retained = 0L
            try {
                val value = record(page) ?: return@admit
                val actual = sizeOf(value)
                if (actual in 1L..reserved) {
                    pages[page] = value
                    retained = actual
                } else {
                    release(value)
                }
            } finally {
                charged -= reserved - retained
            }
        }
        check(admitted || page !in pages) { "A denied allocation must not run" }
    }

    private fun drop(page: Int) {
        val value = pages[page] ?: return
        beforeRefund()
        pages.remove(page)
        val bytes = sizeOf(value)
        release(value)
        charged -= bytes
    }

    public fun trim(toBytes: Long) {
        require(toBytes >= 0)
        for (page in pages.keys.toList()) {
            if (charged <= toBytes) break
            if (page !in visible) drop(page)
        }
    }

    public fun close() {
        visible = IntRange.EMPTY
        trim(0)
    }
}

/** Half-open source pixels for the shared image decoder. Null keeps the sized preview. */
public data class ScanRegion(public val left: Int, public val top: Int, public val right: Int, public val bottom: Int)

public fun scanRegion(
    sourceWidth: Int,
    sourceHeight: Int,
    focusX: Int,
    focusY: Int,
    viewportWidth: Int,
    viewportHeight: Int,
    zoom: Double,
    loupe: Boolean,
): ScanRegion? {
    if (focusX !in 0 until sourceWidth || focusY !in 0 until sourceHeight) return null
    if (viewportWidth <= 0 || viewportHeight <= 0 || !zoom.isFinite() || zoom < 1.0) return null
    val scale = if (loupe) zoom * 2 else zoom
    val width = (viewportWidth / scale).toInt().coerceAtLeast(1)
    val height = (viewportHeight / scale).toInt().coerceAtLeast(1)
    val left = focusX - width / 2
    val top = focusY - height / 2
    val right = minOf(sourceWidth.toLong(), left.toLong() + width).toInt()
    val bottom = minOf(sourceHeight.toLong(), top.toLong() + height).toInt()
    if (left <= 0 && top <= 0 && right == sourceWidth && bottom == sourceHeight) return null
    return ScanRegion(maxOf(0, left), maxOf(0, top), right, bottom)
}
