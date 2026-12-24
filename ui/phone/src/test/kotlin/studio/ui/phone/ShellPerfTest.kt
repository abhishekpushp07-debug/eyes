package studio.ui.phone

import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.phone.shell.ShadeContent
import studio.ui.phone.shell.WindowMotion
import studio.ui.phone.shell.shadePanel
import studio.ui.phone.shell.windowLayer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Four measured children and fixed frame fractions exercise both directions.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ShellPerfTest {
    private val counts = IntArray(4)
    private val progress = mutableFloatStateOf(0f)
    private val sheet = mutableFloatStateOf(0f)
    private val overlay = mutableFloatStateOf(0f)
    private val motion = WindowMotion(Rect(12f, 50f, 68f, 106f), spring(), false)
    private val shade = ShadeContent<Long>("Date", "Empty", emptyList(), Color.White, TextStyle.Default)
    private var reads = 0

    @Composable
    private fun measured(index: Int) {
        SideEffect { counts[index]++ }
        BasicText(index.toString())
    }

    @Test
    fun fourLayerChildrenSkipFrames() {
        withShell({
            Box {
                measured(0)
                measured(1)
                measured(2)
                windowLayer(motion, {
                    reads++
                    progress.floatValue
                }) { measured(3) }
                shadePanel(shade, {
                    reads++
                    sheet.floatValue
                }, { it }, {}) {}
                windowLayer(motion.copy(reduced = true), {
                    reads++
                    overlay.floatValue
                }) {}
            }
        }) { view ->
            val first = counts.toList()
            assertEquals(listOf(1, 1, 1, 1), first)
            for (layer in listOf(progress, sheet, overlay)) {
                val initial = reads
                for (fraction in listOf(.25f, .6f, 1f, .6f, .25f, 0f)) {
                    layer.floatValue = fraction
                    view.settleShell()
                    view.shellNodes()
                    assertEquals(first, counts.toList())
                }
                assertTrue(reads > initial)
            }
        }
    }
}
