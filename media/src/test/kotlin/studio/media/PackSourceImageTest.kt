package studio.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import studio.engine.session.PackSource
import studio.kernel.AppDispatchers
import studio.kernel.AssetId
import studio.kernel.TitleId
import studio.media.image.ImageSetup
import studio.media.image.PackImageStore
import studio.media.image.PackedImage
import studio.platform.AssetPackSource
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Suppress("MagicNumber") // Synthetic pack versions, generated WebP dimensions and sampled pixels.
class PackSourceImageTest {
    private val app: Context get() = RuntimeEnvironment.getApplication()
    private val id = TitleId("imagery")
    private val asset = AssetId("sample")

    @Test
    fun aVerifiedLocalAssetDecodesAtLayoutSizeAndForeignKeysStayUnavailable() {
        val image = install(1, Color.RED)
        images { store ->
            val bitmap = assertNotNull(store.load(image, 32, 24))
            assertEquals(32, bitmap.width)
            assertEquals(24, bitmap.height)
            assertEquals(Color.RED, color(bitmap))
            assertNull(store.load(image.copy(asset = AssetId("unknown")), 32, 24))
            assertNull(store.load(image.copy(title = TitleId("missing")), 32, 24))
            assertNull(store.load(image.copy(asset = AssetId("../sample")), 32, 24))
            assertNull(store.load(image, 0, 24))
        }
    }

    @Test
    fun replacingAnEditionCannotConfuseTheCachedOrFreshBytesForTheSameAssetName() {
        val first = install(1, Color.RED)
        images { store ->
            assertEquals(Color.RED, color(assertNotNull(store.load(first, 32, 24))))
            val second = install(2, Color.BLUE)
            assertEquals(Color.BLUE, color(assertNotNull(store.load(second, 32, 24))))
            // A fresh size forces a read after replacement. Old metadata must reject new bytes.
            assertNull(store.load(first, 16, 12))
            assertEquals(Color.BLUE, color(assertNotNull(store.load(second, 16, 12))))
            store.close()
            assertNull(store.load(second, 32, 24))
        }
    }

    @Test
    fun viewerBudgetRespectsTheDeviceTierAndAvoidsOpeningOversizedWarmups() {
        val floor = ImageSetup.cacheBytes(128, true)
        val reference = ImageSetup.cacheBytes(128, false)
        assertFalse(ImageSetup.fitsViewer(2048, 2048, floor))
        assertTrue(ImageSetup.fitsViewer(2048, 2048, reference))
        assertFalse(ImageSetup.fitsViewer(Int.MAX_VALUE, Int.MAX_VALUE, Long.MAX_VALUE))
        val image = install(1, Color.BLUE)
        var opens = 0
        images(onOpen = { opens++ }) { store ->
            store.prefetchViewer(image, 4097, 48)
            store.prefetchViewer(image, 0, 0)
            assertEquals(0, opens)
            store.prefetchViewer(image, 32, 24)
            assertEquals(1, opens)
            assertEquals(Color.BLUE, color(assertNotNull(store.load(image, 32, 24))))
            assertEquals(1, opens)
            store.close()
            store.prefetchViewer(image, 16, 12)
            assertEquals(1, opens)
        }
    }

    private fun images(
        onOpen: () -> Unit = {},
        test: suspend (PackImageStore) -> Unit,
    ) {
        Executors.newSingleThreadExecutor().asCoroutineDispatcher().use { worker ->
            val dispatchers = AppDispatchers(worker, worker, worker)
            val packs: PackSource = AssetPackSource(app, dispatchers, release = true)
            PackImageStore(app, { title, asset ->
                onOpen()
                packs.openAsset(title, asset)
            }, worker, floorTier = true).use { store ->
                runBlocking { test(store) }
            }
        }
    }

    private fun install(
        version: Int,
        color: Int,
    ): PackedImage = PackedImage(id, asset, InstalledMedia(app, id, asset).install(version, webp(color)))

    private fun webp(color: Int): ByteArray {
        val bitmap = Bitmap.createBitmap(64, 48, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(color)
        return ByteArrayOutputStream().use { out ->
            assertTrue(bitmap.compress(Bitmap.CompressFormat.WEBP_LOSSLESS, 100, out))
            bitmap.recycle()
            out.toByteArray()
        }
    }

    private fun color(bitmap: Bitmap): Int {
        val readable = assertNotNull(bitmap.copy(Bitmap.Config.ARGB_8888, false))
        return readable.getPixel(0, 0).also { readable.recycle() }
    }
}
