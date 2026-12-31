package studio.media

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.kernel.Hash
import studio.media.image.SizedDecode
import studio.media.image.SizedDecode.Picture
import studio.media.image.SizedDecode.Raster
import studio.media.image.SizedDecode.Request
import studio.media.image.SizedDecode.Size
import studio.media.image.SizedDecode.Tile
import studio.media.image.TierBuckets
import studio.media.image.TierBuckets.Slot
import studio.platform.device.DeviceTier
import java.io.IOException
import java.util.concurrent.Executor
import kotlin.math.abs

internal class TierBucketsTest {
    private class Image(
        val read: Request,
        val size: Size = read.output,
        val bytes: Long = size.width.toLong() * size.height * 4,
        val hardware: Boolean = false,
    ) {
        fun raster() = Raster(size.width, size.height, hardware)
    }

    private val large = Size(8192, 6144)
    private val square = Size(4096, 4096)
    private val reads = mutableListOf<Request>()
    private val discarded = mutableListOf<Image>()

    private fun cache(
        tier: DeviceTier = DeviceTier.Lite,
        aggregate: Long = Long.MAX_VALUE,
        read: (Request, (Long) -> Boolean) -> Image? = { request, _ -> Image(request) },
    ) = TierBuckets(tier, aggregate, true, Image::raster, Image::bytes, discarded::add) { request, grow ->
        reads.add(request)
        read(request, grow)
    }

    @Test fun streamReservesOnceAtEqualityAndRefusesOneExtraPeerByteBeforeOpening() {
        val size = Size(8, 8)
        val sibling = Picture("visible", size)
        val bytes = ByteArray(257) { it.toByte() }
        val picture = Picture("pack://sample/image", size, Hash.sha256(bytes))
        for (tier in DeviceTier.entries) {
            var opens = 0
            var calls = 0
            lateinit var buckets: TierBuckets<Image>
            val stream = SizedDecode.streamDecode({ uri ->
                assertEquals(picture.uri, uri)
                SizedDecode.Source(picture, 257) {
                    opens++
                    assertEquals(769L, buckets.accountedBytes)
                    bytes.inputStream()
                }
            }) { checked, request, _ ->
                calls++
                assertNotSame(bytes, checked)
                assertArrayEquals(bytes, checked)
                assertFalse(buckets.tryOtherBytes(258))
                Image(request)
            }
            buckets = cache(tier, 1026) { request, grow ->
                if (request.picture == sibling) Image(request) else stream(request, grow)
            }
            buckets.viewport(mapOf(sibling.id to 0, picture.id to 0))
            fun load(item: Picture) = buckets.load(item, Slot.Bubble, size)
            assertTrue(buckets.tryOtherBytes(258))
            val pinned = checkNotNull(load(sibling))
            assertNull(load(picture))
            assertEquals(0, opens)
            assertTrue(buckets.tryOtherBytes(257))
            val held = checkNotNull(load(picture))
            assertSame(held, load(picture))
            assertSame(pinned, load(sibling))
            assertEquals(1, opens)
            assertEquals(1, calls)
            assertEquals(769L, buckets.peakBytes)
            assertEquals(512L, buckets.accountedBytes)
            assertFalse(buckets.tryOtherBytes(515))
            buckets.viewport(emptyMap())
            assertTrue(buckets.tryOtherBytes(1026))
            assertEquals(0L, buckets.accountedBytes)
        }
    }

    @Test fun oneRequestCannotReserveAnArrayThenOpenAnotherSourceWithSpareBudget() {
        val bytes = ByteArray(32)
        val picture = Picture("pack://sample/one", Size(8, 8), Hash.sha256(bytes))
        var opens = 0
        val stream = SizedDecode.streamDecode({
            SizedDecode.Source(picture, 32) { opens++; bytes.inputStream() }
        }) { _, request, _ -> Image(request) }
        val buckets = cache(aggregate = 512, read = TierBuckets.packedDecode({ 32L }, { bytes }) { _, request, grow ->
            assertNull(stream(request, grow))
            Image(request)
        })
        assertTrue(buckets.tryOtherBytes(32))
        checkNotNull(buckets.load(picture, Slot.Bubble, picture.source))
        assertEquals(0, opens)
        assertEquals(288L, buckets.peakBytes)
        assertEquals(256L, buckets.accountedBytes)
    }

