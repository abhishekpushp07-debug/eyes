package studio.surfaces

import android.graphics.Bitmap
import android.os.Looper
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View.MeasureSpec
import android.view.ViewConfiguration
import android.view.ViewGroup.LayoutParams
import androidx.activity.ComponentActivity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.createLifecycleAwareWindowRecomposer
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.surfaces.compare.CompareAnswer
import studio.surfaces.compare.ImagePoint
import studio.surfaces.compare.Wipe
import studio.surfaces.compare.testDivider
import studio.surfaces.tool.LoupeState
import studio.surfaces.tool.PictureRows
import studio.surfaces.tool.pictureRowLayer
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], manifest = Config.NONE)
internal class PictureRowLayerTest {
    private val main = shadowOf(Looper.getMainLooper())
    private val state = LoupeState(Size(320f, 320f), Rect(-160f, -160f, 480f, 480f), 2f, 40f, 8f)
    private val wipe = Wipe()
    private val hits = mutableListOf<Pair<Double, Double>>()
    private val selected = mutableListOf<Int>()
    private val rows = PictureRows(List(3) { PictureRows.Entry(it + 1, it + 11, "r") })
    private val answer = CompareAnswer("scan") { _, point -> point }
    private lateinit var view: ComposeView
    private var started = 0L

    private fun mount(check: () -> Unit) {
        val picture = Bitmap.createBitmap(320, 320, Bitmap.Config.ARGB_8888)
        val layer = rows.pictureRowLayer(state, picture, { x, y ->
            hits.add(x to y)
            if (x < 0.35) null else (y * 4).toInt() + 1
        }, { answer.select(ImagePoint(it.x, it.y)) }, selected::add)
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { activity ->
            view = ComposeView(activity.get())
            val recomposer = view.createLifecycleAwareWindowRecomposer(Dispatchers.Main.immediate, activity.get().lifecycle)
            view.setParentCompositionContext(recomposer)
            activity.get().setContentView(view, LayoutParams(320, 320))
            view.setContent { Canvas(Modifier.fillMaxSize().then(layer).testDivider(wipe)) {} }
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
    }

    private fun touch(action: Int, x: Int, y: Int = 80) {
        val now = SystemClock.uptimeMillis()
        if (action == MotionEvent.ACTION_DOWN) started = now
        val event = MotionEvent.obtain(started, now, action, x.toFloat(), y.toFloat(), 0)
        event.source = InputDevice.SOURCE_TOUCHSCREEN
        view.dispatchTouchEvent(event)
        event.recycle()
        frame()
    }

    private fun hold(x: Int) {
        touch(MotionEvent.ACTION_DOWN, x)
        main.idleFor(Duration.ofMillis(ViewConfiguration.getLongPressTimeout().toLong() + 64))
        frame()
    }

    @Test fun dividerOwnsDownAndKeepsItOutsideTheHandle() = mount {
        hold(160)
        assertFalse(state.visible)
        touch(MotionEvent.ACTION_MOVE, 80)
        touch(MotionEvent.ACTION_UP, 80)
        assertEquals(0.25f, wipe.fraction)
        assertTrue(hits.isEmpty())
        assertTrue(selected.isEmpty())
        assertNull(answer.ring)
    }

    @Test fun imageKeepsGestureAcrossDividerAndHitsOnlyAtFinalZoomedCross() = mount {
        hold(80)
        assertTrue(state.visible)
        touch(MotionEvent.ACTION_MOVE, 160)
        assertTrue(hits.isEmpty())
        touch(MotionEvent.ACTION_UP, 240, 240)
        assertFalse(state.visible)
        assertEquals(0.5f, wipe.fraction)
        assertEquals(listOf(0.625 to 0.625), hits)
        assertEquals(listOf(rows.select(3)), selected)
        assertNull(answer.ring)
        hold(240)
        touch(MotionEvent.ACTION_UP, 40, 240)
        assertEquals(2, hits.size)
        assertEquals(listOf(13), selected)
    }

    @Test fun cancelledHoldAndOrphanLiftCannotSelectOrStealTheNextTap() = mount {
        hold(80)
        assertTrue(state.visible)
        touch(MotionEvent.ACTION_CANCEL, 80)
        assertFalse(state.visible)
        touch(MotionEvent.ACTION_UP, 80)
        assertTrue(hits.isEmpty())
        assertNull(answer.ring)
        touch(MotionEvent.ACTION_DOWN, 240)
        touch(MotionEvent.ACTION_UP, 240)
        assertEquals(ImagePoint(0.625f, 0.375f), answer.ring)
        assertTrue(hits.isEmpty())
        val confirmed = mutableListOf<ImagePoint>()
        assertTrue(answer.confirm(requireNotNull(answer.ring), confirmed::add) { fail() })
        assertEquals(listOf(ImagePoint(0.625f, 0.375f)), confirmed)
        hold(80)
        touch(MotionEvent.ACTION_UP, 80)
        assertEquals(listOf(12), selected)
        assertFalse(state.visible)
    }
}
