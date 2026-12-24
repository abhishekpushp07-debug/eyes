package studio.ui.phone

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.phone.shell.GhostKeys
import studio.ui.phone.shell.ghostKeyboard
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

// Forty measured draw updates use two distinct key positions.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class GhostKeyboardShotsTest {
    @Test
    fun fortyKeystrokesDrawWithoutInvalidatingTheParent() {
        val keys = GhostKeys("Space", Color.Gray, Color.Red, Color.Black, reduceMotion = false)
        val pressed = mutableStateOf<Char?>(null)
        var compositions = 0
        withShell({
            SideEffect { compositions++ }
            ghostKeyboard(keys) { pressed.value }
        }) { view ->
            val idle = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            val frame = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(idle))
            val target = Canvas(frame)
            repeat(40) { i ->
                pressed.value = if (i % 2 == 0) 'a' else 'p'
                view.settleShell()
                view.draw(target)
            }
            assertFalse(frame.sameAs(idle))
            assertEquals(1, compositions)
        }
    }
}
