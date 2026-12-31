package studio.apps.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.timeline.ConversationSelection
import studio.apps.chat.timeline.messageOptions
import studio.apps.chat.timeline.selectMessage
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.ui.kit.StudioTheme
import studio.ui.phone.shell.LocalAnswerMiss
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Two questions, and the second of them.
internal class MessageAnswerTest {
    private val fixture = MediaSessionFixture()

    @Test
    fun onlyASeparateConfirmationCanSubmitTheVisibleMessage() {
        val pack = prompt(Target.Message(fixture.thread, LINE))
        fixture.playing(pack).use { time ->
            val graph = time.install(pack)
            val frame = time.director.state.value
            val confirm = graph.host.lex.text(LexKeys.DECISION_CONFIRM)
            val use = graph.host.lex.text(LexKeys.LIVE_MENU_USE)
            withMenu(graph, time) { view ->
                val select = checkNotNull(view.button(use).config[SemanticsActions.OnClick].action)
                assertTrue(select())
                assertTrue(select())
                view.settleChat()
                assertTrue(view.button(confirm).config.contains(SemanticsProperties.Disabled))
                time.advanceUntilIdle()
                assertSame(frame, time.director.state.value)
            }
            withMenu(graph, time) { view ->
                assertFalse(confirm in view.chatTexts())
                assertTrue(
                    view
                        .button(use)
                        .config[SemanticsActions.OnClick]
                        .action
                        ?.invoke() == true,
                )
                view.settleChat(AFTER_DOUBLE_TAP)
                assertSame(frame, time.director.state.value)
                assertTrue(
                    view
                        .button(confirm)
                        .config[SemanticsActions.OnClick]
                        .action
                        ?.invoke() == true,
                )
                time.advanceUntilIdle()
                assertTrue(time.director.state.value.view.ended)
            }
            graph.host.close()
        }
    }

    @Test
    fun aSearchNamedQuestionWithoutMessageTargetsOffersNoAnswerAction() {
        val pack = prompt(Target.Text(LINE))
        fixture.playing(pack).use { time ->
            val graph = time.install(pack)
            withMenu(graph, time) { view ->
                assertTrue(graph.host.lex.text(LexKeys.LIVE_MENU_INFO) in view.chatTexts())
                assertFalse(graph.host.lex.text(LexKeys.LIVE_MENU_USE) in view.chatTexts())
            }
            graph.host.close()
        }
    }

    @Test
    fun confirmingAnotherRevealedMessageReportsOneMissWithoutAdvancing() {
        val pack = prompt(Target.Message(fixture.thread, "Departure"))
        fixture.playing(pack).use { time ->
            val graph = time.install(pack)
            val frame = time.director.state.value
            val misses = mutableListOf<SessionState>()
            withMenu(graph, time, misses::add) { view ->
                val use = graph.host.lex.text(LexKeys.LIVE_MENU_USE)
                val confirm = graph.host.lex.text(LexKeys.DECISION_CONFIRM)
                val select = checkNotNull(view.button(use).config[SemanticsActions.OnClick].action)
                assertTrue(select())
                view.settleChat(AFTER_DOUBLE_TAP)
                assertTrue(misses.isEmpty())
                val accept = checkNotNull(view.button(confirm).config[SemanticsActions.OnClick].action)
                assertTrue(accept())
                time.advanceUntilIdle()
                assertSame(frame, misses.single())
                assertSame(frame, time.director.state.value)
            }
            graph.host.close()
        }
    }

    /** Somebody goes offline, a message comes: the phone still asks, and his yes goes to the story as it stands then. */
    @Test
    fun whateverTheStoryPublishesTheAskingStaysUntilHisYes() {
        val pack = prompt(Target.Message(fixture.thread, LINE))
        fixture.playing(pack).use { time ->
            val graph = time.install(pack)
            val before = time.director.state.value
            withMenu(graph, time) { view ->
                assertTrue(view.press(graph.host.lex.text(LexKeys.LIVE_MENU_USE)))
                view.settleChat()
                time.director.intent(Intent.SetPace(Pace.NORMAL))
                time.advanceUntilIdle()
                assertNotSame(before, time.director.state.value)
                view.settleChat(AFTER_DOUBLE_TAP)
                assertTrue(view.press(graph.host.lex.text(LexKeys.DECISION_CONFIRM)))
                time.advanceUntilIdle()
                assertTrue(time.director.state.value.view.ended)
            }
            graph.host.close()
        }
    }

    /** A search, an act in the phone, or a tool that he has put aside: he hands it in the same way. */
    @Test
    fun whicheverWayHeIsAskedTheMessageIsHandedInWhereItStands() {
        for ((present, tool) in listOf(Presentation.ACTION to null, Presentation.TOOL to "clock")) {
            val pack = prompt(Target.Message(fixture.thread, LINE), present = present, tool = tool)
            fixture.playing(pack).use { time ->
                val graph = time.install(pack)
                withMenu(graph, time) { view ->
                    assertTrue(view.press(graph.host.lex.text(LexKeys.LIVE_MENU_USE)))
                    view.settleChat(AFTER_DOUBLE_TAP)
                    assertTrue(view.press(graph.host.lex.text(LexKeys.DECISION_CONFIRM)))
                    time.advanceUntilIdle()
                    assertTrue(time.director.state.value.view.ended, "$present $tool")
                }
                graph.host.close()
            }
        }
    }

