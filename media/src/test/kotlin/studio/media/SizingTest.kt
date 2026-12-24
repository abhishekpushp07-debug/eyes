package studio.media

import studio.media.image.PackKey
import studio.media.image.PhotoPrefetch
import studio.media.image.Pixels
import studio.media.image.PrefetchPriority
import studio.media.image.Sizing
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Pixel and byte literals describe independent boundary fixtures.
@Suppress("MagicNumber")
class SizingTest {
    @Test
    fun commonTargetsReuseCacheKeysWithoutOverdecoding() {
        val first = Sizing.thumbnail(Pixels(326, 244))
        assertEquals(Pixels(320, 224), first)
        assertEquals(first, Sizing.thumbnail(Pixels(331, 247)))
        assertEquals(Pixels(7, 9), Sizing.thumbnail(Pixels(7, 9)))
        assertEquals(Pixels(72, 72), Sizing.avatar(36))
        assertNull(Sizing.thumbnail(Pixels(0, 10)))
        assertNull(Sizing.avatar(-1))
    }

    @Test
    fun viewerRespectsSourceWindowAndLongSideEvenAtExtremes() {
        val big = Pixels(Int.MAX_VALUE, Int.MAX_VALUE)
        val small = Pixels(640, 480)
        assertEquals(small, Sizing.viewer(big, small))
        assertEquals(Pixels(4096, 4096), Sizing.viewer(big, big))
        assertEquals(Pixels(960, 480), Sizing.viewer(Pixels(320, 800), Pixels(8000, 4000)))
        assertEquals(Pixels(480, 960), Sizing.viewer(Pixels(800, 320), Pixels(4000, 8000)))
        assertNull(Sizing.viewer(Pixels(-1, 4), small))
        assertNull(Sizing.viewer(small, Pixels(4, 0)))
        for (source in listOf(big, small, Pixels(1, 8000), Pixels(9000, 1))) {
            for (window in listOf(big, small, Pixels(2, 3), Pixels(576, 1024))) {
                val size = checkNotNull(Sizing.viewer(window, source))
                assertTrue(size.width in 1..minOf(4096, source.width))
                assertTrue(size.height in 1..minOf(4096, source.height))
                assertTrue(size.width <= 3L * window.width && size.height <= 3L * window.height)
            }
        }
    }

    @Test
    fun oncePerAssetPerPurposeAndFailedMeasurementsDoNotCount() {
        val first = checkNotNull(PackKey.parse("pack://mini/a"))
        val other = checkNotNull(PackKey.parse("pack://second/a"))
        val requests = mutableListOf<Pair<PackKey, PrefetchPriority>>()
        val prefetch = PhotoPrefetch { key, _, priority -> requests.add(key to priority) }
        val bounds = Pixels(400, 300)
        prefetch.enterWindow(first, Pixels(0, 0))
        repeat(5) {
            prefetch.enterWindow(first, bounds)
            prefetch.reveal(first, bounds, Pixels(2000, 1500))
            prefetch.enterWindow(other, bounds)
        }
        assertEquals(
            listOf(first to PrefetchPriority.NORMAL, first to PrefetchPriority.LOW, other to PrefetchPriority.NORMAL),
            requests,
        )
    }
}
