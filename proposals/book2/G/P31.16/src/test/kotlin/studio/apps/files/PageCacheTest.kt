package studio.apps.files

import com.sun.management.ThreadMXBean
import java.lang.management.ManagementFactory
import java.util.concurrent.Executor
import java.util.concurrent.RejectedExecutionException
import org.junit.Assert.*
import org.junit.Test
import studio.apps.files.doc.PageCache.*
import studio.apps.files.doc.*
import studio.apps.files.scan.*
import studio.script.model.ir.*

internal class PageCacheTest {
    private val worker = ArrayDeque<Runnable>()
    private val ui = ArrayDeque<Runnable>()
    private val measures = mutableListOf<Key>()
    private val recordings = mutableListOf<Frame>()
    private var cost = 2L * 1024 * 1024 - 64
    private var scan: Scan? = null
    private val clip = Clip(20, 30, 80, 90)

    private class Frame(val request: Request, override val bytes: Long) : Picture {
        var count = 0
        var last = 0f
        var released = false
        override fun replay(zoom: Float, dx: Float, dy: Float) {
            check(!released)
            last = zoom + dx + dy
            count++
        }
        override fun release() {
            check(!released)
            released = true
        }
    }

    private val backend = object : Backend {
        override fun measure(key: Key, sibling: Layout?): Layout {
            measures.add(key)
            return Layout(Sheet(null, 200, emptyList()), 64, scan)
        }

        override fun record(key: Key, layout: Layout, request: Request): Picture =
            Frame(request, cost).also(recordings::add)
    }
    private val cache = PageCache(backend, Executor { worker.addLast(it) }, Executor { ui.addLast(it) })
    private fun prepare(page: Int = 1) = requireNotNull(cache.prepare(page, 100, 1f))

    @Test fun twentyZoomStepsMeasureAndRecordOncePerWidthAndScaleBucket() {
        repeat(20) { step ->
            val bucket = if (step < 10) 1f else 1.3f
            val key = requireNotNull(cache.prepare(1, 100, bucket))
            val zoom = 1f + step / 10f
            cache.viewport(key, zoom, clip)
            assertTrue(cache.draw(key, zoom, 10f, -1f))
            assertEquals(zoom + 10f - 1f, recordings.last().last, 0f)
        }
        assertEquals(listOf(Key(1, 100, 1f), Key(1, 100, 1.3f)), measures)
        assertEquals(listOf(10, 10), recordings.map { it.count })
        assertNotNull(cache.prepare(1, 101, 1f))
        assertEquals(3, measures.size)
    }

    @Suppress("DEPRECATION")
    @Test fun threadAllocationCounterStaysFlatOnBothReplayPaths() {
        val bean = ManagementFactory.getThreadMXBean() as ThreadMXBean
        assertTrue(bean.isThreadAllocatedMemorySupported)
        bean.isThreadAllocatedMemoryEnabled = true
        val tid = Thread.currentThread().id
        val key = prepare()
        cache.viewport(key, 3f, clip)
        worker.removeFirst().run()
        ui.removeFirst().run()
        fun frames() {
            repeat(10000) { i ->
                cache.draw(key, 1f, i.toFloat(), 0f)
                cache.draw(key, 3f, i.toFloat(), 0f)
            }
        }
        frames()
        val before = bean.getThreadAllocatedBytes(tid)
        frames()
        val after = bean.getThreadAllocatedBytes(tid)
        assertTrue(before >= 0)
        assertEquals(0L, after - before)
        assertEquals(listOf(20000, 20000), recordings.map { it.count })
    }

    @Test fun elevenLargePagesEvictLeastRecentlyViewedAndCloseReleasesEverything() {
        val first = prepare()
        val second = prepare(2)
        for (i in 3..11) {
            cache.draw(first, 1f, 0f, 0f)
            prepare(i)
            assertTrue(cache.bytes <= cache.budget)
        }
        assertEquals(12L * 1024 * 1024, cache.bytes)
        assertTrue(cache.draw(first, 1f, 0f, 0f))
        assertFalse(cache.draw(second, 1f, 0f, 0f))
        assertEquals(5, recordings.count { it.released })
        cache.close()
        cache.close()
        assertEquals(0L, cache.bytes)
        assertTrue(recordings.all { it.released })
        assertNull(cache.prepare(1, 100, 1f))
    }

    @Test fun higherResolutionUsesOnlyVisibleAreaAndSwapsOnViewerThread() {
        scan = Scan(100, 200)
        val key = prepare()
        assertEquals(Scan(99, 199), recordings.single().request.decode)
        cache.viewport(key, 2f, clip)
        assertTrue(worker.isEmpty())
        repeat(3) { cache.viewport(key, 3f, clip) }
        assertEquals(1, worker.size)
        worker.removeFirst().run()
        assertEquals(Request(clip, 3f, Scan(100, 180)), recordings.last().request)
        cache.draw(key, 3f, 1f, 2f)
        assertEquals(1, recordings.first().count)
        ui.removeFirst().run()
        cache.draw(key, 3f, 1f, 2f)
        assertEquals(1, recordings.last().count)
        cache.viewport(key, 1f, clip)
        assertTrue(recordings.last().released)
        assertEquals(2L * 1024 * 1024, cache.bytes)
    }

