package studio.app

import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.scrollBy
import androidx.compose.ui.semantics.semantics
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = FrameApp::class, qualifiers = "w412dp-h915dp-mdpi")
internal class SeasonOptionTest {
    @get:Rule val frames = ActivityFrames()

    @Test
    fun delayedRetryWaitsForTheEnabledChoiceWithoutScrollingTheBackground() {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { activity ->
            val view = ComposeView(activity.get())
            val ready = mutableStateOf(false)
            var scrolls = ZERO
            var clicks = ZERO
            activity.get().setContentView(view)
            view.setContent {
                Column {
                    val background =
                        Modifier.semantics {
                            scrollBy { _, _ ->
                                scrolls++
                                false
                            }
                        }
                    BasicText("Background", background)
                    BasicText(OPTION, Modifier.clickable(enabled = ready.value) { clicks++ })
                }
            }
            repeat(SETTLE) { frames.step() }
            val initial = view.sliceNodes()
            assertTrue(initial.any { SemanticsActions.ScrollBy in it.config })
            val disabled = initial.single { OPTION in it.labels() }
            assertTrue(SemanticsProperties.Disabled in disabled.config)
            assertNull(disabled.action())

            var elapsed = ZERO
            val row =
                awaitSeasonOption(OPTION, { view.sliceNodes() }) {
                    elapsed++
                    if (elapsed == RETRY_FRAME) ready.value = true
                    frames.step()
                }
            assertTrue(elapsed >= RETRY_FRAME)
            assertEquals(ZERO, scrolls)
            assertEquals(ZERO, clicks)
            assertTrue(row.action()?.invoke() == true)
            assertEquals(ONE_CLICK, clicks)
        }
    }

    private companion object {
        const val OPTION = "Try again"
        const val ZERO = 0
        const val ONE_CLICK = 1
        const val SETTLE = 4
        const val RETRY_FRAME = 2
    }
}
