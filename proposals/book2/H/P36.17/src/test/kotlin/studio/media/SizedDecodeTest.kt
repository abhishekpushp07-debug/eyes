package studio.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.kernel.Hash
import studio.media.image.PreviewFirst
import studio.media.image.SizedDecode
import studio.media.image.SizedDecode.Picture
import studio.media.image.SizedDecode.Raster
import studio.media.image.SizedDecode.Request
import studio.media.image.SizedDecode.Size
import studio.media.image.SizedDecode.Source
import studio.media.image.SizedDecode.Tile
import studio.media.image.bindIndexed
import java.awt.Rectangle
import java.awt.image.BufferedImage
import java.awt.image.DataBufferInt
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit
import javax.imageio.ImageIO
import javax.imageio.stream.MemoryCacheImageInputStream
import javax.imageio.stream.MemoryCacheImageOutputStream
import kotlin.math.abs

internal class SizedDecodeTest {
    private fun requestBytes(request: Request) = 4L * request.output.width * request.output.height
    private fun arrayBytes(image: ByteArray) = image.size.toLong()

    private fun picture(uri: String, source: Size, bytes: ByteArray = uri.encodeToByteArray()) =
        Picture(uri, source, Hash.sha256(bytes))

    private val full = Size(2048, 2048)
    private val photo = picture("photo", full)
    private val bubble = Size(192, 128)

    private class Queue : Executor {
        val tasks = ArrayDeque<Runnable>()
        override fun execute(command: Runnable) {
            tasks.addLast(command)
        }

        fun next() = tasks.removeFirst().run()
    }

    private class Backing(size: Int) {
        val pixels = ByteArray(size)
        val allocationByteCount get() = pixels.size
    }

    @Test
    fun anIndexedPreviewCannotSwitchToAnIndependentlyVerifiedOldEdition() {
        val current = byteArrayOf(11)
        val stale = byteArrayOf(22)
        val side = Size(8, 8)
        val fresh = picture("pack://mini/a", side, current)
        val old = picture(fresh.uri, side, stale)
        val selected = PreviewFirst.Asset("img/e1/a.webp", "a", "image", 8, 8, Hash.sha256(current).hex)
        val bytes = byteArrayOf(0, 8, 0, 8) + ByteArray(28) { 11 }
        val index = PreviewFirst.Index(listOf(selected), bytes, 0, bytes.size)
        val previews = PreviewFirst<ByteArray>({ input, w, h -> IntArray(w * h) { input.first().toInt() } })
        val worker = Queue()
        val host = Queue()
        var opens = 0
        var parent = old
        val cache = SizedDecode<ByteArray>(257, false, ::arrayBytes, decode = SizedDecode.streamDecode(
            { Source(parent, 1) {
                opens++
                ByteArrayInputStream(if (parent == old) stale else current)
            } },
        ) { source, _, _ -> source.copyOf() })
        cache.viewport(mapOf(old.id to 0, fresh.id to 0))
        var slot: PreviewFirst.Slot<ByteArray>? = null
        val view = cache.Binding(worker, host, onBroken = { error("unexpected decode failure") }) {
            if (it == null) slot = null else assertTrue(checkNotNull(slot).complete(it, 1))
        }
        fun bind(item: Picture, from: PreviewFirst.Index = index): PreviewFirst.Slot<ByteArray> {
            view.bindIndexed(previews, from, selected, item, side, { selected }) { slot = it }
            return checkNotNull(slot)
        }

        val rejected = bind(old).frame(121)
        assertEquals(11, rejected.preview?.get(0))
        assertNull(rejected.image)
        assertTrue(rejected.broken)
        assertTrue(worker.tasks.isEmpty())
        assertEquals(0L, cache.peakBytes)

        parent = fresh
        val waiting = bind(fresh)
        assertEquals(11, waiting.frame(0).preview?.get(0))
        worker.next()
        assertFalse(cache.tryOtherBytes(257))
        val staleRow = selected.copy(sha256 = Hash.sha256(stale).hex)
        val staleBytes = byteArrayOf(0, 8, 0, 8) + ByteArray(28) { 22 }
        val replacement = bind(fresh, PreviewFirst.Index(listOf(staleRow), staleBytes, 0, staleBytes.size))
        assertEquals("Full read queued despite stale index", 0, worker.tasks.size)
        assertTrue(replacement.frame(0).broken)
        assertNull(replacement.frame(0).preview)
        assertTrue(cache.tryOtherBytes(257))
        host.next()
        assertNull(waiting.frame(121).image)
        assertNull(replacement.frame(121).image)
        assertTrue(worker.tasks.isEmpty())

        assertTrue(cache.tryOtherBytes(0))
        val retry = bind(fresh)
        worker.next()
        host.next()
        assertEquals(11, retry.frame(121).image?.single()?.toInt())
        assertEquals(2, opens)
        assertEquals(257L, cache.peakBytes)
        assertFalse(cache.tryOtherBytes(257))
        assertTrue(bind(old).frame(0).broken)
        assertTrue(cache.tryOtherBytes(257))
    }

    @Test
    fun indexedBindingRequiresAnExactPhysicalImageButNotAnAvailableThumbnail() {
        val side = Size(8, 8)
        val item = picture("pack://mini/logical", side)
        val asset = PreviewFirst.Asset("img/e1/a.webp", "a", "image", 8, 8, checkNotNull(item.hash).hex)
        val previews = PreviewFirst<ByteArray>({ _, _, _ -> error("no thumbnail") })
        val index = PreviewFirst.Index(listOf(asset), ByteArray(0), 0, 0)
        val cache = SizedDecode<ByteArray>(256, true, ::arrayBytes) { request, _ ->
            assertFalse(request.hardware)
            ByteArray(256)
        }
        lateinit var slot: PreviewFirst.Slot<ByteArray>
        val view = cache.Binding({ it.run() }, { it.run() }) { assertTrue(slot.complete(checkNotNull(it), 10)) }
        fun attempt(
            selected: PreviewFirst.Asset = asset,
            picture: Picture = item,
            from: PreviewFirst.Index = index,
            resolve: (String) -> PreviewFirst.Asset? = { selected },
        ): PreviewFirst.Frame<ByteArray> {
            cache.viewport(mapOf(picture.id to 0))
            view.bindIndexed(previews, from, selected, picture, side, resolve, shader = true) { slot = it }
            return slot.frame(10)
        }
        assertTrue(attempt { asset.copy(path = "img/e2/a.webp") }.broken)
        assertTrue(attempt { asset.copy(id = "alias") }.broken)
        assertTrue(attempt { null }.broken)
        assertTrue(attempt(from = PreviewFirst.Index(emptyList(), ByteArray(0), 0, 0)).broken)
        assertTrue(attempt { throw IOException() }.broken)
        assertTrue(attempt(asset.copy(kind = "depth")).broken)
        assertTrue(attempt(asset.copy(width = 7)).broken)
        assertTrue(attempt(asset.copy(height = 7)).broken)
        assertTrue(attempt(asset.copy(width = 2049), item.copy(source = Size(2049, 8))).broken)
        assertTrue(attempt(picture = Picture("opaque", side)).broken)
        val last = if (asset.sha256.last() == '0') "1" else "0"
        assertTrue(attempt(asset.copy(sha256 = asset.sha256.dropLast(1) + last)).broken)
        assertEquals(0L, cache.peakBytes)
        val good = attempt { uri ->
            assertEquals(item.uri, uri)
            asset.copy()
        }
        assertNull(good.preview)
        assertFalse(good.broken)
        assertNotNull(good.image)
    }

