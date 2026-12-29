package studio.media.image

import java.util.LinkedHashMap

/** One cache per pack revision. Bind, deliver and draw on the same serial host. */
public class PreviewFirst<I : Any>(
    private val decodePreview: (ByteArray, Int, Int) -> IntArray,
    private val capacity: Int = 64,
) {
    init {
        require(capacity > 0)
    }

    /** Read-only, row-major, opaque RRGGBBAA pixels. */
    public class Raster internal constructor(
        public val width: Int,
        public val height: Int,
        private val pixels: IntArray,
    ) {
        public operator fun get(index: Int): Int = pixels[index]
    }

    private class Entry(val bytes: ByteArray, val raster: Raster)

    private val cache = LinkedHashMap<String, Entry>(16, 0.75f, true)

    /** One drawing destination. The host uses its normal placeholder and unavailable treatments. */
    public class Frame<I : Any> internal constructor(
        public val assetId: String,
        public val width: Int,
        public val height: Int,
        public val preview: Raster?,
        public val image: I?,
        public val imageAlpha: Float,
        public val broken: Boolean,
        public val placeholder: Boolean,
    )

    /** Keep a distinct slot per bind so an old callback cannot change a recycled row. */
    public class Slot<I : Any> internal constructor(
        private val assetId: String,
        private val width: Int,
        private val height: Int,
        private var preview: Raster?,
        private val placeholder: Boolean,
        private var broken: Boolean,
    ) {
        private var image: I? = null
        private var readyAt = 0L

        /** Deliver null for a failed full decode. Only the first accepted failure needs reporting. */
        public fun complete(image: I?, nowMs: Long): Boolean {
            if (placeholder || broken || this.image != null) return false
            this.image = image
            broken = image == null
            readyAt = nowMs
            return true
        }

        /** Use a monotonic millisecond clock. Finishing or skipping the fade releases the slot's preview. */
        public fun frame(nowMs: Long, reduceMotion: Boolean = false): Frame<I> {
            val alpha = when {
                image == null -> 0f
                reduceMotion || preview == null -> 1f
                else -> (nowMs - readyAt).coerceIn(0, 120) / 120f
            }
            if (alpha == 1f) preview = null
            return Frame(assetId, width, height, preview, image, alpha, broken, placeholder)
        }
    }

    /** Bind before queuing the full decode. Index dimensions reserve the aspect even on a cache miss. */
    public fun bind(
        assetId: String,
        width: Int,
        height: Int,
        preview: ByteArray?,
        placeholder: Boolean = false,
    ): Slot<I> {
        if (width !in 1..2048 || height !in 1..2048) {
            return Slot(assetId, 1, 1, null, placeholder, !placeholder)
        }
        val raster = if (placeholder || preview?.size != 28) null else thumbnail(assetId, width, height, preview)
        return Slot(assetId, width, height, raster, placeholder, false)
    }

    private fun thumbnail(id: String, width: Int, height: Int, bytes: ByteArray): Raster? {
        val side = maxOf(width, height, 16)
        val w = maxOf(1, (16 * width + side / 2) / side)
        val h = maxOf(1, (16 * height + side / 2) / side)
        val cached = cache[id]
        if (cached != null && cached.raster.width == w && cached.raster.height == h &&
            cached.bytes.contentEquals(bytes)
        ) return cached.raster

        val pixels = try {
            decodePreview(bytes, w, h)
        } catch (_: IllegalArgumentException) {
            return null
        }
        if (pixels.size != w * h) return null
        val raster = Raster(w, h, pixels)
        cache[id] = Entry(bytes.copyOf(), raster)
        if (cache.size > capacity) cache.remove(cache.keys.first())
        return raster
    }
}
