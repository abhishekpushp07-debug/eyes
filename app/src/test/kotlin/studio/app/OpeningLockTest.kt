package studio.app

import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = FrameApp::class, qualifiers = "w412dp-h915dp-mdpi")
internal class OpeningLockTest {
    @get:Rule val frames = ActivityFrames()

    private enum class Stage { PREVIEW, EMPTY, TRANSPARENT, DISABLED, CLOCK, BUTTON }

    @Test
    fun onlyTheVisibleEnabledOpeningLockIsReadyWithoutClicking() {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { activity ->
            val view = ComposeView(activity.get())
            val stage = mutableStateOf(Stage.PREVIEW)
            var clicks = ZERO
            activity.get().setContentView(view)
            view.setContent { Opening(stage.value) { clicks++ } }

            fun show(next: Stage): List<SemanticsNode> {
                stage.value = next
                repeat(SETTLE) { frames.step() }
                return view.sliceNodes()
            }

            val preview = show(Stage.PREVIEW)
            assertTrue(preview.any { PREVIEW in it.labels() && it.action() != null })
            assertFalse(hasOpeningLock(true, UNLOCK, preview))

            val empty = show(Stage.EMPTY)
            assertTrue(empty.unlock().boundsInWindow.isEmpty && empty.unlock().action() != null)
            assertFalse(hasOpeningLock(true, UNLOCK, empty))

            val transparent = show(Stage.TRANSPARENT)
            assertFalse(transparent.unlock().boundsInWindow.isEmpty)
            assertEquals(HIDDEN, transparent.unlock().computeEffectiveAlpha())
            assertFalse(hasOpeningLock(true, UNLOCK, transparent))

            val disabled = show(Stage.DISABLED)
            assertTrue(SemanticsProperties.Disabled in disabled.unlock().config)
            assertFalse(hasOpeningLock(true, UNLOCK, disabled))

            val clock = show(Stage.CLOCK)
            assertEquals(UNLOCK, clock.unlock().config[SemanticsActions.OnClick].label)
            assertTrue(hasOpeningLock(true, UNLOCK, clock))
            assertFalse(hasOpeningLock(false, UNLOCK, clock))
            assertTrue(hasOpeningLock(true, UNLOCK, show(Stage.BUTTON)))
            assertEquals(ZERO, clicks)
        }
    }

    private fun List<SemanticsNode>.unlock() = single { UNLOCK in it.labels() }

    @Composable
    private fun Opening(
        stage: Stage,
        tap: () -> Unit,
    ) {
        val button = Modifier.clickable(onClick = tap)
        Column {
            BasicText(PREVIEW, button)
            when (stage) {
                Stage.PREVIEW -> Unit
                Stage.EMPTY -> BasicText(UNLOCK, Modifier.size(ZERO.dp).then(button))
                Stage.TRANSPARENT -> Box(Modifier.alpha(HIDDEN)) { BasicText(UNLOCK, button) }
                Stage.DISABLED -> BasicText(UNLOCK, Modifier.clickable(enabled = false, onClick = tap))
                Stage.CLOCK -> BasicText(CLOCK, clockAction(tap))
                Stage.BUTTON -> BasicText(UNLOCK, button)
            }
        }
    }

    private fun clockAction(tap: () -> Unit) =
        Modifier.semantics {
            onClick(UNLOCK) {
                tap()
                true
            }
        }

    private companion object {
        const val PREVIEW = "Preview"
        const val UNLOCK = "Unlock"
        const val CLOCK = "12:00"
        const val HIDDEN = 0f
        const val ZERO = 0
        const val SETTLE = 4
    }
}
