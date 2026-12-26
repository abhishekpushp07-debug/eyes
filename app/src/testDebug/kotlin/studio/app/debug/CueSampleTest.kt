package studio.app.debug

import android.app.Application
import android.os.Looper
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.kit.tokens.HapticSpec
import studio.ui.kit.tokens.Haptics
import studio.ui.kit.tokens.Sounds
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = Application::class, qualifiers = "w412dp-h1280dp-mdpi")
internal class CueSampleTest {
    @Test
    fun sendPlaysOnlyTheRequestedSound() = verifySample(Sounds.send, sounds = listOf(Sounds.send))

    @Test
    fun softPlaysOnlyTheRequestedPattern() = verifySample("Soft", patterns = listOf(Haptics.soft))

    private fun verifySample(
        label: String,
        sounds: List<String> = emptyList(),
        patterns: List<HapticSpec> = emptyList(),
    ) {
        for (touch in listOf(false, true)) {
            Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
                val played = mutableListOf<String>()
                val felt = mutableListOf<HapticSpec>()
                val view = ComposeView(owner.get())
                owner.get().setContentView(view)
                view.setContent {
                    StudioTheme {
                        CompositionLocalProvider(LocalHapticPlayer provides { felt.add(it) }) {
                            CueAudition({ played.add(it) }) { error("Unexpected close") }
                        }
                    }
                }
                settle()
                val target = view.button(label)
                assertTrue(played.isEmpty() && felt.isEmpty())
                if (touch) {
                    owner.get().tap(target)
                } else {
                    assertTrue(target.config[SemanticsActions.OnClick].action?.invoke() == true)
                }
                settle()
                assertEquals(sounds, played, "touch=$touch")
                assertEquals(patterns, felt, "touch=$touch")
            }
        }
    }

    private fun ComposeView.button(label: String): SemanticsNode {
        val root = getChildAt(FIRST) as RootForTest
        val nodes = root.semanticsOwner.getAllSemanticsNodes(true)
        return nodes.single {
            val text = it.config.getOrNull(SemanticsProperties.Text)
            !it.boundsInRoot.isEmpty && SemanticsActions.OnClick in it.config &&
                text?.any { row -> row.text == label } == true
        }
    }

    private fun ComponentActivity.tap(target: SemanticsNode) {
        val point = target.boundsInWindow.center
        val start = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, point.x, point.y, NO_FLAGS)
            event.source = InputDevice.SOURCE_TOUCHSCREEN
            try {
                assertTrue(dispatchTouchEvent(event))
            } finally {
                event.recycle()
            }
            if (action == MotionEvent.ACTION_DOWN) shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(FRAME_MS))
        }
    }

    private fun settle() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(SETTLE_MS))

    private companion object {
        const val FIRST = 0
        const val NO_FLAGS = 0
        const val FRAME_MS = 16L
        const val SETTLE_MS = 160L
    }
}
