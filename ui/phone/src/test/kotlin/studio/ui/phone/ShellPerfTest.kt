package studio.ui.phone

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.StoryInstant
import studio.ui.kit.tokens.MotionTokens
import studio.ui.phone.shell.HomeApp
import studio.ui.phone.shell.HomeLayout
import studio.ui.phone.shell.IconContent
import studio.ui.phone.shell.ShadeContent
import studio.ui.phone.shell.StatusProfile
import studio.ui.phone.shell.WallpaperLayer
import studio.ui.phone.shell.WallpaperPalette
import studio.ui.phone.shell.WindowMotion
import studio.ui.phone.shell.homeScreen
import studio.ui.phone.shell.shadePanel
import studio.ui.phone.shell.statusBar
import studio.ui.phone.shell.wallpaper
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
    private val motion = WindowMotion(Rect(12f, 50f, 68f, 106f), MotionTokens.returning(), false)
    private val shade = ShadeContent<Long>("Date", "Empty", emptyList(), Color.White, TextStyle.Default)
    private var reads = 0

    private val clock = mutableStateOf(StoryInstant(365L))
    private val profile = StatusProfile("", 75, clock.value)
    private val palette = WallpaperPalette(Color.White, Color.Gray, Color.Black, 0.dp)
    private val icon = IconContent(mutableStateOf(0), Color.Blue) { SideEffect { counts[0]++ } }
    private val layout = HomeLayout(listOf(HomeApp(fixtureApp, "Inbox", null, false)), mapOf(fixtureApp to icon))

    @Test
    fun fourLayerChildrenSkipFrames() {
        withShell({
            Box {
                homeScreen(layout, TextStyle.Default, {}, {
                    wallpaper({ null }, palette, WallpaperLayer.Home) { SideEffect { counts[2]++ } }
                }) {}
                statusBar(clock, profile, TextStyle.Default, {}) { SideEffect { counts[1]++ } }
                windowLayer(motion, {
                    reads++
                    progress.floatValue
                }) {
                    SideEffect { counts[3]++ }
                    BasicText("Application")
                }
                shadePanel({ shade }, {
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
