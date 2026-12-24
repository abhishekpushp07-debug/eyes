package studio.ui.kit

import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View.MeasureSpec
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.ComposeView
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text
import studio.ui.kit.tokens.HapticSpec
import studio.ui.kit.tokens.Haptics
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class BasicsTest {
    @Test
    fun touchFeedbackNeverRecomposesTheLabelAndClicksOnlyOnRelease() {
        verifyPress(true)
        verifyPress(false)
    }

    private fun verifyPress(enabled: Boolean) {
        val feedback = mutableListOf<HapticSpec>()
        var compositions = ZERO
        var clicks = ZERO
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            val view = ComposeView(owner.get())
            owner.get().setContentView(view)
            view.setContent {
                StudioTheme {
                    CompositionLocalProvider(LocalHapticPlayer provides { feedback.add(it) }) {
                        Pressable(onClick = { clicks++ }, enabled = enabled) {
                            SideEffect { compositions++ }
                            Text("Open")
                        }
                    }
                }
            }
            val main = shadowOf(Looper.getMainLooper())
            main.idle()
            val bound = MeasureSpec.makeMeasureSpec(SIDE, MeasureSpec.EXACTLY)
            view.measure(bound, bound)
            view.layout(ZERO, ZERO, SIDE, SIDE)
            val start = SystemClock.uptimeMillis()
            view.touch(start, MotionEvent.ACTION_DOWN)
            main.idleFor(Duration.ofMillis(HOLD))
            assertEquals(ONE, compositions)
            assertEquals(ZERO, clicks)
            assertTrue(feedback.isEmpty())
            view.touch(start, MotionEvent.ACTION_UP)
            main.idleFor(Duration.ofMillis(HOLD))
            assertEquals(ONE, compositions)
            assertEquals(if (enabled) ONE else ZERO, clicks)
            assertEquals(if (enabled) listOf(Haptics.tick) else emptyList(), feedback)
        }
    }

    private fun ComposeView.touch(
        start: Long,
        action: Int,
    ) {
        val event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, CENTER, CENTER, ZERO)
        try {
            dispatchTouchEvent(event)
        } finally {
            event.recycle()
        }
    }

    private companion object {
        const val ZERO = 0
        const val ONE = 1
        const val SIDE = 240
        const val CENTER = 120f
        const val HOLD = 160L
    }
}
