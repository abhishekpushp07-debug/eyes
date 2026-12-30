package studio.ui.phone

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.AssetId
import studio.script.model.LexKeys
import studio.script.model.Words
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.DetailTarget
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.testkit.VirtualDirector
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.kit.icons.Icons
import studio.ui.phone.NoticePlayback.Companion.app
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.media.pictureSheet
import studio.ui.phone.media.pictureSheetState
import studio.ui.phone.media.rememberPictureAnswers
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
import studio.ui.phone.shell.rememberSubmission
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** He answers in a page of the phone. What the story says to it is told in the chat that asked, so he stands there first. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class AnswerLeadTest {
    private val picture = AssetId("gate")
    private val story =
        NoticeProgram(listOf(Op.Enter(chat), Op.Say(sender, Body.Text(LINE)), Op.Ask(FIRST)), follow = true)
    private val asked =
        InteractionDef(
            Presentation.TOOL,
            "search",
            Resolution.RETRY,
            "When was it made?",
            null,
            listOf(
                answer(RIGHT, ChoiceResult.RIGHT, DetailTarget(picture, "made"), Target.App(app)),
                answer(WRONG, ChoiceResult.WRONG, DetailTarget(picture, "sent")),
            ),
        )
    private val episode = EpisodePack(story.episode.header, story.episode.ops, listOf(asked))

    private fun answer(
        reply: String,
        result: ChoiceResult,
        vararg targets: Target,
    ) = OptionDef(
        reply,
        result = result,
        targets = targets.toList(),
        outcome = listOf(Op.Say(sender, Body.Text(reply))),
    )

    @Test
    fun theRightLineOfAPictureLeadsToTheChatBeforeTheReplyIsTold() = inThePicture { it.leads("Made", RIGHT) }

    /** What the writer says to a wrong answer is told in the chat too, and there he reads why it was wrong. */
    @Test
    fun aWrongLineWithAReplyLeadsToTheReply() = inThePicture { it.leads("Sent", WRONG) }

    @Test
    fun aWrongLineThatNobodyNamedLeavesHimWithThePictureAndSaysSo() =
        inThePicture { phone ->
            phone.confirm("Device")
            assertTrue(phone.view.shellText().any { it == PAPER }, "The picture is gone")
            assertEquals(ONCE, phone.view.shellText().count { it == phone.words.text(LexKeys.TOOL_MISS_DEFAULT) })
            assertTrue(phone.chat.opened.isEmpty())
        }

    /** Papers, messages and the icons of the home screen hand in through the same door. */
    @Test
    fun whatAPaperHandsInLeadsBackLikeAPicture() =
        inThePicture { phone ->
            phone.view.tapShell(PAPER)
            phone.arrives(RIGHT)
        }

    private class Phone(
        val view: ComposeView,
        val time: VirtualDirector<TitleSession, SessionState>,
        val chat: Chat,
    ) {
        val words = Words.of("en")

        /** The press on a line only offers. */
        fun confirm(line: String) {
            view.tapShell(line)
            repeat(AFTER_DOUBLE_TAP) {
                time.advance(FRAME_MS)
                view.settleShell(ONCE)
            }
            view.tapShell("Confirm")
        }

        /** The clock of the story and that of the screen go side by side, or the story would be over before the next frame. */
        private fun goOn() =
            repeat(FRAMES) {
                time.advance(FRAME_MS)
                view.settleShell(ONCE)
            }

        fun leads(
            line: String,
            reply: String,
        ) {
            confirm(line)
            arrives(reply)
        }

        fun arrives(reply: String) {
            goOn()
            assertTrue(reply in chat.shown, "He has only seen ${chat.shown}")
            assertFalse(PAPER in view.shellText())
            assertEquals(listOf(ASKED), chat.opened, "The reply was told before he stood there")
        }
    }

    private fun inThePicture(check: (Phone) -> Unit) =
        story.session(episode).use { time ->
            val owner = time.director
            val conversation = Chat(owner)
            val plugins = Plugins(listOf(conversation, Page(owner, picture)), listOf(Card))
            val installed = PhoneInstallation(owner, story.title, plugins, time.clock) { Services }
            time.advanceUntilIdle()
            owner.intent(Intent.Unlock())
            owner.intent(Intent.Focus(chat))
            time.untilAsked()
            withShell({
                CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) {
                    StudioTheme(reduceMotion = true) { StoryPhone(installed, { null }, {}, {}) }
                }
            }) { view ->
                view.tapShell("Recorder")
                time.advance(NOW)
                check(Phone(view, time, conversation))
            }
        }

    private object Services : PlaybackServices {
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

    private class Chat(
        private val owner: TitleSession,
    ) : AppPlugin {
        override val kind = "chat"
        override val defaultIcon get() = Icons.Phone
        override val labelKey = "inbox"

        /** How many rows were told whenever a conversation was opened. */
        val opened = mutableListOf<Int>()

        /** The words that have stood on the glass there. */
        val shown = mutableSetOf<String>()

        override fun badge(state: SessionState): Int = 0

        @Composable
        override fun Screen(
            route: AppRoute,
            host: AppPluginHost,
        ) {
            if (route.thread != chat.id) return
            remember {
                owner.state.value.view.revealed
                    .also(opened::add)
            }
            val rows =
                owner.state
                    .collectAsState()
                    .value.view
                    .items(chat)
            val words = rows.mapNotNull { ((it as? Item.Bubble)?.body as? Body.Text)?.text }
            SideEffect { shown += words }
            Column { words.forEach { BasicText(it) } }
        }
    }

    /** The details of a picture, and under them a line of a paper. */
    private class Page(
        private val owner: TitleSession,
        private val picture: AssetId,
    ) : AppPlugin {
        override val kind = "recorder"
        override val defaultIcon get() = Icons.Image
        override val labelKey = "recorder"

        override fun badge(state: SessionState): Int = 0

        @Composable
        override fun Screen(
            route: AppRoute,
            host: AppPluginHost,
        ) {
            val answers = rememberPictureAnswers(owner)
            val send = owner.rememberSubmission(owner.state.collectAsState().value)
            Column {
                pictureSheet(
                    pictureSheetState(everyLine, Words.of("en")),
                    answers = remember(answers) { answers.sheet(picture) },
                )
                BasicText(PAPER, Modifier.clickable { send?.invoke { Input.Submit(it, Target.App(app)) } })
            }
        }
    }

    private companion object {
        const val NOW = 0L
        const val FIRST = 0
        const val ONCE = 1
        const val FRAMES = 250
        const val FRAME_MS = 16L
        const val ASKED = 1
        const val AFTER_DOUBLE_TAP = 30
        const val PAPER = "A line of a paper"
        const val RIGHT = "Then nobody knows where he was."
        const val WRONG = "Look at what the file says."
        const val LINE = "He writes that it is from just now, but the sun stands low. Look at the picture, please."
    }
}
