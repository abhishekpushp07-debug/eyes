package studio.media

import android.graphics.Bitmap
import coil3.asImage
import coil3.memory.MemoryCache
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.media.image.PackImageRetention
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class PackImageRetentionTest {
    @Test
    fun realCoilMemoryCacheDropsOnlyClosedOrOffscreenKeys() {
        val cache =
            MemoryCache
                .Builder()
                .maxSizeBytes(BUDGET)
                .weakReferencesEnabled(false)
                .build()
        val visible = MemoryCache.Key("visible")
        val offscreen = MemoryCache.Key("offscreen")
        val viewer = MemoryCache.Key("viewer")
        for (key in listOf(visible, offscreen, viewer)) {
            val bitmap = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888)
            cache[key] = MemoryCache.Value(bitmap.asImage())
        }
        val scheduled = mutableListOf<() -> Unit>()
        val retention =
            PackImageRetention(cache) { delay, block ->
                assertEquals(DELAY_MS, delay)
                scheduled.add(block)
            }
        retention.viewerOpened(viewer)
        retention.viewerClosed()
        retention.viewerOpened(viewer)
        scheduled.single().invoke()
        retention.onTrim(setOf(visible))
        assertNotNull(cache[viewer])
        assertNull(cache[offscreen])
        assertNotNull(cache[visible])
        retention.viewerClosed()
        scheduled.last().invoke()
        assertEquals(setOf(visible), cache.keys)
        retention.onTrim(emptySet())
        assertEquals(EMPTY, cache.size)
    }

    private companion object {
        const val EMPTY = 0L
        const val SIDE = 16
        const val BUDGET = 8192L
        const val DELAY_MS = 1000L
    }
}