    @Test fun packedAndStreamRejectOversizeShortAndCorruptDataBeforeCodec() {
        val raw = ByteArray(450_000)
        val picture = Picture("pack://sample/cap", Size(8, 8), Hash.sha256(raw))
        for (packed in listOf(false, true)) {
            var length = 450_001L
            var payload = raw.copyOf(1)
            var opens = 0
            var calls = 0
            fun open(): ByteArray {
                opens++
                return payload
            }
            val codec: (ByteArray, Request, (Long) -> Boolean) -> Image = { _, request, _ ->
                calls++
                Image(request)
            }
            val adapter = if (packed) TierBuckets.packedDecode({ length }, { open() }, codec)
            else SizedDecode.streamDecode({ SizedDecode.Source(picture, length) { open().inputStream() } }, codec)
            val buckets = cache(aggregate = 900_257, read = adapter)
            assertTrue(buckets.tryOtherBytes(450_000))
            fun load() = buckets.load(picture, Slot.Bubble, picture.source)
            assertNull(load())
            assertEquals(0, opens)
            length = 450_000
            assertNull(load())
            payload = raw.copyOf().also { it[0]++ }
            assertNull(load())
            assertEquals(0, calls)
            assertEquals(0L, buckets.accountedBytes)
            payload = raw
            checkNotNull(load())
            assertEquals(3, opens)
            assertEquals(1, calls)
            assertEquals(450_256L, buckets.peakBytes)
            assertTrue(buckets.tryOtherBytes(900_257))
            assertEquals(0L, buckets.accountedBytes)
        }
    }

    @Test fun wrongPackedBytesRefundTheLiteSlotBeforeAMatchingRetry() {
        val expected = byteArrayOf(1, 2, 3)
        val source = byteArrayOf(1, 2, 4)
        val picture = Picture("pack://sample/photo", square, Hash.sha256(expected))
        var decodes = 0
        val buckets = cache(aggregate = 4_194_310L, read = TierBuckets.packedDecode({ 3L }, { requested ->
            assertEquals(picture, requested)
            source
        }) { bytes, request, _ ->
            decodes++
            assertNotSame(source, bytes)
            source.fill(0)
            assertArrayEquals(expected, bytes)
            assertEquals(Size(1024, 1024), request.output)
            Image(request)
        })
        assertTrue(buckets.tryOtherBytes(source.size.toLong()))
        buckets.viewport(mapOf(picture.id to 0))
        fun load() = buckets.load(picture, Slot.ViewerRest, square)
        assertNull(load())
        assertEquals(0, decodes)
        assertEquals(0L, buckets.accountedBytes)
        expected.copyInto(source)
        val retry = checkNotNull(load())
        assertSame(retry, load())
        assertEquals(2, reads.size)
        assertEquals(1, decodes)
        assertEquals(4_194_304L, buckets.accountedBytes)
        assertEquals(4_194_307L, buckets.peakBytes)
    }

    @Test fun packedCopyNeedsItsOwnReservationAndAnExactLengthBeforeVerification() {
        val source = ByteArray(1024) { it.toByte() }
        val picture = Picture("pack://sample/small", Size(8, 8), Hash.sha256(source))
        var length: Long? = 1024L
        var opens = 0
        var decodes = 0
        lateinit var buckets: TierBuckets<Image>
        buckets = cache(aggregate = 2304L, read = TierBuckets.packedDecode({ length }, {
            opens++
            source
        }) { bytes, request, _ ->
            decodes++
            assertEquals(1280L, buckets.accountedBytes)
            assertNotSame(source, bytes)
            Image(request)
        })
        fun load() = buckets.load(picture, Slot.Bubble, picture.source)
        assertTrue(buckets.tryOtherBytes(1025L))
        assertNull(load())
        assertEquals(0, opens)
        assertEquals(0L, buckets.accountedBytes)
        assertTrue(buckets.tryOtherBytes(1024L))
        for (invalid in listOf(null, -1L, 0L, Int.MAX_VALUE + 1L)) {
            length = invalid
            assertNull(load())
        }
        assertEquals(0, opens)
        length = 1023L
        assertNull(load())
        assertEquals(1, opens)
        assertEquals(0, decodes)
        assertEquals(0L, buckets.accountedBytes)
        length = 1024L
        val held = checkNotNull(load())
        assertSame(held, load())
        assertEquals(2, opens)
        assertEquals(1, decodes)
        assertEquals(1280L, buckets.peakBytes)
        assertEquals(256L, buckets.accountedBytes)
    }