    @Test fun staleAndPostCloseTilesAreReleasedWithoutSwapping() {
        val key = prepare()
        cache.viewport(key, 3f, clip)
        worker.removeFirst().run()
        cache.viewport(key, 3f, clip.copy(left = 1))
        worker.removeFirst().run()
        ui.removeFirst().run()
        assertTrue(recordings[1].released)
        cache.close()
        ui.removeFirst().run()
        assertTrue(recordings.all { it.released })
        assertFalse(cache.draw(key, 3f, 0f, 0f))
        assertEquals(0L, cache.bytes)
    }

    @Test fun oversizedCostsAndInvalidInputsNeverPoisonCache() {
        val key = prepare()
        cost = Long.MAX_VALUE
        assertNull(cache.prepare(2, 100, 1f))
        assertTrue(recordings.last().released)
        assertNull(cache.prepare(3, 0, Float.NaN))
        cache.viewport(key, Float.MAX_VALUE, clip)
        worker.removeFirst().run()
        ui.removeFirst().run()
        assertTrue(recordings.last().released)
        assertTrue(cache.draw(key, 1f, 0f, 0f))
        assertFalse(cache.draw(key, Float.NaN, 0f, 0f))
        assertEquals(2L * 1024 * 1024, cache.bytes)
    }

    private val document = Document(
        "sample", "plain", listOf(
            Page(listOf(Para(listOf("alpha", "beta"), "auto"))),
            Page(listOf(Field("label", "value"))),
            Page(listOf(Para(listOf("gamma"), "auto"))),
        ), DocMeta(), stubPages = 5,
    )
    private val region = Region(.125, .25, .875, .75)
    private val noActions = object : LineActions {
        override fun available(target: LineTarget) = emptySet<LineAction>()
        override fun dispatch(target: LineTarget, action: LineAction): Boolean = error("Drawing cannot write")
    }

    private fun page(image: String?, source: Document = document) =
        ScanPage(ScanLines(source, 2, listOf(region)), image, true, noActions)

    private val buckets = mutableListOf<Pair<Int, Float>>()
    private val sheets = mutableListOf<Sheet>()
    private val crops = mutableListOf<Clip>()
    private val engine = TemplateEngine(
        mapOf("plain" to TemplateParams(
            "form", Margins(2, 3, 4, 5), FontRole.SERIF, Numbering.ROMAN, header = "header",
        )),
        TextHeight { _, _ -> 10 },
    )

    private fun documentCache(page: ScanPage, budget: Long = 1024): PageCache {
        val templates = object : TemplateLayout {
            override fun measure(doc: Document, width: Int, scale: Float): PageLayout {
                buckets.add(width to scale)
                return engine.measure(doc, width, scale)
            }
        }
        val pages = DocumentPages(
            document, templates, listOf(page), { scan }, { 20L },
            { _, sheet, request ->
                sheets.add(sheet)
                Frame(request, 40L).also(recordings::add)
            },
            { image, crop, request ->
                assertEquals("image", image)
                crops.add(crop)
                Frame(request, 40L).also(recordings::add)
            },
        )
        return PageCache(pages, Executor { worker.addLast(it) }, Executor { ui.addLast(it) }, budget)
    }

    @Test fun oneRealMeasurementPerBucketPreservesGlobalNumberingAndSkipsStubs() {
        val pages = documentCache(page(null))
        repeat(20) { i ->
            val scale = if (i < 10) 1f else 1.3f
            val key = requireNotNull(pages.prepare(i % 3 + 1, 100, scale))
            val zoom = 1f + i / 10f
            pages.viewport(key, zoom, Clip(0, 0, 50, 20))
            assertTrue(pages.draw(key, zoom, 0f, 0f))
        }
        assertEquals(listOf(100 to 1f, 100 to 1.3f), buckets)
        assertEquals(6, sheets.size)
        assertEquals(280L, pages.bytes)
        assertEquals(listOf(1, 2, 3, 4), sheets.take(3).flatMap { it.lines.mapNotNull(LineBox::source) })
        assertEquals("II", sheets[2].lines.last().slots.first().text)
        assertNull(pages.prepare(4, 100, 1f))
        assertNotNull(pages.prepare(1, 101, 1f))
        assertEquals(3, buckets.size)
        pages.close()
        while (worker.isNotEmpty()) worker.removeFirst().run()
        assertTrue(ui.isEmpty())
        assertEquals(7, sheets.size)
        assertTrue(recordings.all { it.released })
        assertEquals(0L, pages.bytes)
    }

