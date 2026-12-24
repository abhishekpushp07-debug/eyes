package studio.ui.phone

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Rect
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.tokens.MotionTokens
import studio.ui.phone.shell.WindowMotion
import studio.ui.phone.shell.appWindow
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

    @Test
    fun backDuringOpeningRetainsVelocityUntilTheSpringTurns() {
        val open = mutableStateOf(false)
        val travel = Animatable(0f)
        val motion = WindowMotion({ Rect.Zero }, MotionTokens.Default.appOpen.spec, reduced = false, travel = travel)
        withShell({ appWindow(open.value, motion) {} }) { view ->
            open.value = true
            view.settleShell(4)
            assertTrue(travel.value in 0.001f..0.99f && travel.velocity > 0f)
            open.value = false
            view.settleShell(2)
            assertTrue(travel.velocity > 0f, "Back dropped the opening velocity")
            view.settleShell(8)
            assertTrue(travel.velocity < 0f, "The spring never reversed")
            view.settleShell(45)
            assertEquals(0f, travel.value)
            assertTrue(!travel.isRunning)
        }
    }

    @Test
    fun eachCoveredPageDisposesItsCollectorsAndRestoresOnlyOnReverse() {
        val open = mutableStateOf(false)
        val motion = WindowMotion(Rect.Zero, MotionTokens.Default.appOpen.spec, reduced = false)
        var homes = 0
        var pages = 0
        withShell({
            appWindow(open.value, motion, launcher = {
                DisposableEffect(Unit) {
                    homes++
                    onDispose { homes-- }
                }
            }) {
                DisposableEffect(Unit) {
                    pages++
                    onDispose { pages-- }
                }
            }
        }) { view ->
            assertEquals(1 to 0, homes to pages)
            open.value = true
            view.settleShell(4)
            assertEquals(1 to 1, homes to pages)
            view.settleShell(48)
            assertEquals(0 to 1, homes to pages)
            open.value = false
            view.settleShell(4)
            assertEquals(1 to 1, homes to pages)
            view.settleShell(48)
            assertEquals(1 to 0, homes to pages)
        }
        assertEquals(0 to 0, homes to pages)
    }
}
