package studio.ui.phone

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.ComposeView
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.PlaceId
import studio.ui.kit.StudioTheme
import studio.ui.kit.layout.PhoneFrame
import studio.ui.kit.tokens.MotionTokens
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.WindowMotion
import studio.ui.phone.shell.appWindow
import studio.ui.phone.shell.shellLayers
import studio.ui.testkit.ShotConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Exercise the two outer window classes and a return to compact dimensions.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ShellLargeScreenShotsTest {
    @Test
    fun overlaySurvivesWindowChangesAndRestoresTheScene() {
        val scene = PhoneUiState<String>(locked = false, scene = PlaceId("outside"))
        val state = mutableStateOf(scene.copy(overlay = fixtureQuestion))
        val slots = sampleSlots {}
        val sizes = listOf(ShotConfig.FoldOpen, ShotConfig(1280, 800), ShotConfig.PhoneSmall)
        withShell({
            StudioTheme { PhoneFrame { shellLayers(state::value, slots) {} } }
        }) { view ->
            for (size in sizes) {
                view.resizeShell(size.widthDp, size.heightDp)
                assertEquals(listOf("Choose"), view.shellText())
            }
            state.value = scene
            view.settleShell()
            assertEquals(listOf("outside"), view.shellText())
        }
    }

    @Test
    fun unfoldingKeepsTheOpeningWindowAndOnlyThePhoneAcceptsTaps() {
        val open = mutableStateOf(false)
        val travel = Animatable(0f)
        val motion = WindowMotion({ Rect.Zero }, MotionTokens.Default.appOpen.spec, false, travel)
        var mounts = 0
        var disposals = 0
        var taps = 0
        withShell({
            StudioTheme {
                PhoneFrame {
                    appWindow(open.value, motion) {
                        DisposableEffect(Unit) {
                            mounts++
                            onDispose { disposals++ }
                        }
                        Box(Modifier.fillMaxSize().clickable { taps++ })
                    }
                }
            }
        }) { view ->
            open.value = true
            view.settleShell(4)
            val start = travel.value
            assertTrue(start > 0f && start < 1f)
            view.resizeShell(1280, 800)
            assertTrue(travel.value > start)
            view.settleShell(48)
            assertEquals(1, mounts)
            assertEquals(0, disposals)
            view.tapColumn(12f)
            assertEquals(0, taps)
            view.tapColumn(640f)
            assertEquals(1, taps)
        }
        assertEquals(1, disposals)
    }

    private fun ComposeView.tapColumn(x: Float) {
        val start = SystemClock.uptimeMillis()
        for ((index, action) in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP).withIndex()) {
            val event = MotionEvent.obtain(start, start + 16L * index, action, x, height / 2f, 0)
            try {
                dispatchTouchEvent(event)
            } finally {
                event.recycle()
            }
        }
        settleShell()
    }
}