    @Test fun packedCopyCannotPayForUndeclaredBacking() {
        val source = ByteArray(1024)
        val picture = Picture("pack://sample/small", Size(8, 8), Hash.sha256(source))
        for (extra in listOf(0L, 31L, 32L, 33L)) {
            val budget = 2304L + minOf(extra, 32L)
            val rejected = discarded.size
            var attempts = 0
            lateinit var late: (Long) -> Boolean
            val buckets = cache(aggregate = budget, read = TierBuckets.packedDecode({ 1024L }, { source }) {
                _, request, grow ->
                attempts++
                late = grow
                if (attempts == 1 && extra > 0L) {
                    assertTrue(grow(16L))
                    assertEquals(extra <= 32L, grow(extra - 16L))
                }
                Image(request, bytes = if (attempts == 1 && extra <= 32L) 288L else 256L)
            })
            assertTrue(buckets.tryOtherBytes(1024L))
            buckets.viewport(mapOf(picture.id to 0))
            fun load() = buckets.load(picture, Slot.Bubble, picture.source)
            val first = load()
            assertFalse(late(1L))
            if (extra != 32L) {
                assertNull("extra=$extra", first)
                assertEquals(0L, buckets.accountedBytes)
                assertEquals(rejected + 1, discarded.size)
            }
            val held = checkNotNull(load())
            assertSame(held, load())
            assertEquals(if (extra == 32L) 1 else 2, attempts)
            assertEquals(if (extra == 32L) 288L else 256L, buckets.accountedBytes)
            assertEquals(1280L + if (extra == 33L) 16L else extra, buckets.peakBytes)
            assertFalse(buckets.tryOtherBytes(budget))
            buckets.viewport(emptyMap())
            assertTrue(buckets.tryOtherBytes(budget))
            assertEquals(0L, buckets.accountedBytes)
        }
    }

    @Test fun backdropPreservesSourceAndUsesOneScaleBeforeSlotCap() {
        val cache = cache()
        val picture = Picture("a", Size(1280, 720))
        val half = checkNotNull(cache.load(picture, Slot.Backdrop, Size(640, 360))).read
        assertEquals(picture, half.picture)
        assertNull(half.tile)
        assertEquals(Size(640, 360), half.output)
        val capped = checkNotNull(cache.load(Picture("b", large), Slot.Backdrop, Size(4096, 3072))).read
        assertEquals(large, capped.picture.source)
        assertEquals(Size(768, 576), capped.output)
        assertEquals(Size(160, 90), cache.load(picture, Slot.Backdrop, Size(160, 90))?.size)
    }

    @Test fun allTiersLimitEverySlotBeforeDecodingAndKeepShaderReadsSoftware() {
        val expected = listOf(
            listOf(128, 512, 1024, 768, 256, 12),
            listOf(160, 768, 1536, 1024, 384, 24),
            listOf(192, 1024, 2048, 1536, 512, 48),
            listOf(256, 1280, 2560, 2048, 512, 80),
        )
        val huge = Size(Int.MAX_VALUE, Int.MAX_VALUE)
        for ((tier, row) in DeviceTier.entries.zip(expected)) {
            val cache = cache(tier)
            val picture = Picture("a", huge)
            for ((slot, cap) in Slot.entries.zip(row)) {
                val read = checkNotNull(cache.load(picture, slot, huge, shader = true)).read
                assertEquals(Size(cap, cap), read.output)
                assertFalse(read.hardware)
            }
            val zoom = checkNotNull(cache.zoomTile(picture, 3.0, 1, 1)).read
            assertEquals(Size(row[4], row[4]), zoom.output)
            assertTrue(zoom.hardware)
            assertEquals(row[5] * 1024L * 1024L, cache.limits.cacheBytes)
        }
    }

    @Test fun zoomClipsLastTileAndRejectsOutOfRangeCoordinatesBeforeReading() {
        val cache = cache()
        val picture = Picture("edge", Size(1031, 769))
        val read = checkNotNull(cache.zoomTile(picture, 3.0, 4, 3)).read
        assertEquals(Tile(1024, 768, Size(7, 1)), read.tile)
        assertEquals(Size(7, 1), read.output)
        for (x in listOf(-1, 5, Int.MAX_VALUE)) {
            assertThrows(IllegalArgumentException::class.java) { cache.zoomTile(picture, 3.0, x, 0) }
        }
        for (zoom in listOf(Double.NaN, Double.POSITIVE_INFINITY, 2.0)) {
            assertThrows(IllegalArgumentException::class.java) { cache.zoomTile(picture, zoom, 0, 0) }
        }
        assertEquals(1, reads.size)
    }

