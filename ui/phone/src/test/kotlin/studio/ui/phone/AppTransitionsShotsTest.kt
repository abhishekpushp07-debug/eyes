package studio.ui.phone

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.tokens.MotionTokens
import studio.ui.phone.shell.WindowMotion
import studio.ui.phone.shell.appWindow
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

// At 16 ms per tick, ten frames exceed the 100 ms reduced-motion duration.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class AppTransitionsShotsTest {
    @Test
    fun reducedMotionExposesAndReleasesTheWindow() {
        val open = mutableStateOf(false)
        val motion = WindowMotion(Rect.Zero, MotionTokens.returning(), reduced = true)
        withShell({
            Box(Modifier.fillMaxSize().background(Color.White)) {
                appWindow(open.value, motion) { Box(Modifier.fillMaxSize().background(Color.Black)) }
            }
        }) { view ->
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            val target = Canvas(bitmap)

            fun frame(): Int {
                view.settleShell(10)
                view.shellNodes()
                view.draw(target)
                return bitmap.getPixel(10, 10)
            }
            val start = frame()
            open.value = true
            assertNotEquals(start, frame())
            open.value = false
            assertEquals(start, frame())
        }
    }

    @Test
    fun theLastThreePixelsLetTheDestinationTakeATapInBothDirections() {
        val open = mutableStateOf(false)
        val progress = Animatable(0f)
        val motion = WindowMotion({ Rect.Zero }, MotionTokens.timed(4_000), reduced = false, travel = progress)
        val taps = mutableListOf<String>()
        withShell({
            appWindow(open.value, motion, launcher = {
                Box(Modifier.fillMaxSize().clickable { taps.add("Home") })
            }) {
                Box(Modifier.fillMaxSize().clickable { taps.add("App") })
            }
        }) { view ->
            open.value = true
            view.settleShell(4)
            view.touchCenter()
            assertEquals(emptyList(), taps)
            view.finishVisibleTravel(progress, 1f)
            view.touchCenter()
            assertEquals(listOf("App"), taps)

            open.value = false
            view.settleShell(4)
            view.touchCenter()
            assertEquals(listOf("App"), taps)
            view.finishVisibleTravel(progress, 0f)
            view.touchCenter()
            assertEquals(listOf("App", "Home"), taps)
        }
    }

    private fun ComposeView.finishVisibleTravel(
        progress: Animatable<Float, AnimationVector1D>,
        destination: Float,
    ) {
        repeat(260) {
            settleShell(1)
            val remaining = abs(progress.value - destination) * maxOf(width, height)
            if (progress.isRunning && remaining < 2f) return
        }
        error("The test animation never reached its last pixels while still running")
    }

    private fun ComposeView.touchCenter() {
        val at = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(at, at, action, width / 2f, height / 2f, 0)
            try {
                dispatchTouchEvent(event)
            } finally {
                event.recycle()
            }
        }
        settleShell(1)
    }
}
