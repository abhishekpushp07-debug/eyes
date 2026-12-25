package studio.ui.phone

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.AccessibilityAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsConfiguration
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.PlaybackServices
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.StoryPhone
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val FIRST = 0
private const val WORDS = "Show options"
private const val ANSWERS = "The answers in words"
private const val INSTRUMENT = "The open instrument"

/** A question can open an instrument and be answered in words. The words are one tap away everywhere. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ToolWordsTest {
    private val instruments = listOf("search", "compare", "clock", "file", "cross")

    private class Page(
        override val kind: String,
        private val text: String,
    ) : SurfacePlugin {
        @Composable
        override fun Surface(
            request: SurfaceRequest,
            host: SurfaceHost<Target>,
        ) = BasicText(text)
    }

    private object Services : PlaybackServices {
        override fun close() = Unit
    }

    @Test
    fun theIntroductionLeadsToTheWords() =
        eachInstrument(listOf(OptionDef("Yes"))) { view, _ ->
            view.tapShell(WORDS)
            assertTrue(ANSWERS in view.shellText())
        }

    @Test
    fun theOpenInstrumentLeadsToTheWords() =
        eachInstrument(listOf(OptionDef("Yes"))) { view, open ->
            open()
            assertTrue(INSTRUMENT in view.shellText())
            view.tapShell(WORDS)
            assertTrue(ANSWERS in view.shellText())
        }

    @Test
    fun theClosedBarLeadsToTheWords() =
        eachInstrument(listOf(OptionDef("Yes"))) { view, _ ->
            view.closeSheet()
            view.tapShell(WORDS)
            assertTrue(ANSWERS in view.shellText())
        }

    @Test
    fun aQuestionWithoutWordsNeverOffersThem() =
        eachInstrument(emptyList()) { view, open ->
            assertFalse(WORDS in view.shellText())
            open()
            assertTrue(INSTRUMENT in view.shellText())
            assertFalse(WORDS in view.shellText())
        }

    private fun eachInstrument(
        options: List<OptionDef>,
        check: (ComposeView, open: () -> Unit) -> Unit,
    ) {
        for (kind in instruments) {
            val script = NoticeProgram(listOf(Op.Enter(OpContext.InScene), Op.Ask(FIRST)), follow = false)
            val question = InteractionDef(Presentation.TOOL, kind, Resolution.COMMIT, "Which?", null, options)
            val episode = EpisodePack(script.episode.header, script.episode.ops, listOf(question))
            script.session(episode).use { time ->
                time.advanceUntilIdle()
                time.director.intent(Intent.Unlock())
                time.advanceUntilIdle()
                val plugins = Plugins(emptyList(), listOf(Page("card", ANSWERS), Page(kind, INSTRUMENT)))
                val phone = PhoneInstallation(time.director, script.title, plugins, time.clock) { Services }
                withShell({ StudioTheme(reduceMotion = true) { StoryPhone(phone, { null }, {}, {}) } }) { view ->
                    check(view) { view.openInstrument() }
                }
            }
        }
    }

    /** The button of the instrument stands first in its introduction. */
    private fun ComposeView.openInstrument() = act { it.getOrNull(SemanticsActions.OnClick) }

    private fun ComposeView.closeSheet() = act { it.getOrNull(SemanticsActions.Dismiss) }

    private fun ComposeView.act(find: (SemanticsConfiguration) -> AccessibilityAction<() -> Boolean>?) {
        val action = shellNodes().firstNotNullOf { find(it.config) }
        assertTrue(action.action?.invoke() == true)
        settleShell()
    }
}