    @Test fun evictingLastSiblingTransfersTheSharedChargeAndInvalidatesItsKey() {
        val pages = documentCache(page(null), 60)
        val old = requireNotNull(pages.prepare(1, 100, 1f))
        for (number in listOf(2, 3, 1)) {
            assertNotNull(pages.prepare(number, 100, 1f))
            assertEquals(60L, pages.bytes)
        }
        assertEquals(1, buckets.size)
        assertFalse(pages.draw(old, 1f, 0f, 0f))
        assertEquals(3, recordings.count { it.released })
        assertNotNull(pages.prepare(1, 100, 1.3f))
        assertEquals(2, buckets.size)
        pages.close()
        assertEquals(0L, pages.bytes)
    }

    @Test fun fallbackSelectionAndClippedDetailKeepTheOriginalLineBox() {
        val page = page(null)
        val pages = documentCache(page)
        val key = requireNotNull(pages.prepare(2, 100, 1f))
        assertTrue(page.showPictureOwed)
        assertTrue(page.select(LineTarget(document.id, 3)))
        assertEquals(Clip(2, 13, 96, 23), pages.outline(key, page))
        pages.viewport(key, 3f, Clip(20, 13, 60, 20))
        worker.removeFirst().run()
        ui.removeFirst().run()
        assertEquals(sheets.first().lines.last(), sheets.last().lines.single())
        assertEquals(listOf(Part.LABEL, Part.VALUE), sheets.last().lines.single().slots.map(Slot::part))
        assertEquals(Clip(2, 13, 96, 23), pages.outline(key, page))
        page.clear()
        assertNull(pages.outline(key, page))
        assertTrue(crops.isEmpty())
        assertEquals(1, buckets.size)
        pages.close()
    }

    @Test fun mappedScanUsesOutwardSourceCropSizedDecodeAndLiveSelectionWithoutRerecording() {
        scan = Scan(301, 502)
        val page = page("image")
        val pages = documentCache(page)
        val key = requireNotNull(pages.prepare(2, 100, 1f))
        assertTrue(buckets.isEmpty())
        assertEquals(Clip(0, 0, 301, 502), crops.single())
        assertEquals(Scan(100, 167), recordings.single().request.decode)
        assertTrue(page.openSearchHit(LineTarget(document.id, 3)))
        assertEquals(Clip(12, 41, 88, 126), pages.outline(key, page))
        val words = Region(.25, .25, .5, .75)
        assertNull(pages.outline(key, page, words))
        assertTrue(page.longPress(.5, .5))
        assertEquals(Clip(25, 41, 50, 126), pages.outline(key, page, words))
        assertNull(pages.outline(key, page, words.copy(left = 0.0)))
        assertEquals(1, recordings.size)
        pages.viewport(key, 10f, clip)
        worker.removeFirst().run()
        ui.removeFirst().run()
        assertEquals(Clip(60, 90, 241, 271), crops.last())
        assertEquals(Request(clip, 10f, Scan(181, 181)), recordings.last().request)
        assertTrue(pages.draw(key, 10f, 5f, 9f))
        assertEquals(1, recordings.last().count)
        assertEquals(Clip(25, 41, 50, 126), pages.outline(key, page, words))
        page.clear()
        assertNull(pages.outline(key, page, words))
        pages.close()
    }

    @Test fun wrongDocumentOrImageNeverSuppliesOverlayAndInvalidDimensionsKeepOldPage() {
        val scanPage = page("image")
        val pages = documentCache(scanPage)
        val old = requireNotNull(pages.prepare(1, 100, 1f))
        for (invalid in listOf(null, Scan(0, 1), Scan(1, 1), Scan(1, Int.MAX_VALUE))) {
            scan = invalid
            assertNull(pages.prepare(2, 100, 1f))
        }
        assertTrue(pages.draw(old, 1f, 0f, 0f))
        scan = Scan(301, 502)
        val key = requireNotNull(pages.prepare(2, 100, 1f))
        for (other in listOf(page("other"), page(null), page("image", document.copy()))) {
            assertTrue(other.select(LineTarget(document.id, 3)))
            assertNull(pages.outline(key, other))
        }
        pages.close()
        assertNull(pages.outline(key, scanPage))
    }

    @Test fun identicalViewportCanRetryAfterWorkerAndViewerRejection() {
        var rejectWorker = true
        var rejectViewer = true
        val pages = PageCache(backend, Executor {
            if (rejectWorker) throw RejectedExecutionException()
            worker.addLast(it)
        }, Executor {
            if (rejectViewer) throw RejectedExecutionException()
            ui.addLast(it)
        })
        val key = requireNotNull(pages.prepare(1, 100, 1f))
        pages.viewport(key, 3f, clip)
        rejectWorker = false
        pages.viewport(key, 3f, clip)
        worker.removeFirst().run()
        assertTrue(recordings.last().released)
        rejectViewer = false
        pages.viewport(key, 3f, clip)
        worker.removeFirst().run()
        ui.removeFirst().run()
        assertTrue(pages.draw(key, 3f, 0f, 0f))
        assertEquals(1, recordings.last().count)
        pages.close()
        assertTrue(recordings.all { it.released })
    }
}
