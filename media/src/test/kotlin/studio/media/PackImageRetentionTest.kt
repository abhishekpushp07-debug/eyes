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
            PackImageRetention({ cache }) { delay, block ->
                assertEquals(DELAY_MS, delay)
                scheduled.add(block)
            }
        val thumbnail = retention.track(visible, viewer = false)
        retention.track(viewer, viewer = true).close()
        val reopened = retention.track(viewer, viewer = true)
        scheduled.single().invoke()
        retention.onTrim()
        assertNotNull(cache[viewer])
        assertNull(cache[offscreen])
        assertNotNull(cache[visible])
        reopened.close()
        scheduled.last().invoke()
        assertEquals(setOf(visible), cache.keys)
        thumbnail.close()
        retention.onTrim()
        assertEquals(EMPTY, cache.size)
    }

    @Test
    fun aSharedKeySurvivesReorderedDisposalsAndAColdTrimNeverCreatesALoader() {
        val jobs = mutableListOf<() -> Unit>()
        val retention = PackImageRetention({ null }) { _, job -> jobs.add(job) }
        retention.onTrim()
        val shared = MemoryCache.Key("shared")
        val row = retention.track(shared, viewer = false)
        val first = retention.track(shared, viewer = true)
        val second = retention.track(shared, viewer = true)
        first.close()
        first.close()
        assertEquals(true, jobs.isEmpty())
        second.close()
        jobs.single().invoke()
        assertEquals(true, retention.visible(shared))
        retention.onTrim()
        row.close()
        assertEquals(false, retention.visible(shared))
        val other = retention.track(shared, viewer = true)
        retention.detach()
        other.close()
        assertEquals(ONE_PENDING_JOB, jobs.size)
    }

    private companion object {
        const val ONE_PENDING_JOB = 1
        const val EMPTY = 0L
        const val SIDE = 16
        const val BUDGET = 8192L
        const val DELAY_MS = 1000L
    }
}
