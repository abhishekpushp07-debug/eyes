package studio.media.image

import studio.media.image.SizedDecode.Picture
import studio.media.image.SizedDecode.Raster
import studio.media.image.SizedDecode.Request
import studio.media.image.SizedDecode.Size
import studio.media.image.SizedDecode.Tile
import studio.platform.device.DeviceTier

/** One P36.17 cache per base tier. Its reservations include pending reads and decoded backing bytes. */
internal class TierBuckets<I : Any>(
    baseTier: DeviceTier,
    aggregateLimit: Long,
    hardwareAllowed: Boolean,
    inspectRaster: (I) -> Raster,
    allocationBytes: (I) -> Long,
    discard: (I) -> Unit,
    decode: (Request, (Long) -> Boolean) -> I?,
) {
    enum class Slot { ListThumbnail, Bubble, ViewerRest, Backdrop }

    data class Limits(
        val thumbnail: Int,
        val bubble: Int,
        val rest: Int,
        val tile: Int,
        val backdrop: Int,
        val cacheBytes: Long,
    ) {
        fun longSide(slot: Slot): Int = when (slot) {
            Slot.ListThumbnail -> thumbnail
            Slot.Bubble -> bubble
            Slot.ViewerRest -> rest
            Slot.Backdrop -> backdrop
        }
    }

    val limits = when (baseTier) {
        DeviceTier.Lite -> Limits(128, 512, 1024, 256, 768, 12L * MIB)
        DeviceTier.Floor -> Limits(160, 768, 1536, 384, 1024, 24L * MIB)
        DeviceTier.Mid -> Limits(192, 1024, 2048, 512, 1536, 48L * MIB)
        DeviceTier.Reference -> Limits(256, 1280, 2560, 512, 2048, 80L * MIB)
    }

    private class Decoded<I>(val image: I, val backingLimit: Long)

    // Both charges enter H once. Only ordinary decoder growth can increase the backing allowance.
    private class Growth(var backingLimit: Long, val reserve: (Long) -> Boolean) : (Long) -> Boolean {
        override fun invoke(extra: Long): Boolean {
            if (!reserve(extra)) return false
            backingLimit += extra
            return true
        }
    }

    private val cache = SizedDecode<Decoded<I>>(
        limits.cacheBytes, hardwareAllowed,
        { value -> allocationBytes(value.image).takeIf { it <= value.backingLimit } ?: 0L },
        aggregateLimit, { discard(it.image) }, { inspectRaster(it.image) },
    ) { request, reserve ->
        val growth = Growth(request.output.width.toLong() * request.output.height * 4L, reserve)
        decode(request, growth)?.let { Decoded(it, growth.backingLimit) }
    }

    val accountedBytes: Long get() = cache.accountedBytes
    val peakBytes: Long get() = cache.peakBytes

    fun viewport(distances: Map<String, Int>) = cache.viewport(distances)
    fun tryOtherBytes(total: Long): Boolean = cache.tryOtherBytes(total)

    /** Pass physical bounds, already scaled once for P47.03. Keep the full indexed picture as source. */
    fun load(picture: Picture, slot: Slot, bounds: Size, shader: Boolean = false): I? {
        val cap = limits.longSide(slot)
        val box = Size(minOf(bounds.width, cap), minOf(bounds.height, cap))
        return cache.slot(picture, box, shader)?.image
    }

    /** Above the P36.17 threshold use a clipped, source-coordinate tile, never a full-size decode. */
    fun zoomTile(picture: Picture, zoom: Double, column: Int, row: Int, shader: Boolean = false): I? {
        require(zoom.isFinite() && zoom > 2.0)
        val edge = limits.tile
        val left = column.toLong() * edge
        val top = row.toLong() * edge
        val size = picture.source
        require(left in 0L until size.width.toLong() && top in 0L until size.height.toLong())
        val target = Size(minOf(edge, size.width - left.toInt()), minOf(edge, size.height - top.toInt()))
        val tile = Tile(left.toInt(), top.toInt(), target)
        return cache.viewer(picture, target, zoom, tile, shader)?.image
    }

    companion object {
        private const val MIB = 1024L * 1024L

        /** Reserve the verification copy. The host already charges the original buffer to its own pool. */
        fun <I : Any> packedDecode(
            sourceBytes: (Picture) -> Long?,
            read: (Picture) -> ByteArray?,
            decode: (ByteArray, Request, (Long) -> Boolean) -> I?,
        ): (Request, (Long) -> Boolean) -> I? = packed@{ request, grow ->
            val picture = request.picture
            if (picture.hash == null) return@packed null
            val length = sourceBytes(picture) ?: return@packed null
            if (length !in 1L..Int.MAX_VALUE.toLong() || grow !is Growth || !grow.reserve(length)) return@packed null
            val checked = SizedDecode.verifiedDecode({ item ->
                read(item)?.takeIf { it.size.toLong() == length }
            }, decode)
            checked(request, grow)
        }
    }
}
