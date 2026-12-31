package studio.ui.phone

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AnswerPrompt
import studio.ui.phone.plugin.rememberAnswerPrompt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The lowest phone and the largest letters: whatever page he is on, the word that confirms comes to him, each time that he marks a thing. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ConfirmInSightTest {
    private lateinit var prompt: AnswerPrompt

    @Test
    fun itComesUpFromUnderAnyPageThatScrolls() {
        val page = ScrollState(TOP)
        withShell({
            StudioTheme(reduceMotion = true) {
                CompositionLocalProvider(LocalDensity provides Density(MDPI, LARGEST)) {
                    Column(Modifier.requiredSize(WIDTH.dp, HEIGHT.dp).verticalScroll(page)) {
                        Spacer(Modifier.height(TALL.dp))
                        val selection = rememberAnswerPrompt()
                        SideEffect { prompt = selection }
                        selection.Show()
                    }
                }
            }
        }) { view ->
            for (thing in listOf("One", "Two", "Two")) {
                page.dispatchRawDelta(-TALL.toFloat())
                view.settleShell()
                assertEquals(TOP, page.value)
                prompt.select(thing) {}
                view.settleShell(AFTER_DOUBLE_TAP)
                assertTrue(view.confirm() >= FINGER, "$thing: ${view.confirm()}")
            }
        }
    }

    /** How much of it can be seen and touched. */
    private fun ComposeView.confirm(): Float =
        shellNodes()
            .single { node -> node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == "Confirm" } == true }
            .boundsInRoot.height

    private companion object {
        const val TOP = 0
        const val MDPI = 1f
        const val LARGEST = 2f
        const val WIDTH = 360
        const val HEIGHT = 568
        const val TALL = 2_000
        const val FINGER = 48f
        const val AFTER_DOUBLE_TAP = 30
    }
}
