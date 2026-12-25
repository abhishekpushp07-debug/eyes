package studio.ui.phone

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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
import studio.engine.session.ViewState
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.testkit.VirtualDirector
import studio.ui.kit.StudioTheme
import studio.ui.kit.icons.Icons
import studio.ui.phone.NoticePlayback.Companion.app
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.group
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.plugin.AppPlugin
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.PlaybackServices
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.StoryPhone
import studio.ui.phone.shell.reportHistory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Fixed fixture question and viewport comparison.
internal class MountedGuidanceTest {
    @Test
    fun leavingAnOpenQuestionKeepsYourTurnAndTheHomeDotUntilTheReturn() {
        val script =
            NoticeProgram(listOf(Op.Enter(chat), Op.Say(sender, Body.Text("Opened")), Op.Ask(0)), follow = true)
        val reply =
            InteractionDef(Presentation.REPLY, null, Resolution.COMMIT, "Ready?", null, listOf(OptionDef("Yes")))
        val episode = EpisodePack(script.episode.header, script.episode.ops, listOf(reply))
        openChat(script, episode, Inbox()) { time, view ->
            val owner = time.director
            assertEquals(chat, owner.state.value.decisionContext)
            assertFalse(view.homeWaiting())
            view.tapShell("Back to inbox")
            view.update(time)
            view.openWaitingQuestion()
            view.update(time)
            assertTrue("Conversation" in view.shellText())
            assertEquals(chat, owner.state.value.director.focus)
            assertFalse(view.homeWaiting())
        }
    }

    @Test
    fun aMessageWaitingElsewherePulsesUnlessThePlayerReadsOlderOnesHere() {
        val here = listOf(Op.Enter(chat), Op.Say(sender, Body.Text("Opened")))
        val lines = here + listOf(Op.Enter(group), Op.Say(sender, Body.Text("Next")))
        for (reading in listOf(false, true)) {
            val script = NoticeProgram(lines, follow = true)
            val widths = mutableListOf<Float>()
            openChat(script, script.episode, Inbox(reading), reduceMotion = false) { time, view ->
                repeat(NUDGE_STEPS) {
                    time.advance(NUDGE_STEP_MS)
                    repeat(SETTLE_FRAMES) {
                        view.settleShell(1)
                        val pill = view.shellNodes().lastOrNull { it.noticeDescription()?.contains("Work") == true }
                        pill?.let { widths.add(it.boundsInRoot.width) }
                    }
                }
            }
            // The banner fills the page. What remains of it is the small mark that may pulse.
            val mark = widths.filter { it in 1f..HALF_A_PAGE }
            assertEquals(!reading, mark.max() > mark.min(), "Reading older messages: $reading")
        }
    }

    private fun openChat(
        script: NoticeProgram,
        episode: EpisodePack,
        inbox: Inbox,
        reduceMotion: Boolean = true,
        check: (VirtualDirector<TitleSession, SessionState>, ComposeView) -> Unit,
    ) = script.session(episode).use { time ->
        val owner = time.director
        time.advanceUntilIdle()
        owner.intent(Intent.View(ViewState(route = "app/${app.value}", openThread = chat.id)))
        owner.intent(
            Intent.Unlock(
                owner.state.value.director.notices
                    .single(),
            ),
        )
        if (reduceMotion) time.advanceUntilIdle() else time.advance(0L)
        val plugins = Plugins(listOf(inbox), listOf(Fallback))
        val installed = PhoneInstallation(owner, script.title, plugins, time.clock) { Services }
        withShell({ StudioTheme(reduceMotion = reduceMotion) { StoryPhone(installed, { null }, {}, {}) } }) { view ->
            view.update(time)
            assertTrue("Conversation" in view.shellText())
            check(time, view)
        }
    }

    private fun ComposeView.openWaitingQuestion() {
        val pill = shellNodes().single { it.noticeDescription() == "Your turn, Jo" }
        val inbox =
            shellNodes().single {
                it.config
                    .getOrNull(SemanticsProperties.Text)
                    ?.singleOrNull()
                    ?.text == "Inbox"
            }
        assertTrue(pill.boundsInRoot.bottom <= inbox.boundsInRoot.top)
        assertEquals(width / 2f, pill.boundsInRoot.center.x, absoluteTolerance = 1f)
        assertTrue(homeWaiting())
        assertTrue(pill.config[SemanticsActions.OnClick].action?.invoke() == true)
    }

    private fun ComposeView.homeWaiting(): Boolean =
        shellNodes().any { it.config.getOrNull(SemanticsProperties.StateDescription) == "Story waiting" }

    private fun ComposeView.update(time: VirtualDirector<TitleSession, SessionState>) {
        repeat(SETTLE_ITERATIONS) {
            time.advance(0L)
            settleShell(SETTLE_FRAMES)
        }
    }

    private class Inbox(
        private val reading: Boolean = false,
    ) : AppPlugin {
        override val kind = "chat"
        override val defaultIcon get() = Icons.Phone
        override val labelKey = "inbox"

        override fun badge(state: SessionState): Int = 0

        @Composable
        override fun Screen(
            route: AppRoute,
            host: AppPluginHost,
        ) {
            if (route.thread == chat.id) {
                Column {
                    BasicText("Conversation")
                    if (reading) reportHistory { true }
                    BasicText("Back to inbox", Modifier.clickable { host.nav.open(app, AppRoute(app)) })
                }
            } else {
                BasicText("Inbox")
            }
        }
    }

    private object Fallback : SurfacePlugin {
        override val kind = "card"

        @Composable
        override fun Surface(
            request: SurfaceRequest,
            host: SurfaceHost<Target>,
        ) = Unit
    }

    private object Services : PlaybackServices {
        override fun close() = Unit
    }

    private companion object {
        const val SETTLE_ITERATIONS = 3
        const val SETTLE_FRAMES = 32
        const val NUDGE_STEP_MS = 1_000L
        const val NUDGE_STEPS = 12
        const val HALF_A_PAGE = 200f
    }
}