    @Test fun fiveThousandLiteVisitsStayWithinCeilingAndKeepVisiblePictures() {
        val cache = cache()
        val pictures = List(200) { Picture(it.toString(), square) }
        repeat(5000) { index ->
            val position = index % pictures.size
            cache.viewport((position - 1..position + 1).associate { it.toString() to abs(it - position) })
            val here = pictures[position]
            val held = checkNotNull(cache.load(here, Slot.ViewerRest, square))
            checkNotNull(cache.load(pictures[(position + 1) % pictures.size], Slot.Bubble, large))
            assertSame(held, cache.load(here, Slot.ViewerRest, square))
            assertTrue(cache.accountedBytes <= cache.limits.cacheBytes)
        }
        assertTrue(reads.size >= 5000)
        assertTrue(reads.all { it.output.width <= 1024 && it.output.height <= 1024 })
        assertTrue(cache.peakBytes <= cache.limits.cacheBytes)
    }

    @Test fun farthestGoesFirstAndAllVisibleRefusesWithoutAnotherRead() {
        val cache = cache()
        fun load(id: String) = cache.load(Picture(id, square), Slot.ViewerRest, square)
        cache.viewport(mapOf("a" to 0, "b" to 1, "c" to 9, "d" to 0))
        val a = checkNotNull(load("a"))
        val b = checkNotNull(load("b"))
        val c = checkNotNull(load("c"))
        checkNotNull(load("d"))
        assertSame(a, load("a"))
        assertSame(b, load("b"))
        cache.viewport(mapOf("a" to 0, "b" to 0, "d" to 0))
        assertNull(load("c"))
        assertEquals(4, reads.size)
        cache.viewport(mapOf("a" to 0, "b" to 0, "d" to 5))
        assertNotSame(c, checkNotNull(load("c")))
        assertSame(a, load("a"))
        assertSame(b, load("b"))
    }

    @Test fun exactFitAndOverBudgetProposalsRespectOtherPools() {
        val picture = Picture("fit", Size(192, 160))
        for (excess in listOf(0L, 1L, 2304L, 6400L)) {
            val cache = cache(aggregate = 122880L)
            assertTrue(cache.tryOtherBytes(excess))
            val value = cache.load(picture, Slot.Bubble, large)
            assertEquals(excess == 0L, value != null)
            assertEquals(if (excess == 0L) 122880L else 0L, cache.accountedBytes)
        }
        assertEquals(1, reads.size)
    }

    @Test fun retiredBubbleCannotEscapeOrPinTheNewViewport() = replaceDuringRead(tile = false)

    @Test fun retiredClippedTileCannotEscapeOrPinTheNewViewport() = replaceDuringRead(tile = true)

    private fun replaceDuringRead(tile: Boolean) {
        val photo = Picture("photo", Size(264, 264))
        val visible = mapOf(photo.id to 0)
        val box = Size(8, 8)
        lateinit var buckets: TierBuckets<Image>
        buckets = cache(aggregate = 320) { request, grow ->
            assertEquals(box, request.output)
            assertTrue(grow(64))
            if (reads.size == 1) {
                buckets.viewport(emptyMap())
                buckets.viewport(visible)
            }
            Image(request, bytes = 288)
        }
        fun read() = if (tile) buckets.zoomTile(photo, 3.0, 1, 1) else buckets.load(photo, Slot.Bubble, box)
        buckets.viewport(visible)
        val stale = read()
        assertEquals(288L, buckets.accountedBytes)
        assertTrue(buckets.tryOtherBytes(32))
        val released = buckets.tryOtherBytes(33)
        assertNull("Retired read escaped, backing released = $released", stale)
        assertTrue(released)
        assertEquals(0L, buckets.accountedBytes)

        assertTrue(buckets.tryOtherBytes(0))
        val current = checkNotNull(read())
        assertTrue(buckets.tryOtherBytes(32))
        assertFalse(buckets.tryOtherBytes(33))
        assertSame(current, read())
        assertEquals(2, reads.size)
        assertEquals(320L, buckets.peakBytes)
        buckets.viewport(emptyMap())
        assertTrue(buckets.tryOtherBytes(320))
        assertEquals(0L, buckets.accountedBytes)
    }