    @Test
    fun unreadablePrefetchKeepsThePreviewAndNotifiesOnlyTheLiveHost() {
        val previews = PreviewFirst<ByteArray>({ _, width, height -> IntArray(width * height) })
        val slot = previews.bind(photo.id, 2048, 2048, ByteArray(28))
        val before = checkNotNull(slot.frame(0).preview)
        val worker = Queue()
        val host = Queue()
        var reads = 0
        val cache = SizedDecode<ByteArray>(65_536, false, ::arrayBytes) { request, _ ->
            if (++reads == 1) {
                repeat(2) { worker.next() }
                throw IOException("truncated image")
            }
            ByteArray(requestBytes(request).toInt())
        }
        cache.viewport(mapOf(photo.id to 0))
        val live = cache.Binding(worker, host, onBroken = { assertTrue(slot.complete(null, 10)) }) {
            error("no image was displayed")
        }
        val recycled = cache.Binding(worker, host, onBroken = { error("stale failure") }) { error("stale image") }
        live.bind(photo, bubble)
        recycled.bind(photo, bubble)
        cache.duringTyping(photo, bubble)
        assertEquals(1, reads)
        assertEquals(0L, cache.accountedBytes)
        assertFalse(slot.frame(5).broken)
        recycled.clear()
        // A queued error must neither deliver a newer read nor pin its bytes.
        cache.duringTyping(photo, bubble)
        assertEquals(2, reads)
        assertTrue(cache.tryOtherBytes(65_536))
        repeat(2) { host.next() }
        val failed = slot.frame(20)
        assertTrue(failed.broken)
        assertSame(before, failed.preview)
        assertNull(failed.image)
    }

    @Test
    fun budgetMissStaysRetryableAndNullReadIsCancelledByViewportReplacement() {
        val host = Queue()
        val box = Size(8, 8)
        var reads = 0
        var failures = 0
        val cache = SizedDecode<ByteArray>(256, false, ::arrayBytes) { _, grow ->
            if (++reads == 1) assertFalse(grow(1))
            null
        }
        val view = cache.Binding({ it.run() }, host, onBroken = { failures++ }) { error("unexpected image") }
        val visible = mapOf(photo.id to 0)
        cache.viewport(visible)
        assertTrue(cache.tryOtherBytes(1))
        view.bind(photo, box)
        assertEquals(0, reads)
        assertTrue(cache.tryOtherBytes(0))
        view.bind(photo, box)
        assertTrue(host.tasks.isEmpty())
        assertEquals(0L, cache.accountedBytes)
        view.bind(photo, box)
        cache.viewport(visible)
        host.next()
        assertEquals(0, failures)
        view.bind(photo, box)
        host.next()
        assertEquals(1, failures)
        assertEquals(3, reads)
        assertEquals(0L, cache.accountedBytes)
    }

    @Test
    fun independentPoolsCannotSpendOrRefundEachOthersBytes() {
        val cache = SizedDecode<Request>(256, false, ::requestBytes, 512) { request, _ -> request }
        val sound = cache.OtherPool()
        val layers = cache.OtherPool()
        cache.viewport(mapOf(photo.id to 0))
        val pinned = checkNotNull(cache.visibleSlot(photo, Size(8, 8)))
        assertTrue(cache.tryOtherBytes(64))
        assertTrue(sound.tryBytes(128))
        assertTrue(layers.tryBytes(64))
        assertFalse(sound.tryBytes(129))
        assertFalse(layers.tryBytes(Long.MAX_VALUE))
        assertFalse(cache.tryOtherBytes(65))
        assertEquals(512L, cache.aggregateBytes)
        assertTrue(sound.tryBytes(0))
        assertTrue(sound.tryBytes(0))
        assertEquals(384L, cache.aggregateBytes)
        assertFalse(layers.tryBytes(193))
        assertTrue(layers.tryBytes(192))
        assertSame(pinned, cache.visibleSlot(photo, Size(8, 8)))
        cache.viewport(emptyMap())
        assertTrue(sound.tryBytes(256))
        assertEquals(0L, cache.accountedBytes)
        assertEquals(512L, cache.aggregateBytes)
    }

    private fun pngBytes(raster: BufferedImage) = ByteArrayOutputStream().use { out ->
        MemoryCacheImageOutputStream(out).use { check(ImageIO.write(raster, "png", it)) }
        out.toByteArray()
    }

    private fun imageBytes(image: BufferedImage) = (image.raster.dataBuffer as DataBufferInt).data.size * 4L
    private fun imageRaster(image: BufferedImage) = Raster(image.width, image.height, hardware = false)

    private fun readImage(bytes: ByteArray, request: Request): BufferedImage? =
        MemoryCacheImageInputStream(ByteArrayInputStream(bytes)).use { input ->
            val reader = ImageIO.getImageReaders(input).asSequence().firstOrNull() ?: return null
            try {
                reader.input = input
                val source = request.picture.source
                if (reader.getWidth(0) != source.width || reader.getHeight(0) != source.height) return null
                val params = reader.defaultReadParam
                params.destinationType = reader.getImageTypes(0).asSequence().firstOrNull {
                    it.bufferedImageType == BufferedImage.TYPE_INT_ARGB
                } ?: return null
                request.tile?.let { params.sourceRegion = Rectangle(it.left, it.top, it.size.width, it.size.height) }
                params.setSourceSubsampling(request.sampleStep, request.sampleStep, 0, 0)
                reader.read(0, params)
            } finally {
                reader.dispose()
            }
        }

    @Test
    fun opaquePicturesKeepTheirViewportKeyButPackedPicturesRequireAHash() {
        val side = Size(8, 8)
        val opaque = Picture("photo", side)
        assertEquals("photo", opaque.id)
        val cache = SizedDecode<Request>(256, false, ::requestBytes) { request, _ -> request }
        cache.viewport(mapOf("photo" to 0))
        assertSame(opaque, checkNotNull(cache.visibleSlot(opaque, side)).picture)
        assertThrows(IllegalArgumentException::class.java) { Picture("pack://mini/swatch", side) }
    }

