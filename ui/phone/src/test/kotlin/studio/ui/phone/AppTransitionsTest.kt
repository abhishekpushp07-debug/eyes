package studio.ui.phone

import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.geometry.Rect
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.tokens.MotionTokens
import studio.ui.phone.shell.WindowMotion
import studio.ui.phone.shell.windowLayer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Frames include an interrupted opening and the reverse path.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class AppTransitionsTest {
    @Test
    fun layerProgressSkipsComposition() {
        val progress = mutableFloatStateOf(0f)
        val motion = WindowMotion(Rect(12f, 48f, 68f, 104f), MotionTokens.returning(), reduced = false)
        var layers = 0
        var content = 0
        withShell({
            windowLayer(motion, {
                layers++
                progress.floatValue
            }) {
                SideEffect { content++ }
            }
        }) { view ->
            val initial = layers
            for (value in listOf(.2f, .6f, .45f, .15f, 0f)) {
                progress.floatValue = value
                view.settleShell()
            }
            assertTrue(layers > initial)
            assertEquals(1, content)
        }
    }
}
