package studio.ui.phone

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.Text
import studio.ui.phone.shell.QuestionBar
import studio.ui.phone.shell.questionFrame
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class QuestionBarSemanticsTest {
    @Test
    fun buttonReadsTheFullQuestionAndDisappearsOnLock() {
        val prompt = "When did the call end?\nRead the entries.\nSelect the next message."
        val locked = mutableStateOf(false)
        withShell({
            StudioTheme(dark = false) {
                questionFrame(QuestionBar.visible(prompt, "search", locked.value)) {}
            }
        }) { view ->
            val button =
                view.shellNodes().single {
                    it.config.getOrNull(SemanticsProperties.ContentDescription) == listOf(prompt)
                }
            assertEquals(Role.Button, button.config[SemanticsProperties.Role])
            val collapsed = button.boundsInRoot.height
            assertTrue(button.config[SemanticsActions.OnClick].action?.invoke() == true)
            view.settleShell()
            val expanded = view.shellNodes().single { it.config.getOrNull(SemanticsProperties.Role) == Role.Button }
            assertEquals(listOf(prompt), expanded.config[SemanticsProperties.ContentDescription])
            assertTrue(expanded.boundsInRoot.height > collapsed)
            locked.value = true
            view.settleShell()
            assertTrue(view.shellNodes().none { it.config.getOrNull(SemanticsProperties.ContentDescription) != null })
        }
    }

    /** What he unfolds lies over the page and moves nothing. What lies open by itself leaves the page its name and its way back. */
    @Test
    fun onlyALineThatLiesOpenByItselfPushesThePageDown() {
        for (opens in listOf(false, true)) {
            val asks = "What do you show him?"
            withShell({
                StudioTheme(dark = false) {
                    val bar = QuestionBar.visible(asks, "search", locked = false, opens)
                    questionFrame(bar, actions = { Text("Say nothing") }) { Text("Ida") }
                }
            }) { view ->
                fun top(words: String) =
                    view
                        .shellNodes()
                        .single {
                            words in
                                it.config
                                    .getOrNull(
                                        SemanticsProperties.Text,
                                    ).toString()
                        }.boundsInRoot

                fun line() =
                    view.shellNodes().single {
                        it.config.getOrNull(SemanticsProperties.ContentDescription) ==
                            listOf(asks)
                    }
                val before = top("Ida").top
                if (opens) assertTrue(before >= top("Say nothing").bottom, "the word lies over the page")
                assertTrue(line().config[SemanticsActions.OnClick].action?.invoke() == true)
                view.settleShell()
                assertEquals(!opens, view.shellNodes().any { "Say nothing" in it.config.toString() })
                assertEquals(opens, top("Ida").top < before, "only what lay open by itself gives its room back")
            }
        }
    }
}
