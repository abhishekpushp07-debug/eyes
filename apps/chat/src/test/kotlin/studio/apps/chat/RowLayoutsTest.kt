package studio.apps.chat

import studio.apps.chat.timeline.BubbleInput
import studio.apps.chat.timeline.LayoutWindow
import studio.apps.chat.timeline.MeasuredText
import studio.apps.chat.timeline.PixelSize
import studio.apps.chat.timeline.RowLayouts
import studio.apps.chat.timeline.TextBounds
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

// Explicit viewport dimensions and fixture counts are the inputs to these checks.
@Suppress("MagicNumber")
class RowLayoutsTest {
    private val window = LayoutWindow(400, 1f, 1f, 0)
    private val cache =
        RowLayouts(window, rowCapacity = 36, textCapacity = 256) { key, width, metrics ->
            val length = minOf(width, key.text.length * 8)
            val line = (metrics.fontScale * 20).toInt()
            MeasuredText(key.text, TextBounds(PixelSize(length, line), length, line))
        }

    @Test
    fun prefetchAndRepeatedTextReuseAreCountedSeparately() {
        // This corpus repeats 120 bodies and 60 times. The row keys are all distinct.
        val items = List(2000) { BubbleInput(it.toLong(), "Row ${it % 120}", "Guest", ":${it % 60}") }
        cache.prefetch(items.take(24))
        items.forEach(cache::prepare)
        val misses = cache.textMisses
        val hits = cache.textHits
        var ready = 0
        items.chunked(12).forEach { viewport ->
            cache.prefetch(viewport)
            ready += viewport.count { cache.cached(it) != null }
        }
        val secondHits = cache.textHits - hits
        val secondMisses = cache.textMisses - misses
        assertEquals(181, misses)
        assertTrue(secondHits > 0)
        assertTrue(secondHits.toDouble() / (secondHits + secondMisses) > 0.95)
        assertEquals(items.size, ready)
        assertEquals(36, cache.retainedRows)
        assertNull(cache.cached(items.first()))
    }

    @Test
    fun delayedTimeReservesSpaceBeforeTheTimeAndReceipt() {
        val plain = BubbleInput(1L, "Message", null, "14:23")
        val ordinary = cache.prepare(plain, ticks = true)
        val delayed = cache.prepare(plain.copy(delayed = true), ticks = true)
        val clock = assertNotNull(delayed.layout.clock)
        assertNull(ordinary.layout.clock)
        assertEquals(14, delayed.layout.meta.x - clock.x)
        assertEquals(14, delayed.layout.size.width - ordinary.layout.size.width)
        assertEquals(ordinary.layout.size.height, delayed.layout.size.height)
        assertEquals(ordinary.meta, delayed.meta)
        cache.resize(window.copy(width = 50))
        assertNull(cache.prepare(plain.copy(delayed = true), ticks = true).layout.clock)
    }

    @Test
    fun uniqueRowsAreBoundedAndTheTypingRevealDoesNoFreshWork() {
        repeat(2000) { cache.prepare(BubbleInput(it.toLong(), "Unique $it", null, "14:23")) }
        assertEquals(256, cache.retainedTexts)
        val arriving = BubbleInput(2001, "New", null, "14:24")
        val prepared = cache.prepare(arriving)
        val measured = cache.textMisses
        assertSame(prepared, cache.cached(arriving))
        assertEquals(measured, cache.textMisses)
        assertNull(cache.cached(arriving.copy(body = "Edited")))
        cache.resize(window)
        assertNotNull(cache.cached(arriving))
        cache.resize(window.copy(width = 300))
        assertNull(cache.cached(arriving))
        assertEquals(0, cache.retainedTexts)
        cache.prepare(arriving)
        cache.resize(window.copy(width = 300, fontScale = 1.5f))
        assertEquals(0, cache.retainedRows)
        assertEquals(0, cache.retainedTexts)
    }
}
