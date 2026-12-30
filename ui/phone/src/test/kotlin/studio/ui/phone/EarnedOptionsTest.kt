package studio.ui.phone

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import kotlinx.collections.immutable.persistentListOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.query.OptionView
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.AssetId
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.PrimaryButton
import studio.ui.phone.plugin.PlaybackServices
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.LocalAnswerMiss
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.PhoneTools
import studio.ui.phone.shell.StoryPhone
import studio.ui.phone.shell.ToolChoices
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Who has answered wrongly often enough finds the written answers without searching for them. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class EarnedOptionsTest {
    private val offer = Lexicons.defaults.text(LexKeys.DECISION_SHOW_OPTIONS)

    private fun play(
        needed: Int,
        check: ComposeView.() -> Unit,
    ) {
        val script = NoticeProgram(listOf(Op.Enter(OpContext.InScene), Op.Ask(FIRST)), follow = false)
        val answer = OptionDef("There", targets = listOf(Target.Hotspot(AssetId("room"), "there")))
        val question = InteractionDef(Presentation.TOOL, KIND, Resolution.COMMIT, PROMPT, null, listOf(answer))
        script.session(EpisodePack(script.episode.header, script.episode.ops, listOf(question))).use { time ->
            time.advanceUntilIdle()
            time.director.intent(Intent.Unlock())
            time.advanceUntilIdle()
            val tools = PhoneTools(time.clock, choices = After(needed))
            val plugins = Plugins(emptyList(), listOf(KIND, "card").map { Room(it, time.director) })
            val phone = PhoneInstallation(time.director, script.title, plugins, tools) { Services }
            withShell({ StudioTheme(reduceMotion = true) { StoryPhone(phone, { null }, {}, {}) } }) { view ->
                val open = view.shellNodes().mapNotNull { it.config.getOrNull(SemanticsActions.OnClick)?.action }
                assertTrue(open.single()())
                view.settleShell()
                view.check()
            }
        }
    }

    private fun ComposeView.offered() = offer in shellText()

    private fun ComposeView.touchBar() {
        val bar = shellNodes().single { it.noticeDescription() == PROMPT }
        assertEquals(true, bar.config[SemanticsActions.OnClick].action?.invoke())
        settleShell()
    }

    @Test
    fun whatCameInsideTheToolLiesOpenWhenHeIsBack() =
        play(needed = TWICE) {
            tapShell(MISS)
            tapShell(BACK)
            assertFalse(offered(), "one miss is not enough")
            touchBar()
            tapShell(KIND)
            tapShell(MISS)
            tapShell(BACK)
            assertTrue(offered(), "he has to find it himself")
            touchBar()
            assertFalse(offered(), "he can fold it")
        }

    @Test
    fun whatWasThereFromTheBeginningStaysFolded() =
        play(needed = NEVER) {
            tapShell(MISS)
            tapShell(BACK)
            assertFalse(offered())
            touchBar()
            assertTrue(offered())
        }

    /** The written answers come after so many misses, as the real choices of a title do. */
    private class After(
        private val needed: Int,
    ) : ToolChoices {
        private var misses by mutableStateOf(FIRST)

        override fun missed(frame: SessionState) {
            misses++
        }

        override fun options(frame: SessionState) =
            if (misses < needed) persistentListOf() else persistentListOf(OptionView(FIRST, "There", false))

        override fun confirm(
            frame: SessionState,
            option: OptionView,
            completed: (Boolean) -> Unit,
        ) = false
    }

    private class Room(
        override val kind: String,
        private val owner: TitleSession,
    ) : SurfacePlugin {
        @Composable
        override fun Surface(
            request: SurfaceRequest,
            host: SurfaceHost<Target>,
        ) {
            val miss = LocalAnswerMiss.current
            Column {
                PrimaryButton(MISS, { miss(owner.state.value) })
                PrimaryButton(BACK, host::dismiss)
            }
        }
    }

    private object Services : PlaybackServices {
        override fun close() = Unit
    }

    private companion object {
        const val FIRST = 0
        const val NEVER = 0
        const val TWICE = 2
        const val KIND = "place"
        const val PROMPT = "How wide is it?"
        const val MISS = "Wrong"
        const val BACK = "Out"
    }
}