    @Test fun hardwareOnShaderAndShortClippedTileAreDiscardedAndCanRetry() {
        val picture = Picture("edge", Size(1031, 769))
        val cache = cache { request, _ ->
            when (reads.size) {
                1 -> Image(request, hardware = true)
                3 -> Image(request, size = Size(6, 1))
                else -> Image(request)
            }
        }
        fun load() = cache.load(picture, Slot.Bubble, Size(64, 64), shader = true)
        fun tile() = cache.zoomTile(picture, 3.0, 4, 3)
        assertNull(load())
        assertFalse(reads.single().hardware)
        assertEquals(0L, cache.accountedBytes)
        val software = checkNotNull(load())
        assertSame(software, load())
        assertNull(tile())
        assertEquals(software.bytes, cache.accountedBytes)
        val clipped = checkNotNull(tile())
        assertEquals(Size(7, 1), clipped.size)
        assertSame(clipped, tile())
        assertEquals(software.bytes + 28L, cache.accountedBytes)
        assertEquals(listOf(reads[0], reads[2]), discarded.map { it.read })
        assertEquals(4, reads.size)
    }

    @Test fun ioFailureRefundsGrowthAndReleasesTheRequestForRetry() {
        val cache = cache(aggregate = 384) { request, grow ->
            if (reads.size == 1) {
                assertTrue(grow(64))
                throw IOException("interrupted decode")
            }
            Image(request)
        }
        fun load() = cache.load(Picture("retry", Size(10, 8)), Slot.Bubble, large)
        assertNull(load())
        assertEquals(0L, cache.accountedBytes)
        assertEquals(384L, cache.peakBytes)
        assertTrue(discarded.isEmpty())
        val retry = checkNotNull(load())
        assertSame(retry, load())
        assertEquals(320L, cache.accountedBytes)
        assertEquals(2, reads.size)
    }

    @Test fun oversizedRasterAndBackingRefundTheLiteReadAndNotifyAWaitingView() {
        val photo = Picture("large", square)
        val buckets = cache { request, _ -> Image(request, Size(1025, 1024)) }
        assertNull(buckets.load(photo, Slot.ViewerRest, square))
        val request = reads.single()
        assertEquals(Size(1024, 1024), request.output)
        assertEquals(0L, buckets.accountedBytes)
        assertEquals(request, discarded.single().read)

        // Replay the tier's request on the upstream binding. Raw loads only report a miss.
        val images = listOf(
            Image(request, bytes = 4_194_305),
            Image(request, Size(1025, 1024)),
            Image(request),
        )
        var next = 0
        val decoder = SizedDecode(buckets.limits.cacheBytes, true, Image::bytes, discard = discarded::add,
            inspectRaster = Image::raster) { actual, _ ->
            assertEquals(request, actual)
            images[next++]
        }
        decoder.viewport(mapOf(photo.id to 0))
        val direct = Executor { it.run() }
        var broken = 0
        val shown = mutableListOf<Image?>()
        val binding = decoder.Binding(direct, direct, { broken++ }, shown::add)
        binding.bind(photo, request.output)
        assertEquals(0, broken)
        assertEquals(0L, decoder.accountedBytes)
        binding.bind(photo, request.output)
        assertEquals(1, broken)
        assertTrue(shown.isEmpty())
        assertEquals(0L, decoder.accountedBytes)
        assertEquals(images.take(2), discarded.drop(1))
        binding.bind(photo, request.output)
        assertSame(images.last(), shown.single())
        assertEquals(1, broken)
        assertEquals(4_194_304L, decoder.accountedBytes)
    }

    @Test fun oversizedOutputOrBackingIsDiscardedOnceAndSmallerBackingRefunded() {
        val cache = cache { request, _ ->
            when (request.picture.id) {
                "wide" -> Image(request, Size(11, 7), 308)
                "tall" -> Image(request, Size(8, 9), 288)
                "over" -> Image(request, bytes = 321)
                else -> Image(request, bytes = 288)
            }
        }
        fun load(id: String) = cache.load(Picture(id, Size(10, 8)), Slot.Bubble, large)
        for (id in listOf("wide", "tall", "over")) {
            assertNull(load(id))
            assertEquals(0L, cache.accountedBytes)
        }
        assertEquals(listOf("wide", "tall", "over"), discarded.map { it.read.picture.id })
        checkNotNull(load("valid"))
        assertEquals(288L, cache.accountedBytes)
        assertEquals(320L, cache.peakBytes)
    }
}
