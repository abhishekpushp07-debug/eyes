package studio.media

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Looper
import coil3.decode.DataSource
import coil3.memory.MemoryCache
import coil3.request.SuccessResult
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import studio.kernel.ContentHash
import studio.media.image.ImageSetup
import studio.media.image.PackFetcher
import studio.media.image.PackImageRetention
import studio.media.image.PackImages
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Actual Coil keys, bitmap cache and WebP decoding under intentionally low simulated memory. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Suppress("MagicNumber") // Fixed budget, action counts, local image dimensions and grace interval.
class NativeImageBudgetTest {
    private val app: Context get() = RuntimeEnvironment.getApplication()
    private val budget = ImageSetup.cacheBytes(4, floorTier = true)
    private var opens = 0
    private var closes = 0
    private var actions = 0
    private var hits = 0
    private var peak = 0L
    private val expiry = mutableListOf<() -> Unit>()

    @Test
    fun twoHundredActionsWithRealDecodesReopenWithinOneSecondAndTrimToVisibleKeys() {
        withImages { images ->
            repeat(40) { thumbnail(images, it) }
            val cache = assertNotNull(images.memory)
            assertEquals(budget, cache.maxSize)
            val retention = PackImageRetention({ images.memory }, ::schedule)
            repeat(20) { inspect(images, retention, it) }
            val grid = List(60) { thumbnail(images, it % 40) }
            assertEquals(200, actions)
            assertEquals(20, hits)
            assertTrue(peak in 1L..budget)
            assertEquals(491_520L, peak)
            val visible = grid.takeLast(2).toSet()
            assertEquals(2, visible.size)
            assertTrue(cache.keys.size > visible.size)
            val handles = visible.map { retention.track(it, viewer = false) }
            retention.onTrim()
            assertEquals(visible, cache.keys)
            val retained = cache.size
            assertTrue(retained in 1L until peak)
            assertEquals(24_576L, retained)
            assertEquals(64, opens)
            assertEquals(opens, closes)
            handles.forEach(AutoCloseable::close)
            retention.onTrim()
            assertEquals(0L, cache.size)
        }
    }

    @Test
    fun viewerWithinDimensionLimitButBeyondFloorBudgetNeverOpensAStream() {
        withImages { images ->
            assertTrue(512L * 512 * 4 > budget)
            images.prefetchViewer("pack://mini/photo", 512, 512, ContentHash("a".repeat(64)))
            assertEquals(0, opens)
            assertNull(images.memory)
            thumbnail(images, 0)
            assertEquals(1, opens)
        }
    }

    private suspend fun inspect(
        images: PackImages,
        retention: PackImageRetention,
        index: Int,
    ) {
        val key = viewer(images, index)
        val shown = retention.track(key, viewer = true)
        val cache = assertNotNull(images.memory)
        val before = cache.size
        assertNotNull(cache[key])
        actions++ // Zoom reuses the viewer decode.
        shown.close()
        actions++
        val reads = opens
        assertEquals(key, viewer(images, index))
        val reopened = retention.track(key, viewer = true)
        assertEquals(reads, opens)
        assertEquals(before, cache.size)
        expiry.removeAt(0).invoke()
        assertNotNull(cache[key])
        reopened.close()
        actions++
        expiry.removeAt(0).invoke()
        assertNull(cache[key])
    }

    private suspend fun viewer(
        images: PackImages,
        index: Int,
    ): MemoryCache.Key {
        val result = assertIs<SuccessResult>(images.load("pack://mini/p$index", 128, 96))
        if (result.dataSource == DataSource.MEMORY_CACHE) hits++
        val key = assertNotNull(result.memoryCacheKey)
        measure(images)
        return key
    }

    private suspend fun thumbnail(
        images: PackImages,
        index: Int,
    ): MemoryCache.Key {
        val result = assertIs<SuccessResult>(images.load("pack://mini/p$index", 64, 48))
        assertEquals(64, result.image.width)
        assertEquals(48, result.image.height)
        measure(images)
        return assertNotNull(result.memoryCacheKey)
    }

    private fun measure(images: PackImages) {
        val size = assertNotNull(images.memory).size
        peak = maxOf(peak, size)
        assertTrue(size <= budget)
        actions++
    }

    private fun schedule(
        after: Long,
        block: () -> Unit,
    ) {
        assertEquals(1000L, after)
        expiry.add(block)
    }

    private fun withImages(test: suspend (PackImages) -> Unit) {
        val manager = app.getSystemService(ActivityManager::class.java)
        val initial = manager.memoryClass
        val bytes = webp()
        val fetcher = PackFetcher { _, _ -> open(bytes) }
        shadowOf(manager).setMemoryClass(4)
        try {
            Executors.newSingleThreadExecutor().asCoroutineDispatcher().use { worker ->
                PackImages(app, fetcher, worker, floorTier = true).use { images ->
                    runBlocking { test(images) }
                }
            }
        } finally {
            shadowOf(manager).setMemoryClass(initial)
        }
    }

    private fun open(bytes: ByteArray): ByteArrayInputStream {
        assertFalse(Looper.myLooper() == Looper.getMainLooper())
        opens++
        return object : ByteArrayInputStream(bytes) {
            override fun close() {
                closes++
                super.close()
            }
        }
    }

    private fun webp(): ByteArray {
        val bitmap = Bitmap.createBitmap(128, 96, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.BLUE)
        return ByteArrayOutputStream().use { out ->
            assertTrue(bitmap.compress(Bitmap.CompressFormat.WEBP_LOSSLESS, 100, out))
            bitmap.recycle()
            out.toByteArray()
        }
    }
}
