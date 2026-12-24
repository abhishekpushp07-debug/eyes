package studio.ui.phone

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.phone.shell.GhostKeys
import studio.ui.phone.shell.ghostKeyboard
import kotlin.test.Test
import kotlin.test.assertEquals

// Forty measured draw updates use two distinct key positions.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class GhostKeyboardShotsTest {
    @Test
    fun fortyKeystrokesDrawWithoutInvalidatingTheParent() {
        val keys = GhostKeys("Space", Color.Gray, Color.Red, Color.Black, reduceMotion = false)
        val pressed = mutableStateOf<Char?>(null)
        var compositions = 0
        withShell({
            SideEffect { compositions++ }
            Box { ghostKeyboard(keys) { pressed.value } }
        }) { view ->
            val frame = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            val target = Canvas(frame)
            val row = 47 * view.resources.displayMetrics.density

            // Sample above the glyphs, inside A on the second row and P on the first.
            fun drawAndCheck(
                a: Color,
                p: Color,
            ) {
                frame.eraseColor(Color.Transparent.toArgb())
                view.draw(target)
                assertEquals(a.toArgb(), frame.getPixel(frame.width / 10, (1.25f * row).toInt()))
                assertEquals(p.toArgb(), frame.getPixel(frame.width * 19 / 20, (0.25f * row).toInt()))
            }
            drawAndCheck(keys.cap, keys.cap)
            repeat(40) { i ->
                val left = i % 2 == 0
                pressed.value = if (left) 'a' else 'p'
                view.settleShell()
                if (left) drawAndCheck(keys.highlight, keys.cap) else drawAndCheck(keys.cap, keys.highlight)
            }
            assertEquals(1, compositions)
        }
    }
}
