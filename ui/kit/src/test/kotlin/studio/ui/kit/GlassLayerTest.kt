package studio.ui.kit

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View.MeasureSpec
import androidx.activity.ComponentActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalGraphicsContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.ui.kit.components.BottomSheet
import studio.ui.kit.components.PreparedSheetHost
import studio.ui.kit.components.Text
import studio.ui.kit.effects.DeviceTier
import studio.ui.kit.effects.GlassWallpaper
import studio.ui.kit.effects.LocalDeviceTier
import studio.ui.kit.effects.LocalGlassAllowed
import studio.ui.kit.effects.glass
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class GlassLayerTest {
    private val panels = mutableIntStateOf(NONE)
    private val enabled = mutableStateOf(true)
    private val prepared = mutableStateOf<BottomSheet?>(null)
    private val paper = mutableStateOf(image(android.graphics.Color.RED))
    private val frame = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888)
    private lateinit var layers: CountLayers

    private class CountLayers(
        val real: GraphicsContext,
    ) : GraphicsContext by real {
        val held = mutableSetOf<GraphicsLayer>()

        override fun createGraphicsLayer(): GraphicsLayer = real.createGraphicsLayer().also { held += it }

        override fun releaseGraphicsLayer(layer: GraphicsLayer) {
            check(held.remove(layer))
            real.releaseGraphicsLayer(layer)
        }
    }

    @Test
    fun sameRadiusSharesOneLayerAndAReplacementWallpaperCannotLeaveStalePixels() {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            val view = ComposeView(owner.get())
            owner.get().setContentView(view)
            view.mount()
            view.drawPanel(NONE, SOURCE)
            val red = view.drawPanel(ONE, SOURCE_AND_BLUR)
            assertEquals(red, view.drawPanel(ROWS, SOURCE_AND_BLUR))
            paper.value = image(android.graphics.Color.BLUE)
            val blue = view.drawPanel(ROWS, SOURCE_AND_BLUR)
            assertNotEquals(red, blue)
            enabled.value = false
            assertEquals(android.graphics.Color.GREEN, view.drawPanel(ROWS, NONE))
            enabled.value = true
            assertEquals(blue, view.drawPanel(ONE, SOURCE_AND_BLUR))
            view.drawPanel(NONE, SOURCE)
            view.checkPreparedSheet()
            view.disposeComposition()
            assertEquals(NONE, layers.held.size)
        }
    }

    private fun ComposeView.checkPreparedSheet() {
        prepared.value = BottomSheet("Sheet") { Text("Action") }
        for (visible in listOf(false, true, false)) {
            drawPanel(if (visible) ONE else NONE, if (visible) SOURCE_AND_BLUR else SOURCE)
            assertEquals(if (visible) ONE else NONE, layers.held.count { it.renderEffect != null })
        }
    }

    private fun ComposeView.mount() {
        setContent {
            val real = LocalGraphicsContext.current
            layers = remember(real) { CountLayers(real) }
            StudioTheme(reduceMotion = prepared.value != null) {
                CompositionLocalProvider(
                    LocalGraphicsContext provides layers,
                    LocalDeviceTier provides DeviceTier.HIGH,
                    LocalGlassAllowed provides enabled.value,
                ) {
                    GlassWallpaper({ paper.value }, { image ->
                        Image(checkNotNull(image), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    }) {
                        if (prepared.value != null) {
                            PreparedSheetHost(prepared.value, panels.intValue == ONE, {}) { Text("Underlay") }
                        } else {
                            Column(Modifier.fillMaxSize()) {
                                repeat(panels.intValue) {
                                    Box(Modifier.fillMaxWidth().weight(WEIGHT).glass(ONE, Color.Green))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun ComposeView.drawPanel(
        count: Int,
        expected: Int,
    ): Int {
        panels.intValue = count
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(FRAME_MS))
        val side = MeasureSpec.makeMeasureSpec(SIDE, MeasureSpec.EXACTLY)
        measure(side, side)
        layout(NONE, NONE, SIDE, SIDE)
        frame.eraseColor(android.graphics.Color.TRANSPARENT)
        draw(Canvas(frame))
        assertEquals(expected, layers.held.size)
        return frame.getPixel(ONE, ONE)
    }

    private fun image(color: Int) =
        Bitmap
            .createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888)
            .apply { eraseColor(color) }
            .asImageBitmap()

    private companion object {
        const val SIDE = 96
        const val FRAME_MS = 48L
        const val ROWS = 4
        const val WEIGHT = 1f
        const val NONE = 0
        const val ONE = 1
        const val SOURCE = 1
        const val SOURCE_AND_BLUR = 2
    }
}
