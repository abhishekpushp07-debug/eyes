package studio.ui.phone

import androidx.activity.ComponentActivity
import androidx.compose.animation.core.snap
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AnswerPrompt
import studio.ui.phone.plugin.rememberAnswerPrompt
import studio.ui.phone.shell.rememberShadePull
import studio.ui.phone.shell.shadeLayer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class AnswerAccessTest {
    private lateinit var prompt: AnswerPrompt
    private val answers = mutableListOf<String>()

    @Test
    fun aShadeRoundTripRetiresConfirmationWithoutLosingTheOffer() =
        withPromptAndShade { activity, view ->
            val retained = view.offer()
            val handle = view.shellNodes().single { SemanticsActions.CustomActions in it.config }
            assertTrue(handle.config[SemanticsActions.CustomActions].single().action())
            assertFalse(retained())
            view.settleShell()
            assertTrue("Panel" in view.shellText())
            assertFalse(retained())
            activity.get().onBackPressedDispatcher.onBackPressed()
            view.settleShell()
            assertFalse("Panel" in view.shellText())
            view.checkFreshConfirmation(retained)
        }

    @Test
    fun immediateActivityResumeRequiresAFreshConfirmation() =
        withPromptAndShade { activity, view ->
            val retained = view.offer()
            activity.pause().resume()
            assertFalse(retained())
            view.settleShell()
            view.checkFreshConfirmation(retained)
        }

    private fun ComposeView.checkFreshConfirmation(retained: () -> Boolean) {
        assertFalse(retained())
        assertTrue(answers.isEmpty())
        assertTrue(prompt.visible)
        val fresh = confirmation()
        assertTrue(fresh())
        assertFalse(fresh())
        assertEquals(listOf(FIRST), answers)
    }

    private fun withPromptAndShade(check: (ActivityController<ComponentActivity>, ComposeView) -> Unit) {
        withShellActivity({
            StudioTheme {
                val pull = rememberShadePull { snap() }
                shadeLayer(pull, {
                    Column {
                        BasicText("Status", pull.handle)
                        val selection = rememberAnswerPrompt()
                        SideEffect { prompt = selection }
                        selection.Show()
                    }
                }) { BasicText("Panel") }
            }
        }, check = check)
    }

    private fun ComposeView.offer(): () -> Boolean {
        prompt.select(FIRST) { answers.add(FIRST) }
        settleShell(AFTER_DOUBLE_TAP)
        assertTrue("Answer with this? $FIRST" in shellText())
        return confirmation()
    }

    private fun ComposeView.confirmation(): () -> Boolean {
        val target = shellNodes().single { SemanticsActions.OnClick in it.config }
        assertFalse(SemanticsProperties.Disabled in target.config)
        return checkNotNull(target.config[SemanticsActions.OnClick].action)
    }

    private companion object {
        const val FIRST = "Line one"
        const val AFTER_DOUBLE_TAP = 28
    }
}
