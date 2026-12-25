package studio.ui.phone

import android.os.Bundle
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.testkit.VirtualDirector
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ToolIntroRestoreTest {
    private val script = listOf(Op.Enter(OpContext.InScene), Op.Ask(FIRST), Op.Ask(NEXT))
    private val story = NoticeProgram(script, follow = false)
    private val questions = listOf(question(PROMPT), question(LATER))
    private val episode = EpisodePack(story.episode.header, story.episode.ops, questions)

    @Test
    fun dismissedIntroductionSurvivesRecreationAndTheNextQuestionStillIntroducesItself() {
        val saved = Bundle()
        val alternating = alternatingQuestions()
        story.session(alternating).use { time ->
            time.unlock()
            withPhone(time, save = saved) { view ->
                assertTrue(PROMPT in view.shellText())
                view.dismissIntro()
                view.assertQuestionBar()
            }
        }
        story.session(alternating).use { time ->
            time.unlock()
            withPhone(time, restore = saved) { view ->
                view.assertQuestionBar()
                time.director.intent(Intent.Focus(NoticePlayback.chat))
                time.advanceUntilIdle()
                time.director.intent(Intent.Play(Input.Send))
                time.advanceUntilIdle()
                view.settleShell()
                assertTrue(LATER in view.shellText())
                view.dismissIntro()
                time.director.intent(Intent.Play(Input.Choose(NEXT, ANSWER)))
                time.advanceUntilIdle()
                view.settleShell()
                view.assertQuestionBar()
            }
        }
    }

    private fun alternatingQuestions(): EpisodePack {
        val reply = Op.Say(NoticePlayback.player, Body.Text("Ready"))
        return EpisodePack(
            episode.header,
            listOf(
                Op.Enter(OpContext.InScene),
                Op.Ask(FIRST),
                Op.Enter(NoticePlayback.chat),
                reply,
                Op.Ask(NEXT),
                reply,
                Op.Lock("Final", endsEpisode = true),
            ),
            listOf(question(PROMPT, Resolution.OPTIONAL), question(LATER)),
        )
    }

    @Test
    fun openingToolDismissesIntroductionAcrossRecreationAndReplayIsFresh() {
        val saved = Bundle()
        story.session(episode).use { time ->
            time.unlock()
            withPhone(time, save = saved) { view ->
                assertTrue(PROMPT in view.shellText())
                val open =
                    view
                        .shellNodes()
                        .mapNotNull { it.config.getOrNull(SemanticsActions.OnClick)?.action }
                        .single()
                assertTrue(open())
                view.settleShell()
                assertTrue(CLOSE in view.shellText())
            }
        }
        val replay = saved.deepCopy()
        story.session(episode).use { time ->
            time.unlock()
            withPhone(time, restore = saved) { it.assertQuestionBar() }
            time.director.intent(Intent.StartEpisode(episode.header.episode))
            time.unlock()
            withPhone(time, restore = replay) { view ->
                assertTrue(PROMPT in view.shellText())
                view.dismissIntro()
            }
        }
    }

    @Test
    fun fullScreenToolReportsAMissAndKeepsItsHintAboveTheTool() {
        story.session(episode).use { time ->
            time.unlock()
            val owner = time.director
            val misses = mutableListOf<SessionState>()
            val choices =
                object : ToolChoices by RevealedChoice(owner) {
                    override fun missed(frame: SessionState) {
                        misses.add(frame)
                    }
                }
            val tools = PhoneTools(time.clock, choices = choices)
            val plugins = Plugins(emptyList(), listOf(Tool, MissTool(owner)))
            val phone = PhoneInstallation(owner, story.title, plugins, tools) { Services }
            withShell({ StudioTheme(reduceMotion = true) { StoryPhone(phone, { null }, {}, {}) } }) { view ->
                val open = view.shellNodes().mapNotNull { it.config.getOrNull(SemanticsActions.OnClick)?.action }
                assertTrue(open.single()())
                view.settleShell()
                view.tapShell(MISS)
                assertEquals(listOf(owner.state.value), misses)
                val hint = Lexicons.defaults.text(LexKeys.TOOL_MISS_DEFAULT)
                val nodes = view.shellNodes()
                val line =
                    nodes.single {
                        it.config
                            .getOrNull(SemanticsProperties.Text)
                            ?.singleOrNull()
                            ?.text == hint
                    }
                val action = nodes.single { it.config.contains(SemanticsActions.OnClick) }
                assertFalse(line.boundsInRoot.isEmpty)
                assertTrue(line.boundsInRoot.bottom <= action.boundsInRoot.top)
                assertFalse(nodes.any { it.noticeDescription() == PROMPT })
            }
        }
    }

    private fun withPhone(
        time: VirtualDirector<TitleSession, SessionState>,
        restore: Bundle? = null,
        save: Bundle? = null,
        check: (ComposeView) -> Unit,
    ) {
        val plugins = Plugins(emptyList(), listOf(Tool))
        val installed = PhoneInstallation(time.director, story.title, plugins, time.clock) { Services }
        withShell(
            { StudioTheme(reduceMotion = true) { StoryPhone(installed, { null }, {}, {}) } },
            restore,
            save,
            check,
        )
    }

    private fun VirtualDirector<TitleSession, SessionState>.unlock() {
        advanceUntilIdle()
        director.intent(Intent.Unlock())
        advanceUntilIdle()
    }

    private fun ComposeView.assertQuestionBar() {
        assertFalse(PROMPT in shellText())
        assertTrue(shellNodes().any { it.noticeDescription() == PROMPT })
    }

    private fun ComposeView.dismissIntro() {
        val dismiss = shellNodes().mapNotNull { it.config.getOrNull(SemanticsActions.Dismiss)?.action }.single()
        assertTrue(dismiss())
        settleShell()
    }

    private fun question(
        prompt: String,
        resolution: Resolution = Resolution.COMMIT,
    ) = InteractionDef(Presentation.TOOL, "search", resolution, prompt, null, listOf(OptionDef("Continue")))

    private object Services : PlaybackServices {
        override fun close() = Unit
    }

    private class MissTool(
        private val owner: TitleSession,
    ) : SurfacePlugin {
        override val kind = "search"

        @Composable
        override fun Surface(
            request: SurfaceRequest,
            host: SurfaceHost<Target>,
        ) {
            val miss = LocalAnswerMiss.current
            PrimaryButton(MISS, { miss(owner.state.value) })
        }
    }

    private object Tool : SurfacePlugin {
        override val kind = "card"

        @Composable
        override fun Surface(
            request: SurfaceRequest,
            host: SurfaceHost<Target>,
        ) {
            PrimaryButton(CLOSE, host::dismiss)
        }
    }

    private companion object {
        const val FIRST = 0
        const val NEXT = 1
        const val ANSWER = 0
        const val PROMPT = "Find the clue"
        const val LATER = "Look for another clue"
        const val CLOSE = "Close viewer"
        const val MISS = "Try another clue"
    }
}