    @Test
    fun samePackUriAndSizeCannotReusePixelsAcrossEditions() {
        val side = Size(8, 8)
        val uri = "pack://mini/swatch"
        val old = pngBytes(BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB))
        val colour = 0xff335577.toInt()
        val fresh = pngBytes(BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB).apply { setRGB(0, 0, colour) })
        val inputs = ArrayDeque(listOf(old, fresh))
        val cache = SizedDecode(
            256, false, ::imageBytes, inspectRaster = ::imageRaster,
            decode = SizedDecode.verifiedDecode({ inputs.removeFirst() }) { bytes, request, _ ->
                readImage(bytes, request)
            },
        )
        fun show(bytes: ByteArray): BufferedImage {
            val current = picture(uri, side, bytes)
            cache.viewport(mapOf(current.id to 0))
            return checkNotNull(cache.visibleSlot(current, side))
        }
        val first = show(old)
        assertEquals(0, first.getRGB(0, 0))
        assertSame(first, show(old.copyOf()))
        val replacement = show(fresh)
        assertEquals(colour, replacement.getRGB(0, 0))
        assertSame(replacement, show(fresh.copyOf()))
        assertTrue(inputs.isEmpty())
        assertEquals(256L, cache.peakBytes)
        assertEquals(256L, cache.accountedBytes)
    }

    @Test
    fun packedReadChecksEveryByteBeforeDecodeAndRetainsOnlyTheVerifiedSnapshot() {
        val side = Size(8, 8)
        val colour = 0xff335577.toInt()
        val stale = pngBytes(BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB))
        val fresh = pngBytes(BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB).apply { setRGB(0, 0, colour) })
        val current = picture("pack://mini/swatch", side, fresh)
        val inputs = ArrayDeque(listOf(stale, fresh + 0.toByte(), fresh))
        var decodes = 0
        var broken = 0
        var shown: BufferedImage? = null
        val cache = SizedDecode(
            256, false, ::imageBytes, inspectRaster = ::imageRaster,
            decode = SizedDecode.verifiedDecode({ inputs.removeFirst() }) { bytes, request, _ ->
                decodes++
                // The source owner can reuse its buffer as soon as its bytes have been copied.
                fresh.fill(0)
                readImage(bytes, request)
            },
        )
        val view = cache.Binding({ it.run() }, { it.run() }, onBroken = { broken++ }) { shown = it }
        cache.viewport(mapOf(current.id to 0))
        repeat(2) {
            view.bind(current, side)
            assertEquals(0, decodes)
            assertEquals(it + 1, broken)
            assertNull(shown)
            assertEquals(0L, cache.accountedBytes)
        }
        cache.duringTyping(current, side)
        view.bind(current, side)
        assertTrue(inputs.isEmpty())
        assertEquals(1, decodes)
        assertEquals(2, broken)
        assertEquals(colour, checkNotNull(shown).getRGB(0, 0))
        assertEquals(256L, cache.accountedBytes)
        assertEquals(256L, cache.peakBytes)
        assertFalse(cache.tryOtherBytes(1))
        view.clear()
        assertTrue(cache.tryOtherBytes(256))
        assertEquals(0L, cache.accountedBytes)
    }

    @Test
    fun encodedReservationCannotPayForAnUnapprovedBacking() {
        val original = ByteArray(32) { it.toByte() }
        val current = picture("pack://mini/swatch", Size(8, 8), original)
        var reads = 0
        var releases = 0
        var discarded = 0
        var shown: ByteArray? = null
        val source = Source(current, 32L) {
            reads++
            object : ByteArrayInputStream(original) {
                override fun close() { releases++ }
            }
        }
        lateinit var cache: SizedDecode<ByteArray>
        cache = SizedDecode(
            288, false, ::arrayBytes, aggregateLimit = 320, discard = { discarded++ },
            inspectRaster = { Raster(8, 8, false) },
            decode = SizedDecode.streamDecode({ source }) { bytes, _, _ ->
                assertEquals(reads, releases)
                assertEquals(320L, cache.aggregateBytes)
                assertFalse(cache.tryOtherBytes(33))
                assertTrue(bytes !== original && bytes.contentEquals(original))
                ByteArray(if (reads == 1) 288 else 256)
            },
        )
        val view = cache.Binding({ it.run() }, { it.run() }, onBroken = { error("retryable") }) { shown = it }
        cache.viewport(mapOf(current.id to 0))
        assertTrue(cache.tryOtherBytes(33))
        view.bind(current, current.source)
        assertEquals(0, reads)
        assertTrue(cache.tryOtherBytes(32))
        view.bind(current, current.source)
        assertNull(shown)
        assertEquals(1, discarded)
        assertEquals(32L, cache.aggregateBytes)
        cache.duringTyping(current, current.source)
        view.bind(current, current.source)
        assertEquals(256, checkNotNull(shown).size)
        assertEquals(2, reads)
        assertEquals(2, releases)
        assertEquals(288L, cache.peakBytes)
        assertEquals(288L, cache.aggregateBytes)
        assertFalse(cache.tryOtherBytes(65))
        view.clear()
        assertTrue(cache.tryOtherBytes(320))
    }

    @Test
    fun aWrappedDecoderMayOpenOnceOnlyForTheCurrentRequest() {
        val bytes = ByteArray(32) { it.toByte() }
        val item = picture("pack://mini/limited", Size(8, 8), bytes)
        val plain = Request(item, item.source, null, false)
        var opens = 0
        var approvals = 0
        var calls = 0
        val source = Source(item, 32) { opens++; bytes.inputStream() }
        val adapter = SizedDecode.streamDecode({ source }) { _, _, grow ->
            calls++
            assertTrue(grow(32))
            ByteArray(288)
        }
        assertNull(adapter(plain) { true })
        lateinit var active: Request
        lateinit var wrapped: (Long) -> Boolean
        val cache = SizedDecode(352, false, ::arrayBytes) { request, grow ->
            active = request
            wrapped = { extra -> approvals++; grow(extra) }
            assertEquals(plain, request)
            assertNull(adapter(request.copy(), grow))
            assertEquals(0, opens)
            val pixels = adapter(request, wrapped)
            // A second copy would still fit, but the request has already used its one source charge.
            assertNull(adapter(request, grow))
            pixels
        }
        assertEquals(288, checkNotNull(cache.slot(item, item.source)).size)
        assertEquals(320L, cache.peakBytes)
        assertEquals(288L, cache.accountedBytes)
        assertEquals(1, approvals)
        assertNull(adapter(active, wrapped))
        assertFalse(wrapped(1))
        assertEquals(1, opens)
        assertEquals(1, calls)
        assertTrue(cache.tryOtherBytes(352))
        assertEquals(0L, cache.accountedBytes)
    }

    @Test
    fun onlyAnExactParentAndExactStreamReachTheCodec() {
        val original = byteArrayOf(1, 2, 3)
        val current = picture("pack://mini/swatch", Size(8, 8), original)
        var payload = original
        var opened = 0
        var closed = 0
        val parent = Source(current, 3L) {
            opened++
            object : ByteArrayInputStream(payload) {
                override fun read(buffer: ByteArray, offset: Int, length: Int) = super.read(buffer, offset, 1)
                override fun close() { closed++ }
            }
        }
        var selected: Source? = null
        var broken = 0
        var decodes = 0
        val cache = SizedDecode(500_000, false, ::arrayBytes, decode = SizedDecode.streamDecode({ uri ->
            assertEquals(current.uri, uri)
            selected
        }) { bytes, _, _ ->
            decodes++
            assertTrue(bytes.contentEquals(original))
            ByteArray(256)
        })
        val view = cache.Binding({ it.run() }, { it.run() }, onBroken = { broken++ }) {}
        cache.viewport(mapOf(current.id to 0))
        val invalid = listOf(
            null, parent.copy(length = 0), parent.copy(length = 450_001), parent.copy(length = Long.MAX_VALUE),
            parent.copy(picture = current.copy(uri = "pack://other/swatch")),
            parent.copy(picture = current.copy(source = Size(8, 9))),
            parent.copy(picture = current.copy(hash = Hash.sha256(byteArrayOf(1, 2, 4)))),
        )
        for (row in invalid) {
            selected = row
            view.bind(current, current.source)
        }
        assertEquals(0, opened)
        assertEquals(256L, cache.peakBytes)
        assertEquals(invalid.size, broken)
        selected = parent
        for (bad in listOf(original.copyOf(2), original.copyOf(4), byteArrayOf(1, 2, 4))) {
            payload = bad
            view.bind(current, current.source)
            assertEquals(0L, cache.accountedBytes)
            assertEquals(opened, closed)
            assertEquals(0, decodes)
        }
        payload = original
        view.bind(current, current.source)
        assertEquals(1, decodes)
        assertEquals(4, closed)
        assertEquals(invalid.size + 3, broken)
        assertEquals(256L, cache.accountedBytes)
    }

    @Test
    fun fittingBytesCannotHideAnOversizedAxisOrAResampledTile() {
        val side = Size(8, 8)
        val tile = Tile(2040, 2040, side)
        val outputs = ArrayDeque(listOf(Size(9, 7), Size(7, 9), Size(7, 7), side))
        var discarded = 0
        var broken = 0
        var displayed: BufferedImage? = null
        val cache = SizedDecode<BufferedImage>(
            256, false, ::imageBytes, discard = { discarded++ }, inspectRaster = ::imageRaster,
        ) { _, _ ->
            val size = outputs.removeFirst()
            BufferedImage(size.width, size.height, BufferedImage.TYPE_INT_ARGB)
        }
        val view = cache.Binding({ it.run() }, { it.run() }, onBroken = { broken++ }) { displayed = it }
        cache.viewport(mapOf(photo.id to 0))
        repeat(3) {
            if (it < 2) view.bind(photo, side) else view.bindViewer(photo, side, 3.0, tile)
            assertNull(displayed)
            assertEquals(it + 1, discarded)
            assertEquals(discarded, broken)
            assertEquals(0L, cache.accountedBytes)
        }
        view.bindViewer(photo, side, 3.0, tile)
        assertEquals(256L, imageBytes(checkNotNull(displayed)))
        assertSame(displayed, cache.viewer(photo, side, 3.0, tile))
        assertEquals(256L, cache.accountedBytes)
    }

    @Test
    fun anOversizedBackingCannotHideAMalformedRasterFromTheView() {
        val side = Size(8, 8)
        var reads = 0
        var discarded = 0
        var broken = 0
        var displayed: BufferedImage? = null
        val cache = SizedDecode<BufferedImage>(
            256, false, ::imageBytes, discard = { discarded++ }, inspectRaster = ::imageRaster,
        ) { _, grow ->
            val image = BufferedImage(9, 8, BufferedImage.TYPE_INT_ARGB)
            when (++reads) {
                1 -> image.getSubimage(0, 0, 8, 8) // Valid dimensions, but still backed by 288 bytes.
                2 -> image.also { assertFalse(grow(32)) }
                3 -> image
                else -> BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB)
            }
        }
        val view = cache.Binding({ it.run() }, { it.run() }, onBroken = { broken++ }) { displayed = it }
        cache.viewport(mapOf(photo.id to 0))
        for (expected in listOf(0, 0, 1)) {
            view.bind(photo, side)
            assertNull(displayed)
            assertEquals(reads, discarded)
            assertEquals(0L, cache.accountedBytes)
            assertEquals(expected, broken)
        }
        view.bind(photo, side)
        assertEquals(1, broken)
        assertEquals(256L, imageBytes(checkNotNull(displayed)))
        assertEquals(256L, cache.accountedBytes)
    }

    @Test
    fun hardwareResultMustRespectThePlatformAndShaderEvenWhenBytesFit() {
        for (allowed in listOf(false, true)) {
            val side = Size(8, 8)
            val hardware = Raster(8, 8, hardware = true)
            val software = hardware.copy(hardware = false)
            val outputs = ArrayDeque(listOf(hardware, software, hardware))
            var discarded = 0
            lateinit var cache: SizedDecode<Raster>
            cache = SizedDecode(
                256, allowed, { 256L }, inspectRaster = { it },
                discard = {
                    assertSame(hardware, it)
                    assertEquals(256L, cache.accountedBytes)
                    discarded++
                },
            ) { _, _ -> outputs.removeFirst() }
            assertNull(cache.slot(photo, side, shader = allowed))
            assertEquals(1, discarded)
            assertEquals(0L, cache.accountedBytes)
            assertSame(software, cache.slot(photo, side, shader = allowed))
            assertSame(software, cache.slot(photo, side, shader = allowed))
            if (allowed) assertSame(hardware, cache.slot(photo, side))
            assertEquals(1, discarded)
            assertEquals(256L, cache.accountedBytes)
        }
    }

    @Test
    fun missingReaderTruncatedHeaderAndWrongSourceSizeReleaseTheReservationForRetry() {
        val side = Size(8, 8)
        val picture = picture("small", side)
        val good = pngBytes(BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB))
        val wrong = pngBytes(BufferedImage(9, 8, BufferedImage.TYPE_INT_ARGB))
        val inputs = ArrayDeque(listOf(byteArrayOf(0), good.copyOf(8), wrong, good))
        var broken = 0
        var shown: BufferedImage? = null
        val cache = SizedDecode<BufferedImage>(256, false, ::imageBytes, inspectRaster = ::imageRaster) { request, _ ->
            readImage(inputs.removeFirst(), request)
        }
        val view = cache.Binding({ it.run() }, { it.run() }, onBroken = { broken++ }) { shown = it }
        cache.viewport(mapOf(picture.id to 0))
        repeat(3) {
            view.bind(picture, side)
            assertEquals(it + 1, broken)
            assertNull(shown)
            assertEquals(0L, cache.accountedBytes)
        }
        view.bind(picture, side)
        assertEquals(3, broken)
        assertEquals(256L, imageBytes(checkNotNull(shown)))
        assertEquals(256L, cache.accountedBytes)
        view.clear()
        assertTrue(cache.tryOtherBytes(256))
    }

    @Test
    fun twelveRealPngsFitNonDividingSlotsAndRefundSamplingSlackOnEveryRead() {
        val source = Size(2048, 1024)
        val raster = BufferedImage(source.width, source.height, BufferedImage.TYPE_INT_ARGB)
        val pictures = List(12) { picture(it.toString(), source) }
        val compressed = pictures.indices.map { index ->
            raster.setRGB(2044, 1022, 0xff335500.toInt() + index)
            pngBytes(raster)
        }
        val starts = IntArray(12)
        val limit = 180_000L
        val cache = SizedDecode<BufferedImage>(
            limit, false, ::imageBytes, inspectRaster = ::imageRaster,
        ) { request, _ ->
            val index = request.picture.uri.toInt()
            starts[index]++
            assertEquals(Size(150, 75), request.output)
            assertEquals(14, request.sampleStep)
            readImage(compressed[index], request)
        }
        scrollTwelve(cache, pictures, Size(150, 88), limit) { index, image ->
            assertEquals(Size(147, 74), Size(image.width, image.height))
            assertEquals(43_512L, imageBytes(image))
            assertEquals(0xff335500.toInt() + index, image.getRGB(146, 73))
        }
        assertEquals(List(8) { 2 } + List(4) { 1 }, starts.toList())
        assertEquals(3 * 43_512L + 45_000L, cache.peakBytes)
        assertEquals(4 * 43_512L, cache.accountedBytes)
    }

    @Test
    fun integerStepAccountsForTheShortAxisAndAvoidsOverflow() {
        val wide = picture("wide", Size(2048, 1025))
        val bounds = wide.source.fit(Size(128, 128))
        assertEquals(Size(128, 64), bounds)
        assertEquals(17, Request(wide, bounds, null, false).sampleStep)
        val tall = picture("tall", Size(1, Int.MAX_VALUE))
        assertEquals(1_073_741_824, Request(tall, Size(1, 2), null, false).sampleStep)
    }

    @Test
    fun realPngPrefetchAndRegionReadShareTheBudgetAcrossWorkerAndHost() {
        val marker = 0xff335577.toInt()
        val raster = BufferedImage(2048, 2048, BufferedImage.TYPE_INT_ARGB)
        raster.setRGB(16, 32, marker)
        raster.setRGB(2047, 2047, marker)
        val png = pngBytes(raster)
        val worker = Executors.newSingleThreadExecutor()
        val host = Executors.newSingleThreadExecutor()
        val requests = mutableListOf<Request>()
        val cache = SizedDecode<BufferedImage>(
            65_536, false, ::imageBytes, aggregateLimit = 65_600, inspectRaster = ::imageRaster,
        ) { request, _ ->
            requests.add(request)
            readImage(png, request)
        }
        val audio = cache.OtherPool()
        var displayed: BufferedImage? = null
        val view = cache.Binding(worker, host, { displayed = it })
        val tile = Tile(1984, 1984, Size(64, 64))
        try {
            assertTrue(audio.tryBytes(64))
            worker.submit { cache.duringTyping(photo, bubble) }.get(15, TimeUnit.SECONDS)
            assertEquals(65_600L, cache.aggregateBytes)
            host.submit {
                cache.viewport(mapOf(photo.id to 0))
                view.bind(photo, bubble)
            }.get(15, TimeUnit.SECONDS)
            worker.submit {}.get(15, TimeUnit.SECONDS)
            host.submit {
                val image = checkNotNull(displayed)
                assertEquals(Size(128, 128), Size(image.width, image.height))
                assertEquals(marker, image.getRGB(1, 2))
                assertFalse(audio.tryBytes(65))
                view.bindViewer(photo, bubble, 3.0, tile)
            }.get(15, TimeUnit.SECONDS)
            worker.submit {}.get(15, TimeUnit.SECONDS)
            host.submit {
                val image = checkNotNull(displayed)
                assertEquals(tile.size, Size(image.width, image.height))
                assertEquals(marker, image.getRGB(63, 63))
                assertEquals(16_384L, cache.accountedBytes)
                view.clear()
            }.get(15, TimeUnit.SECONDS)
            assertEquals(listOf(null, tile), requests.map { it.tile })
            assertEquals(65_536L, cache.peakBytes)
            assertTrue(audio.tryBytes(65_600))
            assertEquals(0L, cache.accountedBytes)
        } finally {
            worker.shutdownNow()
            host.shutdownNow()
        }
    }

    @Test
    fun twoVisiblePinsAndASharedTileSurviveRejectionThenTheViewerCanPan() {
        val side = Size(8, 8)
        val first = Tile(0, 0, side)
        val next = Tile(8, 0, side)
        val direct = Executor { it.run() }
        val calls = mutableListOf<Request>()
        val cache = SizedDecode<Request>(512, true, ::requestBytes, 576) { request, _ -> request.also(calls::add) }
        val visible = arrayOfNulls<Request>(3)
        val views = List(3) { index -> cache.Binding(direct, direct) { visible[index] = it } }
        cache.viewport(mapOf(photo.id to 0))
        assertTrue(cache.tryOtherBytes(64))
        views[0].bind(photo, side)
        views[1].bindViewer(photo, side, 3.0, first)
        views[2].bindViewer(photo, side, 3.0, first)
        assertSame(visible[1], visible[2])
        assertEquals(576L, cache.aggregateBytes)
        assertFalse(cache.tryOtherBytes(65))
        views[2].bindViewer(photo, side, 3.0, next)
        assertNull(visible[2])
        assertEquals(first, visible[1]?.tile)
        assertEquals(2, calls.size)
        views[1].clear()
        views[2].bindViewer(photo, side, 3.0, next)
        assertEquals(next, visible[2]?.tile)
        assertSame(calls.first(), visible[0])
        assertEquals(listOf(null, first, next), calls.map { it.tile })
        assertEquals(576L, cache.aggregateBytes)
        views[2].clear()
        assertTrue(cache.tryOtherBytes(320))
        assertFalse(cache.tryOtherBytes(321))
        views[0].clear()
        assertTrue(cache.tryOtherBytes(576))
        assertEquals(0L, cache.accountedBytes)
    }

    @Test
    fun replacingTheViewportDuringDecodeRetiresOldWaitersAndHandsOffOnlyTheNewPin() {
        val side = Size(8, 8)
        val direct = Executor { it.run() }
        val host = Queue()
        var starts = 0
        lateinit var replace: () -> Unit
        val cache = SizedDecode<Request>(256, false, ::requestBytes) { request, _ ->
            starts++
            replace()
            request
        }
        val shown = mutableListOf<Request?>()
        val current = cache.Binding(direct, host) { shown.add(it) }
        val old = cache.Binding(direct, host) { error("old viewport delivered") }
        val visible = mapOf(photo.id to 0)
        cache.viewport(visible)
        replace = {
            old.bind(photo, side)
            cache.viewport(emptyMap())
            cache.viewport(visible)
            current.bindViewer(photo, side, 2.0)
        }
        cache.duringTyping(photo, side)
        assertEquals(1, starts)
        assertEquals(1, host.tasks.size)
        assertFalse(cache.tryOtherBytes(1))
        host.next()
        assertNotNull(shown.single())
        current.clear()
        assertTrue(cache.tryOtherBytes(256))
    }

    @Test
    fun aDepartedRawReadOrStaleSlotCannotBlockTheNewTile() {
        val side = Size(8, 8)
        val direct = Executor { it.run() }
        val visible = mapOf(photo.id to 0)
        val next = Tile(8, 0, side)
        for (replaceDuringDecode in listOf(false, true)) {
            lateinit var cache: SizedDecode<Request>
            fun replace() {
                cache.viewport(emptyMap())
                cache.viewport(visible)
            }
            cache = SizedDecode(256, false, ::requestBytes) { request, _ ->
                if (replaceDuringDecode && request.tile == null) replace()
                request
            }
            cache.viewport(visible)
            if (replaceDuringDecode) {
                assertNull(cache.visibleSlot(photo, side))
            } else {
                assertNotNull(cache.viewer(photo, side, 3.0, Tile(0, 0, side)))
                assertFalse(cache.tryOtherBytes(1))
                replace()
            }
            var shown: Request? = null
            val viewer = cache.Binding(direct, direct) { shown = it }
            viewer.bindViewer(photo, side, 3.0, next)
            assertEquals(next, shown?.tile)
            assertEquals(256L, cache.peakBytes)
            viewer.clear()
        }
    }

    @Test
    fun rawDecodeRetiredDuringReadCannotPinTheReplacementViewport() {
        val side = Size(8, 8)
        val first = Tile(0, 0, side)
        val next = Tile(8, 0, side)
        val visible = mapOf(photo.id to 0)
        val direct = Executor { it.run() }
        for ((tile, duringShow) in listOf(null to false, first to false, first to true)) {
            lateinit var cache: SizedDecode<ByteArray>
            fun replace() {
                cache.viewport(emptyMap())
                cache.viewport(visible)
            }
            lateinit var view: SizedDecode<ByteArray>.Binding
            var starts = 0
            var shown: ByteArray? = null
            cache = SizedDecode(320, false, ::arrayBytes) { _, grow ->
                assertTrue(grow(64))
                if (++starts == 1) {
                    if (!duringShow) replace()
                    if (tile == null) view.bind(photo, side) else view.bindViewer(photo, side, 3.0, tile)
                }
                ByteArray(288)
            }
            view = cache.Binding(direct, direct) {
                shown = it
                if (duringShow && it != null && starts == 1) replace()
            }
            cache.viewport(visible)
            val retired = if (tile == null) cache.slot(photo, side) else cache.viewer(photo, side, 3.0, tile)
            assertEquals(1, starts)
            assertNotNull(shown)
            assertTrue(cache.tryOtherBytes(32))
            assertFalse(cache.tryOtherBytes(33))
            assertTrue(cache.tryOtherBytes(0))
            view.bindViewer(photo, side, 3.0, next)
            assertEquals(2, starts)
            assertNotNull(shown)
            assertNull(retired)
            assertEquals(288L, cache.accountedBytes)
            assertEquals(320L, cache.peakBytes)
            view.clear()
            assertTrue(cache.tryOtherBytes(320))
        }
    }

    @Test
    fun rejectedViewerDeliveryReleasesItsPinAndFreshBindingCanResume() {
        val side = Size(8, 8)
        val direct = Executor { it.run() }
        var stopped = true
        val host = Executor { if (stopped) throw RejectedExecutionException() else it.run() }
        val cache = SizedDecode<Request>(256, true, ::requestBytes) { request, _ -> request }
        val shown = mutableListOf<Request?>()
        val viewer = cache.Binding(direct, host) { shown.add(it) }
        cache.viewport(mapOf(photo.id to 0))
        viewer.bindViewer(photo, side, 3.0, Tile(0, 0, side))
        assertTrue(shown.isEmpty())
        assertTrue(cache.tryOtherBytes(256))
        stopped = false
        assertTrue(cache.tryOtherBytes(0))
        viewer.bindViewer(photo, side, 2.0)
        val screen = checkNotNull(shown.single())
        assertNull(screen.tile)
        assertSame(screen, cache.visibleSlot(photo, side))
        viewer.clear()
        assertFalse(cache.tryOtherBytes(1))
        cache.viewport(emptyMap())
        assertTrue(cache.tryOtherBytes(256))
    }

    @Test
    fun rebindDropsOldPinOnceEvenIfDetachCallsClearAndWorkerStops() {
        val worker = Queue()
        val host = Queue()
        val peer = picture("peer", full)
        var stopped = false
        val executor = Executor {
            if (stopped) throw RejectedExecutionException()
            worker.execute(it)
        }
        val cache = SizedDecode<Request>(65_536, true, ::requestBytes) { request, _ -> request }
        val seen = mutableListOf<Picture?>()
        lateinit var detach: () -> Unit
        val view = cache.Binding(executor, host) {
            seen.add(it?.picture)
            if (it == null) detach()
        }
        detach = view::clear
        cache.viewport(mapOf(photo.id to 0))
        view.bind(photo, bubble)
        worker.next()
        host.next()
        cache.viewport(mapOf(peer.id to 0))
        view.bind(peer, bubble)
        worker.next()
        host.next()
        assertEquals(listOf(photo, null, peer), seen)
        stopped = true
        cache.viewport(mapOf(photo.id to 0))
        view.bind(photo, bubble)
        assertEquals(listOf(photo, null, peer, null), seen)
        assertTrue(worker.tasks.isEmpty())
        assertTrue(cache.tryOtherBytes(65_536))
        assertEquals(0L, cache.accountedBytes)
    }

    @Test
    fun typingCompletesBothBindsAndTheLastHostReleasesTheMeasuredAllocation() {
        val worker = Queue()
        val host = Queue()
        val side = Size(8, 8)
        var starts = 0
        val cache = SizedDecode<Backing>(320, false, { it.allocationByteCount.toLong() }) { _, grow ->
            starts++
            assertTrue(grow(64))
            repeat(2) { worker.next() }
            assertTrue(host.tasks.isEmpty())
            Backing(288)
        }
        val views = arrayOfNulls<Backing>(2)
        val bindings = List(2) { index ->
            cache.Binding(worker, host) { value ->
                if (value == null) assertFalse(cache.tryOtherBytes(33))
                views[index] = value
            }
        }
        cache.viewport(mapOf(photo.id to 0))
        bindings.forEach { it.bind(photo, side) }
        cache.duringTyping(photo, side)
        assertEquals(1, starts)
        assertEquals(2, host.tasks.size)
        repeat(2) { host.next() }
        assertNotNull(views[0])
        assertSame(views[0], views[1])
        cache.viewport(emptyMap())
        assertTrue(cache.tryOtherBytes(32))
        assertEquals(320L, cache.aggregateBytes)
        repeat(2) { bindings[0].clear() }
        assertFalse(cache.tryOtherBytes(33))
        assertEquals(288L, cache.accountedBytes)
        bindings[1].clear()
        assertTrue(views.all { it == null })
        assertTrue(cache.tryOtherBytes(320))
        assertEquals(0L, cache.accountedBytes)
    }

    @Test
    fun recycledHostAndReappearingViewportRejectQueuedImages() {
        val worker = Queue()
        val host = Queue()
        val peer = picture("peer", full)
        val shown = mutableListOf<Picture?>()
        var starts = 0
        val cache = SizedDecode<Request>(131_072, true, ::requestBytes) { request, _ ->
            starts++
            request
        }
        val binding = cache.Binding(worker, host) { shown.add(it?.picture) }
        val visible = mapOf(photo.id to 0, peer.id to 0)
        cache.viewport(visible)
        binding.bind(photo, bubble)
        binding.clear()
        worker.next()
        assertEquals(0, starts)
        binding.bind(photo, bubble)
        worker.next()
        binding.bind(peer, bubble)
        worker.next()
        host.tasks.removeLast().run()
        host.next()
        assertEquals(listOf(peer), shown)
        binding.bind(photo, bubble)
        worker.next()
        cache.viewport(emptyMap())
        assertTrue(cache.tryOtherBytes(131_072))
        cache.viewport(visible)
        host.next()
        assertEquals(listOf(peer, null), shown)
        assertEquals(2, starts)
        assertEquals(0L, cache.accountedBytes)
    }

    @Test
    fun failedTypingDoesNotPostAndDetachedWaitersDoNotBlockTheNextBind() {
        val worker = Queue()
        val host = Queue()
        val side = Size(8, 8)
        val retired = mutableListOf<Int>()
        var starts = 0
        lateinit var cancel: () -> Unit
        val cache = SizedDecode<Backing>(
            320, false, { it.allocationByteCount.toLong() },
            discard = { retired.add(it.allocationByteCount) },
        ) { _, grow ->
            starts++
            assertTrue(grow(64))
            while (worker.tasks.isNotEmpty()) worker.next()
            cancel()
            Backing(if (starts == 1) 321 else 288)
        }
        val published = mutableListOf<Int?>()
        val detached = cache.Binding(worker, host) { error("detached host was called") }
        val stopped = cache.Binding(worker, { throw RejectedExecutionException() }) { error("host stopped") }
        val live = cache.Binding(worker, host) { published.add(it?.allocationByteCount) }
        cancel = detached::clear
        cache.viewport(mapOf(photo.id to 0))
        live.bind(photo, side)
        cache.duringTyping(photo, side)
        assertTrue(host.tasks.isEmpty())
        assertEquals(listOf(321), retired)
        assertEquals(0L, cache.accountedBytes)
        listOf(detached, stopped, live).forEach { it.bind(photo, side) }
        cache.duringTyping(photo, side)
        assertEquals(1, host.tasks.size)
        host.next()
        assertEquals(listOf(288), published)
        assertEquals(2, starts)
        live.clear()
    }

    @Test
    fun physicalSlotBoundsPreserveAspectAndAvoidUpscaling() {
        val cache = SizedDecode<Request>(1_000_000, true, ::requestBytes) { request, _ -> request }
        val cases =
            mapOf(
                full to Size(128, 128),
                Size(2048, 512) to Size(192, 48),
                Size(512, 2048) to Size(32, 128),
                Size(17, 13) to Size(17, 13),
                Size(1, Int.MAX_VALUE) to Size(1, 128),
                Size(Int.MAX_VALUE, 1) to Size(192, 1),
            )
        for ((source, expected) in cases) {
            val output = checkNotNull(cache.slot(picture("picture", source), bubble)).output
            assertEquals(expected, output)
            assertTrue(output.width <= bubble.width && output.height <= bubble.height)
        }
    }

    @Test
    fun zoomBoundaryUsesScreenThenOnlyOneFullResolutionSourceRegion() {
        val calls = mutableListOf<Request>()
        val cache = SizedDecode<Request>(8_000_000, true, ::requestBytes) { request, _ -> request.also(calls::add) }
        val screen = Size(1080, 1920)
        val tile = Tile(1831, 1557, Size(217, 491))
        val scaled = checkNotNull(cache.viewer(photo, screen, 2.0, tile))
        assertEquals(Size(1080, 1080), scaled.output)
        assertNull(scaled.tile)
        val detail = checkNotNull(cache.viewer(photo, screen, 3.0, tile))
        assertEquals(tile, detail.tile)
        assertEquals(tile.size, detail.output)
        assertSame(detail, cache.viewer(photo, screen, Math.nextUp(2.0), tile))
        assertEquals(1, calls.count { it.tile != null })
        assertThrows(IllegalArgumentException::class.java) { cache.viewer(photo, screen, 3.0) }
        assertThrows(IllegalArgumentException::class.java) {
            cache.viewer(photo, screen, 3.0, tile.copy(left = Int.MAX_VALUE))
        }
        for (bad in listOf(Double.NaN, Double.POSITIVE_INFINITY, 0.0, -1.0)) {
            assertThrows(IllegalArgumentException::class.java) { cache.viewer(photo, screen, bad, tile) }
        }
        assertEquals(2, calls.size)
    }

    @Test
    fun shaderAndPlatformPolicySelectDistinctCompatibleImages() {
        for (allowed in listOf(true, false)) {
            var calls = 0
            val cache = SizedDecode<Request>(1_000_000, allowed, ::requestBytes) { request, _ ->
                calls++
                request
            }
            cache.duringTyping(photo, bubble)
            assertEquals(allowed, checkNotNull(cache.slot(photo, bubble)).hardware)
            assertFalse(checkNotNull(cache.slot(photo, bubble, shader = true)).hardware)
            assertEquals(if (allowed) 2 else 1, calls)
        }
    }

    @Test
    fun twelvePicturesScrollOutAndBackWithOnePrefetchAndFourPaddedImages() {
        val pictures = List(12) { picture(it.toString(), full) }
        val starts = IntArray(12)
        val padded = 128 * 128 * 4 + 64
        val limit = 4L * padded + 1
        val cache = SizedDecode<ByteArray>(limit, true, ::arrayBytes) { request, grow ->
            assertEquals(Size(128, 128), request.output)
            val id = request.picture.uri.toInt()
            starts[id]++
            assertTrue(grow(64))
            ByteArray(padded) { id.toByte() }
        }
        scrollTwelve(cache, pictures, bubble, limit) { index, pixels -> assertEquals(index, pixels.first().toInt()) }
        assertEquals(List(8) { 2 } + List(4) { 1 }, starts.toList())
        assertEquals(4L * padded, cache.peakBytes)
    }

    private fun <I : Any> scrollTwelve(
        cache: SizedDecode<I>,
        pictures: List<Picture>,
        box: Size,
        limit: Long,
        checkPixels: (Int, I) -> Unit,
    ) {
        val windows = (0..9).map { it to 1 } + (8 downTo 0).map { it to -1 }
        for ((first, step) in windows) {
            val distances =
                pictures.indices.associate { index ->
                    pictures[index].id to abs(index - index.coerceIn(first, first + 2))
                }
            cache.viewport(distances)
            for (index in first..first + 2) {
                val pixels = checkNotNull(cache.slot(pictures[index], box))
                checkPixels(index, pixels)
            }
            val next = if (step > 0) first + 3 else first - 1
            if (next in pictures.indices) cache.duringTyping(pictures[next], box)
            assertTrue(cache.accountedBytes in 1 until limit)
        }
    }

    @Test
    fun impossibleAdmissionProtectsVisibleImagesAndAvoidsPartialEvictions() {
        var calls = 0
        val cache = SizedDecode<Request>(512, false, ::requestBytes) { request, _ ->
            calls++
            request
        }
        val near = picture("near", full)
        val first = cache.slot(photo, Size(8, 8))
        val second = cache.slot(near, Size(8, 8))
        cache.viewport(mapOf(photo.id to 0, near.id to 1))
        assertNull(cache.slot(picture("third", full), Size(9, 9)))
        assertSame(first, cache.slot(photo, Size(8, 8)))
        assertSame(second, cache.slot(near, Size(8, 8)))
        assertEquals(2, calls)
    }

    @Test
    fun anOldHeadroomQuoteAllowsTheKnownOverrun() {
        val limit = 122_880
        val pinned = ByteArray(16_384)
        val initial = ByteArray(36_864)
        val first = ByteArray(1_024)
        val staleRoom = limit - pinned.size - initial.size - first.size
        val peer = ByteArray(65_536)
        val late = 47_360 - initial.size - first.size
        assertTrue(late <= staleRoom)
        val second = ByteArray(late)
        val observed = listOf(pinned, initial, first, peer, second).sumOf { it.size }
        assertEquals(129_280, observed)
        assertEquals(6_400, observed - limit)
    }

    @Test
    fun competingReservationBetweenChunksAllowsExactFitAndBlocksAllThreeOverruns() {
        for (target in listOf(40_960, 40_961, 43_264, 47_360)) {
            compete(target)
        }
    }

    private fun compete(target: Int) {
        val worker = Executors.newSingleThreadExecutor()
        val reserved = CountDownLatch(1)
        val release = CountDownLatch(1)
        val peer = picture("peer", full)
        val anchor = picture("anchor", full)
        var allocated = 0
        lateinit var pending: Future<ByteArray?>
        lateinit var cache: SizedDecode<ByteArray>
        cache = SizedDecode(122_880, true, ::arrayBytes) { request, grow ->
            when (request.picture) {
                anchor -> ByteArray(16_384)
                peer -> {
                    reserved.countDown()
                    check(release.await(15, TimeUnit.SECONDS))
                    ByteArray(65_536)
                }
                else -> {
                    allocated = 36_864
                    assertTrue(grow(1_024))
                    allocated += 1_024
                    pending = worker.submit<ByteArray?> { cache.slot(peer, Size(128, 128)) }
                    check(reserved.await(15, TimeUnit.SECONDS))
                    assertEquals(119_808L, cache.accountedBytes)
                    assertNull(cache.slot(peer, Size(128, 128)))
                    if (grow((target - allocated).toLong())) {
                        allocated = target
                        ByteArray(allocated)
                    } else {
                        null
                    }
                }
            }
        }
        try {
            cache.viewport(mapOf(anchor.id to 0, photo.id to 0, peer.id to 0))
            assertNotNull(cache.slot(anchor, Size(64, 64)))
            val result = cache.slot(photo, Size(96, 96))
            val fits = target == 40_960
            assertEquals(fits, result != null)
            assertEquals(if (fits) target else 37_888, allocated)
            assertEquals(if (fits) 122_880L else 119_808L, cache.peakBytes)
            assertEquals(if (fits) 122_880L else 81_920L, cache.accountedBytes)
            release.countDown()
            val completed = pending.get(15, TimeUnit.SECONDS)
            assertNotNull(completed)
            assertSame(completed, cache.slot(peer, Size(128, 128)))
            assertEquals(if (fits) 122_880L else 81_920L, cache.accountedBytes)
        } finally {
            release.countDown()
            worker.shutdownNow()
        }
    }

    @Test
    fun failedGrowthCannotPublishOrStealAReplacementReservation() {
        var starts = 0
        lateinit var old: (Long) -> Boolean
        val cache = SizedDecode<Request>(70_000, true, ::requestBytes) { request, grow ->
            starts++
            if (starts == 1) {
                old = grow
                assertTrue(grow(10))
                assertFalse(grow(Long.MAX_VALUE))
                assertFalse(grow(1))
            } else {
                assertFalse(old(1))
            }
            request
        }
        assertNull(cache.slot(photo, bubble))
        assertEquals(0L, cache.accountedBytes)
        assertNotNull(cache.slot(photo, bubble))
        assertFalse(old(1))
        assertEquals(65_536L, cache.accountedBytes)
        assertEquals(2, starts)
    }

    @Test
    fun exceptionRollsBackAndOverflowIsRejectedBeforeDispatch() {
        var calls = 0
        val cache = SizedDecode<Request>(Long.MAX_VALUE, true, ::requestBytes) { request, grow ->
            calls++
            if (calls == 1) {
                assertTrue(grow(100))
                throw IllegalStateException("interrupted")
            }
            request
        }
        val huge = Size(Int.MAX_VALUE, Int.MAX_VALUE)
        assertNull(cache.slot(picture("huge", huge), huge))
        assertThrows(IllegalStateException::class.java) { cache.slot(photo, bubble) }
        assertEquals(0L, cache.accountedBytes)
        assertNotNull(cache.slot(photo, bubble))
        assertEquals(2, calls)
    }

    @Test
    fun measurementCannotExtendAFinishedReservationToCoverAnOverrun() {
        lateinit var late: (Long) -> Boolean
        val attempts = mutableListOf<Boolean>()
        val discarded = mutableListOf<Int>()
        val cache = SizedDecode<ByteArray>(
            321, false, allocationBytes = {
                attempts += late(1)
                arrayBytes(it)
            },
            discard = { discarded += it.size },
        ) { _, grow ->
            late = grow
            assertTrue(grow(64))
            ByteArray(if (attempts.isEmpty()) 321 else 288)
        }
        val side = Size(8, 8)
        assertNull(cache.slot(photo, side))
        assertEquals(listOf(321), discarded)
        assertEquals(0L, cache.accountedBytes)
        assertNotNull(cache.slot(photo, side))
        assertEquals(listOf(false, false), attempts)
        assertEquals(320L, cache.peakBytes)
        assertEquals(288L, cache.accountedBytes)
    }

    @Test
    fun lateGrowthDuringDiscardCannotSilenceABrokenRaster() {
        lateinit var late: (Long) -> Boolean
        var broken = 0
        val cache = SizedDecode<Raster>(
            256, false, { 252L }, inspectRaster = { it }, discard = { assertFalse(late(1)) },
        ) { _, grow ->
            late = grow
            Raster(9, 7, hardware = false)
        }
        cache.viewport(mapOf(photo.id to 0))
        val view = cache.Binding({ it.run() }, { it.run() }, onBroken = { broken++ }) { error("invalid raster") }
        view.bind(photo, Size(8, 8))
        assertEquals(1, broken)
        assertEquals(0L, cache.accountedBytes)
    }

    @Test
    fun actualAllocationReleasesSlackAndRefusesLateGrowthBeforeRetry() {
        val retired = mutableListOf<Int>()
        val side = Size(8, 8)
        var calls = 0
        lateinit var cache: SizedDecode<ByteArray>
        cache = SizedDecode(320, false, ::arrayBytes, discard = {
            assertEquals(320L, cache.accountedBytes)
            retired += it.size
        }) { _, grow ->
            calls++
            assertTrue(grow(64))
            ByteArray(if (calls == 1) 321 else 288)
        }
        cache.viewport(mapOf(photo.id to 0))
        assertNull(cache.visibleSlot(photo, side))
        assertEquals(listOf(321), retired)
        assertEquals(0L, cache.accountedBytes)
        val retry = checkNotNull(cache.visibleSlot(photo, side))
        assertSame(retry, cache.visibleSlot(photo, side))
        assertEquals(288L, cache.accountedBytes)
        assertEquals(320L, cache.peakBytes)
        assertEquals(2, calls)
    }

    @Test
    fun duplicateRebindUsesOneDecodeAndCannotDeliverAcrossViewportChanges() {
        var starts = 0
        lateinit var cache: SizedDecode<ByteArray>
        val side = Size(8, 8)
        cache = SizedDecode(256, false, ::arrayBytes) { _, _ ->
            starts++
            assertNull(cache.visibleSlot(photo, side))
            cache.viewport(emptyMap())
            assertNull(cache.visibleSlot(photo, side))
            cache.viewport(mapOf(photo.id to 0))
            ByteArray(256)
        }
        cache.viewport(mapOf(photo.id to 0))
        assertNull(cache.visibleSlot(photo, side))
        val retry = checkNotNull(cache.visibleSlot(photo, side))
        assertSame(retry, cache.visibleSlot(photo, side))
        cache.viewport(emptyMap())
        assertNull(cache.visibleSlot(photo, side))
        assertEquals(1, starts)
    }

    @Test
    fun otherPoolsRespectTierPinsAndInFlightGrowth() {
        val side = Size(8, 8)
        val far = picture("far", full)
        val peer = picture("peer", full)
        var starts = 0
        lateinit var cache: SizedDecode<ByteArray>
        cache = SizedDecode(576, false, ::arrayBytes, aggregateLimit = 768) { request, grow ->
            starts++
            if (request.picture == peer) {
                assertEquals(704L, cache.aggregateBytes)
                assertTrue(grow(64))
                assertEquals(768L, cache.aggregateBytes)
                assertFalse(cache.tryOtherBytes(193))
                assertFalse(grow(1))
                return@SizedDecode null
            }
            ByteArray(256)
        }
        cache.viewport(mapOf(photo.id to 0, far.id to 5, peer.id to 0))
        val pinned = checkNotNull(cache.visibleSlot(photo, side))
        val distant = checkNotNull(cache.slot(far, side))
        assertFalse(cache.tryOtherBytes(513))
        assertSame(distant, cache.slot(far, side))
        assertTrue(cache.tryOtherBytes(512))
        assertEquals(256L, cache.accountedBytes)
        assertNull(cache.visibleSlot(peer, side))
        assertTrue(cache.tryOtherBytes(192))
        assertNull(cache.visibleSlot(peer, side))
        assertEquals(448L, cache.aggregateBytes)
        assertSame(pinned, cache.visibleSlot(photo, side))
        assertFalse(cache.tryOtherBytes(-1))
        assertFalse(cache.tryOtherBytes(Long.MAX_VALUE))
        assertEquals(3, starts)
        assertEquals(576L, cache.peakBytes)
    }
}
