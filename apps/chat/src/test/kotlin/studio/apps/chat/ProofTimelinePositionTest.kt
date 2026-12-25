package studio.apps.chat

import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.query.selectors
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.kernel.PinId
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.GrantMode
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PinDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ProofTimelinePositionTest {
    private val fixture = MediaSessionFixture()
    private val pin = PinId("ticket")
    private val thread = fixture.cast.threads.single()
    private val route = AppRoute(thread.host, thread.id)
    private val pack = conversation()

    @Test
    fun proofKeepsTheUnreadPositionThenLeavesTheReaderAtTheLatestMessage() {
        fixture.playing(pack).use { time ->
            open(time)
            val session = time.director
            val tools = ChatTools(proof = ProofShotPicker(pack, session.selectors))
            val graph = InstalledChat(session, fixture.title, pack, tools = tools)
            val plugin = ChatPlugins.forTitle(fixture.title).single { it.kind == "chat" }
            val divider = ChatStrings(graph.host.lex).divider(UNREAD)
            val attach = graph.host.lex.text(LexKeys.EVIDENCE_ATTACH)
            graph.host.use {
                withConversation(content = {
                    StudioTheme(reduceMotion = true) { plugin.Screen(route, graph.host) }
                }) { view ->
                    time.advanceUntilIdle()
                    view.layoutChat()
                    val position = view.dividerOffset(divider)
                    assertFalse(view.offers(attach))
                    session.intent(Intent.Play(Input.Choose(BEFORE, FIRST)))
                    time.advanceUntilIdle()
                    view.layoutChat()
                    assertTrue(view.offers(attach))
                    assertEquals(position, view.dividerOffset(divider))
                    val scroll = assertNotNull(view.timeline().config[SemanticsActions.ScrollToIndex].action)
                    assertTrue(scroll(FIRST))
                    view.layoutChat()
                    assertEquals(BOTTOM, view.offset())
                    session.intent(Intent.Play(Input.Present(PROOF, pin)))
                    time.advanceUntilIdle()
                    view.layoutChat()
                    assertEquals(
                        AFTER,
                        session.state.value.interaction
                            ?.index,
                    )
                    assertFalse(view.offers(attach))
                    assertEquals(BOTTOM, view.offset())
                }
            }
        }
    }

    private fun ComposeView.timeline() =
        chatNodes().single { it.config.contains(SemanticsActions.ScrollToIndex) && !it.boundsInRoot.isEmpty }

    private fun ComposeView.offset(): Float = timeline().config[SemanticsProperties.VerticalScrollAxisRange].value()

    // A reverse timeline measures from its bottom edge, which moves with the controls underneath it.
    private fun ComposeView.dividerOffset(label: String): Float {
        val divider =
            chatNodes().single { node ->
                !node.boundsInRoot.isEmpty &&
                    node.config
                        .getOrNull(SemanticsProperties.Text)
                        .orEmpty()
                        .any { it.text == label }
            }
        return timeline().boundsInRoot.bottom - divider.boundsInRoot.top
    }

    private fun ComposeView.offers(label: String): Boolean =
        chatNodes().any { node ->
            !node.boundsInRoot.isEmpty &&
                node.config
                    .getOrNull(SemanticsActions.CustomActions)
                    .orEmpty()
                    .any { it.label == label }
        }

    private fun open(time: MediaSession) {
        val session = time.director
        session.intent(Intent.SetPace(Pace.INSTANT))
        session.intent(Intent.Unlock())
        session.intent(Intent.Focus(fixture.context))
        time.advanceUntilIdle()
        val frame = session.state.value
        val lastRead =
            frame.view
                .items(fixture.context)
                .dropLast(UNREAD)
                .last()
        session.intent(Intent.Read(thread.id, lastRead.seq, frame.playback))
        time.advanceUntilIdle()
    }

    private fun conversation(): EpisodePack {
        val sender =
            fixture.cast.contacts
                .first { it.kind != ContactKind.ME }
                .id
        val next = InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "Next", null, listOf(OptionDef("Go")))
        val answer = OptionDef("Ticket", pins = listOf(pin))
        val proof = InteractionDef(Presentation.PROOF, null, Resolution.PATIENCE, "Show", null, listOf(answer))
        val steps =
            buildList {
                add(Op.Enter(fixture.context))
                add(Op.Grant(pin, GrantMode.AUTO))
                repeat(MESSAGES) { add(Op.Say(sender, Body.Text("Received $it"))) }
                add(Op.Ask(BEFORE))
                add(Op.Ask(PROOF))
                add(Op.Ask(AFTER))
                add(Op.Lock("Done", true))
            }
        val pins = listOf(PinDef(pin, "Platform ticket", ""))
        return EpisodePack(fixture.pack.header, steps, listOf(next, proof, next), pins = pins).withHashes()
    }

    private companion object {
        const val FIRST = 0
        const val BOTTOM = 0f
        const val BEFORE = 0
        const val PROOF = 1
        const val AFTER = 2
        const val MESSAGES = 36
        const val UNREAD = 22
    }
}