    /** Nobody tells him that his yes was lost, so it is not lost. */
    @Test
    fun aYesInAMomentWhenTheStoryDoesNotWaitCountsWhenItDoes() {
        val pack = prompt(Target.Message(fixture.thread, LINE))
        fixture.playing(pack).use { time ->
            val graph = time.install(pack)
            withMenu(graph, time) { view ->
                assertTrue(view.press(graph.host.lex.text(LexKeys.LIVE_MENU_USE)))
                view.settleChat(AFTER_DOUBLE_TAP)
                val confirm = view.button(graph.host.lex.text(LexKeys.DECISION_CONFIRM))
                val yes = checkNotNull(confirm.config[SemanticsActions.OnClick].action)
                time.director.intent(Intent.Pause)
                time.advanceUntilIdle()
                assertTrue(yes())
                view.settleChat()
                val open = time.director.state.value.interaction
                assertEquals(FIRST, open?.index)
                time.director.intent(Intent.Resume)
                time.advanceUntilIdle()
                view.settleChat()
                time.advanceUntilIdle()
                assertTrue(time.director.state.value.view.ended)
            }
            graph.host.close()
        }
    }

    /** Both questions want the same message. The first one is answered somewhere else while he still thinks. */
    @Test
    fun aYesToTheLastQuestionNeverAnswersTheNextOne() {
        val pack = prompt(Target.Message(fixture.thread, LINE), questions = 2)
        fixture.playing(pack).use { time ->
            val graph = time.install(pack)
            val confirm = graph.host.lex.text(LexKeys.DECISION_CONFIRM)
            withMenu(graph, time) { view ->
                assertTrue(view.press(graph.host.lex.text(LexKeys.LIVE_MENU_USE)))
                view.settleChat(AFTER_DOUBLE_TAP)
                val late = checkNotNull(view.button(confirm).config[SemanticsActions.OnClick].action)
                val row = time.shownRow()
                time.director.intent(Intent.Play(Input.Submit(FIRST, fixture.thread, row.seq)))
                time.advanceUntilIdle()
                assertTrue(late(), "His finger is faster than the next frame")
                time.advanceUntilIdle()
                view.settleChat(AFTER_DOUBLE_TAP)
                val open = time.director.state.value.interaction
                assertEquals(1, open?.index, "It waits for an answer of its own")
                assertFalse(confirm in view.chatTexts())
            }
            graph.host.close()
        }
    }

    private fun MediaSession.shownRow() =
        director.state.value.view
            .items(fixture.context)
            .single() as Item.Bubble

    private fun ComposeView.press(label: String): Boolean =
        button(label).config[SemanticsActions.OnClick].action?.invoke() == true

    private fun prompt(
        target: Target,
        questions: Int = 1,
        present: Presentation = Presentation.TOOL,
        tool: String? = "search",
    ): EpisodePack {
        val peer = fixture.cast.contacts.first { it.kind != ContactKind.ME }
        val option = OptionDef("Done", targets = listOf(target))
        val ask = InteractionDef(present, tool, Resolution.COMMIT, "Find", null, listOf(option))
        val script =
            listOf(Op.Enter(fixture.context), Op.Say(peer.id, Body.Text(LINE))) + List(questions, Op::Ask) +
                Op.Lock("", true)
        return EpisodePack(fixture.pack.header, script, List(questions) { ask })
    }

    private fun MediaSession.install(pack: EpisodePack): InstalledChat {
        director.intent(Intent.SetPace(Pace.INSTANT))
        director.intent(Intent.Unlock())
        director.intent(Intent.Focus(fixture.context))
        advanceUntilIdle()
        return InstalledChat(director, fixture.title, pack)
    }

    private fun withMenu(
        graph: InstalledChat,
        time: MediaSession,
        miss: (SessionState) -> Unit = { error("Unexpected miss") },
        play: (ComposeView) -> Unit,
    ) {
        val row = time.shownRow()
        val selection = ConversationSelection {}
        withConversation(content = {
            StudioTheme {
                Column {
                    BasicText(LINE, Modifier.selectMessage(row.seq.toLong(), selection.state, "Options"))
                    CompositionLocalProvider(LocalAnswerMiss provides miss) {
                        selection.messageOptions(graph.host, fixture.thread, row, { error("Save") }, { error("Info") })
                    }
                }
            }
        }) { view ->
            val action = view.chatNodes().mapNotNull { it.config.getOrNull(SemanticsActions.OnLongClick)?.action }
            assertTrue(action.single()())
            view.settleChat()
            play(view)
        }
    }

    private fun ComposeView.button(label: String): SemanticsNode =
        chatNodes().single { node ->
            node.config
                .getOrNull(SemanticsProperties.Text)
                .orEmpty()
                .any { it.text == label }
        }

    private companion object {
        const val FIRST = 0
        const val AFTER_DOUBLE_TAP = 24
        const val LINE = "Arrival"
    }
}
