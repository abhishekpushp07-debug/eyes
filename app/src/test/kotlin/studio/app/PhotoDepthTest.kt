package studio.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import studio.apps.chat.media.LocalPhotoAtRest
import studio.apps.chat.media.LocalPhotoViewer
import studio.engine.session.PackSource
import studio.kernel.AssetId
import studio.kernel.Hash
import studio.kernel.Outcome
import studio.kernel.TitleId
import studio.render.fx.LocalFxAllowance
import studio.render.fx.depth.LocalTilt
import studio.render.fx.depth.Tilt
import studio.render.fx.governor.Allowance
import studio.testkit.TestDispatchers
import studio.ui.kit.StudioTheme
import studio.ui.kit.effects.DeviceTier
import studio.ui.kit.effects.LocalDeviceTier
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = FrameApp::class)
internal class PhotoDepthTest {
    @get:Rule
    val frames = ActivityFrames()

    private val tilt = CountTilt()
    private var reads = NONE
    private var rest by mutableStateOf(true)
    private val state = { rest }
    private var viewer by mutableStateOf(false)
    private var tier by mutableStateOf(DeviceTier.LOW)
    private var reduced by mutableStateOf(true)
    private var allowance by mutableStateOf(NONE)
    private val source = mutableStateOf<Bitmap?>(image())

    private fun checkCounts(
        loads: Int,
        subscriptions: Int,
    ) {
        repeat(FRAMES) { frames.step() }
        assertEquals(loads, reads)
        assertEquals(subscriptions, tilt.active)
    }

    @Test
    fun aBrokenLockPreservesHomeAndNeverAnimatesIt() =
        runTest {
            val bytes = ByteArrayOutputStream()
            assertTrue(image().compress(Bitmap.CompressFormat.PNG, LOSSLESS, bytes))
            val home = AssetId("home")
            val packs =
                object : PackSource by TestPacks(emptyList()) {
                    override fun openAsset(
                        title: TitleId,
                        asset: AssetId,
                    ): Outcome<InputStream> =
                        Outcome.Ok((if (asset == home) bytes.toByteArray() else byteArrayOf()).inputStream())
                }
            val graph = TestGraph(TestDispatchers(testScheduler), packs).graph
            val pair = assertNotNull(graph.wallpapers(MINI_ID, AssetId("lock"), home, IntSize(SIDE, SIDE)))
            val still = assertNotNull(pair.home)
            assertEquals(SIDE, still.height)
            assertSame(Modifier, LockWallpaper(pair.locked, still, still).motion())
            assertNull(pair.locked)
        }

    @Test
    fun aMapIsBoundOnlyToItsOwnPictureAndFailureLeavesTheStill() {
        val bytes = ByteArrayOutputStream()
        assertTrue(image().compress(Bitmap.CompressFormat.PNG, LOSSLESS, bytes))
        val key = AssetId("window")
        val hash = Hash.sha256(bytes.toByteArray())
        val pack = TestPacks().installed(TitleId("mini"))
        val mapped = pack.copy(assets = mapOf("window.depth" to hash.hex))
        assertEquals(hash, mapped.depthHash(key))
        assertNull(mapped.depthHash(AssetId("wall")))
        assertNull(pack.copy(assets = mapOf("window.depth" to "invalid")).depthHash(key))
        val depth = assertNotNull(sampledBitmap(SIDE) { bytes.toByteArray().inputStream() })
        assertEquals(SIDE, depth.width)
        assertEquals(SIDE / TWO, depth.height)
        assertNull(sampledBitmap(SIDE) { byteArrayOf().inputStream() })
        assertNull(sampledBitmap(SIDE) { throw IOException() })
    }

    @Test
    fun onlyAFullScreenPhotoUsesTheSensorAndGesturesDoNotReloadIt() {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            owner.get().setContent {
                StudioTheme(reduceMotion = reduced) {
                    CompositionLocalProvider(
                        LocalPhotoAtRest provides if (viewer) state else null,
                        LocalDeviceTier provides tier,
                        LocalTilt provides tilt,
                        LocalFxAllowance provides allowance,
                    ) {
                        LoadedPhoto(source, Modifier.fillMaxSize(), null) {
                            remember {
                                reads++
                                source.value
                            }
                        }
                    }
                }
            }
            checkCounts(NONE, NONE)
            viewer = true
            checkCounts(NONE, NONE)
            allowance = Allowance.MAX
            checkCounts(NONE, NONE)
            reduced = false
            checkCounts(NONE, NONE)
            tier = DeviceTier.HIGH
            checkCounts(ONE, ONE)
            rest = false
            checkCounts(ONE, NONE)
            rest = true
            checkCounts(ONE, ONE)
            viewer = false
            checkCounts(ONE, NONE)
        }
    }

    @Test
    fun aPictureFillsItsBubbleAndIsWholeInTheViewer() {
        val picture = mutableStateOf<Bitmap?>(image().apply { eraseColor(Color.RED) })
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            owner.get().setContent {
                CompositionLocalProvider(LocalPhotoViewer provides viewer) {
                    LoadedPhoto(picture, Modifier.size(SIDE.dp), null) { null }
                }
            }
            assertEquals(Color.RED, owner.corner())
            viewer = true
            assertNotEquals(Color.RED, owner.corner())
        }
    }

    /** The picture is twice as wide as high, so in a square only a filled one reaches the corner. */
    private fun ActivityController<ComponentActivity>.corner(): Int {
        repeat(FRAMES) { frames.step() }
        val view = get().window.decorView
        val glass = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(glass))
        return glass.getPixel(ONE, ONE)
    }

    private fun image(): Bitmap = Bitmap.createBitmap(SIDE * TWO, SIDE, Bitmap.Config.ARGB_8888)

    private class CountTilt : Tilt {
        var active = NONE

        override fun subscribe(): () -> Unit {
            active++
            return { active-- }
        }

        override fun read(): Offset = Offset.Zero
    }

    private companion object {
        const val LOSSLESS = 100
        const val SIDE = 24
        const val NONE = 0
        const val ONE = 1
        const val TWO = 2
        const val FRAMES = 5
    }
}
