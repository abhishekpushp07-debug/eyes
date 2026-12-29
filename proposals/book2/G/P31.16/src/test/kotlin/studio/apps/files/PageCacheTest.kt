package studio.apps.files

import com.sun.management.ThreadMXBean
import java.lang.management.ManagementFactory
import java.util.concurrent.Executor
import org.junit.Assert.*
import org.junit.Test
import studio.apps.files.doc.PageCache
import studio.apps.files.doc.PageCache.*
import studio.apps.files.doc.Sheet

class PageCacheTest {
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
        override fun measure(key: Key): Layout {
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
}
