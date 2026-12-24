package studio.media

import android.graphics.Bitmap
import android.graphics.Color
import android.os.Looper
import coil3.BitmapImage
import coil3.decode.DataSource
import coil3.memory.MemoryCache
import coil3.request.ErrorResult
import coil3.request.SuccessResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import studio.media.image.PackFetcher
import studio.media.image.PackImageStore
import studio.media.image.PackImages
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Suppress("MagicNumber") // Dimensions, alpha channels and byte offsets of a generated WebP fixture.
class PackImageDecodeTest {
    private val uri = "pack://mini/photo"
    private var reads = 0
    private var closes = 0

    @Test
    fun closingDuringPackOpenCannotPublishOrCacheALateDecode() {
        val bytes = fixture()
        val owner = AtomicReference<PackImages>()
        val cache = AtomicReference<MemoryCache>()
        val fetcher =
            PackFetcher { _, _ ->
                val images = owner.get()
                cache.set(assertNotNull(images.memory))
                images.close()
                tracked(bytes)
            }
        Executors.newSingleThreadExecutor().asCoroutineDispatcher().use { worker ->
            PackImages(RuntimeEnvironment.getApplication(), fetcher, worker, floorTier = true).use { images ->
                owner.set(images)
                val late =
                    runBlocking {
                        try {
                            images.load(uri, 32, 24)
                        } catch (_: CancellationException) {
                            null
                        }
                    }
                assertEquals(1, closes)
                assertNull(late)
                assertEquals(0L, cache.get().size)
                assertNull(images.memory)
            }
        }
    }

    @Test
    fun decodesSizedWebpOffMainAndReusesOnlyTheExactMemoryKey() {
        val bytes = fixture()
        withImages({ if (it == "photo") bytes else null }) { images ->
            val first = assertIs<SuccessResult>(images.load(uri, 32, 24))
            assertEquals(32, first.image.width)
            assertEquals(24, first.image.height)
            assertFalse(images.hasDiskCache)
            val again = assertIs<SuccessResult>(images.load(uri, 32, 24))
            assertEquals(DataSource.MEMORY_CACHE, again.dataSource)
            val small = assertIs<SuccessResult>(images.load(uri, 17, 11))
            assertTrue(small.image.width in 1..17 && small.image.height in 1..11)
            assertIs<ErrorResult>(images.load("pack://mini/missing", 32, 24))
            assertEquals(3, reads)
            assertEquals(2, closes)
        }
    }

    @Test
    fun onlyTheCurrentAnimationCanShrinkAndReleaseTheImageCache() {
        val bytes = fixture()
        withImages({ bytes }) { images ->
            val first = PackImageStore.FrameOwner()
            val second = PackImageStore.FrameOwner()
            assertFalse(images.reserveFrames(first, 0L))
            assertFalse(images.reserveFrames(first, Long.MAX_VALUE))
            assertTrue(images.reserveFrames(first, 512L))
            assertNull(images.memory)
            assertIs<SuccessResult>(images.load(uri, 32, 24))
            val memory = assertNotNull(images.memory)
            val reduced = memory.maxSize
            assertFalse(images.reserveFrames(second, 256L))
            images.releaseFrames(second, 512L)
            images.releaseFrames(first, 256L)
            assertEquals(reduced, memory.maxSize)
            images.releaseFrames(first, 512L)
            val full = reduced + 512L
            assertEquals(full, memory.maxSize)
            assertTrue(images.reserveFrames(second, full - 1L))
            assertEquals(1L, memory.maxSize)
            assertTrue(memory.size <= 1L)
            images.releaseFrames(second, full - 1L)
            assertEquals(full, memory.maxSize)
        }
    }

    @Test
    fun rejectingForeignSchemesAndInvalidSizesDoesNotCreateALoader() {
        withImages({ error("unwanted pack access") }) { images ->
            assertNull(images.memory)
            for (invalid in listOf(
                "https://example.invalid/a",
                "file:///demo",
                "content://mini/a",
                "pack://mini/../a",
            )) {
                assertNull(images.load(invalid, 32, 24))
                assertNull(images.prefetch(invalid, 32, 24))
            }
            assertNull(images.load(uri, 4097, 24))
            assertNull(images.load(uri, 32, 0))
            assertNull(images.load(uri, Int.MAX_VALUE, Int.MAX_VALUE))
            assertNull(images.memory)
            assertEquals(0, reads)
        }
    }

    @Test
    fun translucentPixelsSurviveAndClosingReleasesCacheWithoutRestarting() {
        val bytes = fixture()
        withImages({ bytes }) { images ->
            val result = assertIs<SuccessResult>(images.load(uri, 64, 48))
            val bitmap = assertIs<BitmapImage>(result.image).bitmap
            val readable = bitmap.copy(Bitmap.Config.ARGB_8888, false)
            assertEquals(0, Color.alpha(readable.getPixel(0, 0)))
            assertEquals(128, Color.alpha(readable.getPixel(10, 10)))
            assertEquals(255, Color.alpha(readable.getPixel(63, 47)))
            readable.recycle()
            val cache = assertNotNull(images.memory)
            assertTrue(cache.size > 0L)
            images.close()
            assertEquals(0L, cache.size)
            assertNull(images.load(uri, 64, 48))
            assertNull(images.prefetch(uri, 64, 48))
            assertNull(images.memory)
            assertEquals(1, reads)
            assertEquals(1, closes)
        }
    }

    @Test
    fun truncatedTrailingWrongTypeAndEmptyDataAreClosedAndNotCached() {
        val valid = fixture()
        val cases = listOf(byteArrayOf(), ByteArray(60) { it.toByte() }, valid.copyOf(valid.size - 1), valid + 0)
        for (bytes in cases) {
            withImages({ bytes }) { images ->
                assertIs<ErrorResult>(images.load(uri, 32, 24))
                assertTrue(assertNotNull(images.memory).keys.isEmpty())
            }
        }
        assertEquals(cases.size, closes)
    }

    private fun withImages(
        data: (String) -> ByteArray?,
        test: suspend (PackImages) -> Unit,
    ) {
        val packs =
            PackFetcher { _, asset ->
                assertFalse(Looper.myLooper() == Looper.getMainLooper())
                reads++
                data(asset.value)?.let { tracked(it) }
            }
        Executors.newSingleThreadExecutor().asCoroutineDispatcher().use { worker ->
            PackImages(RuntimeEnvironment.getApplication(), packs, worker, floorTier = true).use { images ->
                runBlocking { test(images) }
            }
        }
    }

    private fun tracked(bytes: ByteArray) =
        object : ByteArrayInputStream(bytes) {
            override fun close() {
                closes++
                super.close()
            }
        }

    private fun fixture(): ByteArray {
        val bitmap = Bitmap.createBitmap(64, 48, Bitmap.Config.ARGB_8888)
        bitmap.setPixel(10, 10, Color.argb(128, 110, 70, 220))
        bitmap.setPixel(63, 47, Color.BLUE)
        return ByteArrayOutputStream().use { out ->
            assertTrue(bitmap.compress(Bitmap.CompressFormat.WEBP_LOSSLESS, 100, out))
            bitmap.recycle()
            out.toByteArray()
        }
    }
}
