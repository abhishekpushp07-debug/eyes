package studio.media

import studio.media.image.ImageRequest
import studio.media.image.PackKey
import studio.media.image.Pixels
import studio.media.image.Trim
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

// Fixture dimensions, byte budgets and action counts define a reproducible memory trace.
@Suppress("MagicNumber")
class ImageMemoryTest {
    private val budget = 8L * 64 * 48 * 4
    private val viewerBytes = 640L * 480 * 4
    private val pending = mutableListOf<() -> Unit>()
    private val alive = mutableSetOf<ByteArray>()
    private var live = 0L
    private var peak = 0L
    private var actions = 0
    private var hits = 0
    private val owner =
        Trim(
            budget,
            ::allocate,
            ::release,
        ) { millis, callback ->
            assertEquals(1000L, millis)
            pending.add(callback)
        }

    @Test
    fun twoHundredActionsRespectBudgetAndReleaseWithinOneSecond() {
        repeat(40) { scroll(it) }
        repeat(20) { inspect(it) }
        repeat(60) { scroll(it % 40) }
        assertEquals(200, actions)
        assertEquals(20, hits)
        assertEquals(budget + viewerBytes, peak)
        assertEquals(budget, live)
        val visible = setOf(thumbnail(18), thumbnail(19))
        owner.onTrim(visible, viewerOnScreen = false)
        assertEquals(visible, owner.keys)
        assertEquals(2L * 64 * 48 * 4, live)
        owner.onTrim(emptySet(), viewerOnScreen = false)
        assertEquals(0L, live)
        assertTrue(alive.isEmpty())
    }

    @Test
    fun pinnedEntriesAndInvalidRequestsNeverOvercommitOrForceAVisibleEviction() {
        repeat(8) { scroll(it) }
        val pinned = owner.keys
        assertNull(owner.thumbnail(thumbnail(9), pinned))
        assertNull(owner.thumbnail(thumbnail(0).copy(bytes = budget + 1L), emptySet()))
        assertNull(owner.thumbnail(thumbnail(0).copy(bytes = -1L), emptySet()))
        assertEquals(pinned, owner.keys)
        assertEquals(budget, peak)
    }

    @Test
    fun replacementAndTrimInvalidatePriorClose() {
        val request = thumbnail(0).copy(size = Pixels(640, 480), bytes = viewerBytes)
        assertNotNull(owner.open(request))
        owner.closeViewer()
        val other = request.copy(asset = thumbnail(1).asset)
        val next = assertNotNull(owner.open(other))
        expire()
        owner.onTrim(emptySet(), viewerOnScreen = true)
        assertSame(next, owner.open(other))
        assertEquals(viewerBytes, peak)
        owner.onTrim(emptySet(), viewerOnScreen = false)
        assertEquals(0L, live)
    }

    private fun scroll(index: Int) {
        val request = thumbnail(index)
        assertNotNull(owner.thumbnail(request, setOf(thumbnail(index - 1))))
        assertTrue(owner.cachedBytes <= budget)
        actions++
    }

    private fun inspect(index: Int) {
        val request = thumbnail(index).copy(size = Pixels(640, 480), bytes = viewerBytes)
        val first = assertNotNull(owner.open(request))
        actions++
        // Zoom scales the same decoded image, with no additional bitmap request.
        val before = live
        assertSame(first, owner.open(request))
        assertEquals(before, live)
        actions++
        owner.closeViewer()
        actions++
        assertSame(first, owner.open(request))
        hits++
        actions++
        expire()
        assertEquals(budget + viewerBytes, live)
        owner.closeViewer()
        actions++
        expire()
        assertEquals(budget, live)
    }

    private fun expire() {
        val callbacks = pending.toList()
        pending.clear()
        callbacks.forEach { it() }
    }

    private fun thumbnail(index: Int): ImageRequest {
        val key = checkNotNull(PackKey.parse("pack://mini/photo-${index.coerceAtLeast(0)}"))
        return ImageRequest(key, Pixels(64, 48), 64L * 48 * 4)
    }

    private fun allocate(request: ImageRequest): ByteArray {
        val image = ByteArray(request.bytes.toInt())
        assertTrue(alive.add(image))
        live += image.size
        peak = maxOf(live, peak)
        assertTrue(live <= budget + viewerBytes)
        return image
    }

    private fun release(image: ByteArray) {
        assertTrue(alive.remove(image))
        live -= image.size
    }
}
