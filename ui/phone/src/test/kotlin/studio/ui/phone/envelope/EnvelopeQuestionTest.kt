package studio.ui.phone.envelope

import androidx.compose.runtime.Composable
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.query.Cases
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
import studio.ui.phone.NoticeProgram
import studio.ui.phone.noticeDescription
import studio.ui.phone.plugin.PlaybackServices
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.StoryPhone
import studio.ui.phone.shellNodes
import studio.ui.phone.shellText
import studio.ui.phone.withShell
import kotlin.test.assertEquals

/** It stands in the conversation. The phone around it does not ask for it a second time. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class EnvelopeQuestionTest {
    @Test
    fun thePhoneAroundItNeitherOpensItNorRepeatsItsQuestion() {
        assertEquals(listOf(true, false), listOf("search", Cases.ENVELOPE).map(::asks))
    }

    private fun asks(tool: String): Boolean {
        val option = listOf(OptionDef("Continue"))
        val question = InteractionDef(Presentation.TOOL, tool, Resolution.COMMIT, PROMPT, null, option)
        val story = NoticeProgram(listOf(Op.Enter(OpContext.InScene), Op.Ask(FIRST)), follow = false)
        val pack = EpisodePack(story.episode.header, story.episode.ops, listOf(question))
        var asked = false
        story.session(pack).use { time ->
            time.advanceUntilIdle()
            time.director.intent(Intent.Unlock())
            time.advanceUntilIdle()
            val phone =
                PhoneInstallation(time.director, story.title, Plugins(emptyList(), listOf(Card)), time.clock) { Quiet }
            withShell({ StudioTheme(reduceMotion = true) { StoryPhone(phone, { null }, {}, {}) } }) { view ->
                asked = PROMPT in view.shellText() || view.shellNodes().any { it.noticeDescription() == PROMPT }
            }
        }
        return asked
    }

    private object Quiet : PlaybackServices {
        override fun close() = Unit
    }

    private object Card : SurfacePlugin {
        override val kind = "card"

        @Composable
        override fun Surface(
            request: SurfaceRequest,
            host: SurfaceHost<Target>,
        ) = Unit
    }

    private companion object {
        const val FIRST = 0
        const val PROMPT = "Who had the second key?"
    }
}
