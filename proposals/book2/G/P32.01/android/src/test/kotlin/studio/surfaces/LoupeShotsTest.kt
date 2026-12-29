package studio.surfaces

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Looper
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View.MeasureSpec
import android.view.ViewConfiguration
import android.view.ViewGroup.LayoutParams
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.createLifecycleAwareWindowRecomposer
import kotlinx.coroutines.Dispatchers
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.surfaces.tool.LoupeLayer
import studio.surfaces.tool.LoupeState
import java.time.Duration

/** Native Canvas pixels from synthetic gestures. Studio SHOT goldens remain separate. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], manifest = Config.NONE)
internal class LoupeShotsTest {
    private val screen = Bitmap.createBitmap(320, 320, Bitmap.Config.ARGB_8888)
    private val canvas = Canvas(screen)
    private val main = shadowOf(Looper.getMainLooper())
    private val rings = mutableListOf<Offset>()
    private lateinit var view: ComposeView
    private lateinit var state: LoupeState
    private var mounts = 0
    private var started = 0L

    private fun mount(zoom: Int = 1, shader: Boolean = true, check: () -> Unit) {
        val origin = 160 - 160 * zoom
        val size = Size(320f, 320f)
        val area = Rect(Offset(origin.toFloat(), origin.toFloat()), size * zoom.toFloat())
        state = LoupeState(size, area, zoom.toFloat(), 40f, 8f)
        val picture = Bitmap.createBitmap(320, 320, Bitmap.Config.ARGB_8888)
        picture.eraseColor(Color.CYAN)
        Canvas(picture).drawRect(164f, 0f, 168f, 320f, Paint().apply { color = Color.RED })
        val layer = LoupeLayer(state, picture, shader)
        val image = picture.asImageBitmap()
        val extent = IntSize(320 * zoom, 320 * zoom)
        val offset = IntOffset(origin, origin)
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { activity ->
            view = ComposeView(activity.get())
            // Route pointer timeouts through the same main looper as synthetic frames.
            val recomposer = view.createLifecycleAwareWindowRecomposer(Dispatchers.Main.immediate, activity.get().lifecycle)
            view.setParentCompositionContext(recomposer)
            activity.get().setContentView(view, LayoutParams(320, 320))
            view.setContent {
                SideEffect { mounts++ }
                androidx.compose.foundation.Canvas(Modifier.fillMaxSize().then(layer.attach { rings.add(it) })) {
                    drawImage(image, dstOffset = offset, dstSize = extent)
                    drawCircle(androidx.compose.ui.graphics.Color.Magenta, 6f, Offset(160f, 160f))
                }
            }
            repeat(2) { frame() }
            check()
        }
    }

    private fun frame() {
        main.idleFor(Duration.ofMillis(32))
        val spec = MeasureSpec.makeMeasureSpec(320, MeasureSpec.EXACTLY)
        view.measure(spec, spec)
        view.layout(0, 0, 320, 320)
        (view.getChildAt(0) as RootForTest).measureAndLayoutForTest()
        view.draw(canvas)
    }

    private fun touch(action: Int, x: Int = 160, y: Int = 160) {
        val now = SystemClock.uptimeMillis()
        if (action == MotionEvent.ACTION_DOWN) started = now
        val event = MotionEvent.obtain(started, now, action, x.toFloat(), y.toFloat(), 0)
        event.source = InputDevice.SOURCE_TOUCHSCREEN
        view.dispatchTouchEvent(event)
        event.recycle()
        frame()
    }

    private fun hold(y: Int = 160) {
        touch(MotionEvent.ACTION_DOWN, y = y)
        assertFalse(state.visible)
        main.idleFor(Duration.ofMillis(ViewConfiguration.getLongPressTimeout().toLong() + 64))
        frame()
        assertTrue("hold timeout = ${ViewConfiguration.getLongPressTimeout()}, mounts = $mounts", state.visible)
    }

    @Test fun tapPanCancelAndFinalReleaseHaveDistinctOutcomes() = mount {
        touch(MotionEvent.ACTION_DOWN)
        touch(MotionEvent.ACTION_UP)
        assertEquals(listOf(Offset(0.5f, 0.5f)), rings)
        touch(MotionEvent.ACTION_DOWN)
        touch(MotionEvent.ACTION_MOVE, 80)
        touch(MotionEvent.ACTION_UP, 80)
        hold()
        touch(MotionEvent.ACTION_CANCEL)
        assertFalse(state.visible)
        assertEquals(1, rings.size)
        hold()
        touch(MotionEvent.ACTION_MOVE, 100)
        touch(MotionEvent.ACTION_UP, 80, 240)
        assertEquals(Offset(0.25f, 0.75f), rings.last())
        assertEquals(2, rings.size)
        assertFalse(state.visible)
    }

    @Test fun sixtyDragsMovePixelsWithoutRecomposition() {
        val existing = Recomposer.runningRecomposers.value
        mount {
            hold()
            val recomposer = (Recomposer.runningRecomposers.value - existing).single()
            val before = recomposer.changeCount
            val initial = mounts
            assertTrue(initial > 0)
            repeat(60) {
                val x = if (it % 2 == 0) 120 else 210
                touch(MotionEvent.ACTION_MOVE, x)
                assertEquals(Offset(x.toFloat(), 160f), state.focus)
                assertTrue(Color.red(screen.getPixel(x, 112)) > 0)
                assertEquals(Color.CYAN, screen.getPixel(330 - x, 112))
            }
            assertEquals(initial, mounts)
            assertEquals(before, recomposer.changeCount)
            assertTrue(rings.isEmpty())
            touch(MotionEvent.ACTION_UP, 210)
            assertEquals(Offset(210f / 320f, 0.5f), rings.single())
        }
    }

    @Test fun bothSamplersMagnifyOnlyThePictureAtOneAndTwoTimesZoom() {
        for (zoom in 1..2) for (shader in listOf(true, false)) mount(zoom, shader) {
            hold()
            assertEquals(Color.MAGENTA, screen.getPixel(160, 160))
            assertEquals(Color.CYAN, screen.getPixel(155, 107))
            assertEquals(Color.RED, screen.getPixel(160 + 12 * zoom, 120))
            assertEquals(Color.CYAN, screen.getPixel(160 + 12 * (3 - zoom), 120))
            touch(MotionEvent.ACTION_UP)
            assertEquals(Offset(0.5f, 0.5f), rings.last())
        }
    }

    @Test fun flippedLensClipsTheCircleAndLeavesOutOfImagePixelsDark() = mount {
        hold(8)
        assertEquals(Offset(160f, 56f), state.center)
        assertEquals(Color.RED, screen.getPixel(172, 62))
        assertEquals(Color.BLACK, screen.getPixel(170, 28))
        assertEquals(Color.CYAN, screen.getPixel(194, 22))
        touch(MotionEvent.ACTION_UP, y = 8)
        assertEquals(Offset(0.5f, 8f / 320f), rings.single())
    }
}
