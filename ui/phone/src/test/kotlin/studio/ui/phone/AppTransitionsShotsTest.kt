package studio.ui.phone

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.tokens.MotionTokens
import studio.ui.phone.shell.WindowMotion
import studio.ui.phone.shell.appWindow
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
}
