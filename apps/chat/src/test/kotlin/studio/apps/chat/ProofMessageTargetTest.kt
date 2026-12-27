package studio.apps.chat

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.CHAT_TARGET_DP
import studio.apps.chat.proof.SubmittedProof
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.engine.world.Item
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
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class ProofMessageTargetTest {
    private val fixture = MediaSessionFixture()

    @Test
    fun shortMessagesOwnTheProofActionAlongsideSelection() {
        val pack = passage()
        fixture.playing(pack).use { time ->
            val chat = TimelinePassage(fixture, time, pack)
            chat.session.intent(Intent.SetPace(Pace.INSTANT))
            chat.open()
            chat.until { it.director.ready != null }
            chat.session.intent(Intent.Play(Input.Send))
            chat.until { it.interaction?.present == Presentation.PROOF }
            chat.readThrough(chat.items.size)
            val before = chat.session.state.value.committedInputs
            chat.mount(reduced = true) { view, graph ->
                view.settleChat()
                val label = graph.host.lex.text(LexKeys.EVIDENCE_ATTACH)
                val title = graph.host.lex.text(LexKeys.EVIDENCE_PICKER_TITLE)
                val targets =
                    view.mediaNodes(merged = true).filter { node ->
                        !node.boundsInRoot.isEmpty &&
                            node.config
                                .getOrNull(SemanticsActions.CustomActions)
                                .orEmpty()
                                .any { it.label == label }
                    }
                assertEquals(listOf(OUTGOING, INCOMING).sorted(), targets.mapNotNull { it.chatLabel() }.sorted())
                for (target in targets) {
                    assertTrue(SemanticsActions.OnLongClick in target.config)
                    assertTrue(
                        target.touchBoundsInRoot.height >= CHAT_TARGET_DP &&
                            target.touchBoundsInRoot.width >= CHAT_TARGET_DP,
                    )
                }
                val outgoing = targets.single { it.chatLabel() == OUTGOING }
                assertTrue(outgoing.config[SemanticsActions.CustomActions].single { it.label == label }.action())
                view.settleChat()
                assertTrue(view.mediaNodes().any { it.config.getOrNull(SemanticsProperties.PaneTitle) == title })
                assertEquals(before, chat.session.state.value.committedInputs)
            }
        }
    }

    // Scroll the first partially visible message just outside the cached reverse viewport and back.
    @Test
    @Suppress("MagicNumber")
    fun returningProofMessageAcceptsOnlyTheFreshAction() {
        val pack = passage("Line")
        fixture.playing(pack).use { time ->
            val chat = TimelinePassage(fixture, time, pack)
            chat.session.intent(Intent.SetPace(Pace.INSTANT))
            chat.open()
            chat.until { it.interaction?.present == Presentation.PROOF }
            chat.readThrough(chat.items.size)
            val before = chat.session.state.value
            chat.mount(ChatViewport(412, 915, 1.3f), reduced = true) { view, graph ->
                val label = graph.host.lex.text(LexKeys.EVIDENCE_ATTACH)
                val title = graph.host.lex.text(LexKeys.EVIDENCE_PICKER_TITLE)

                fun targets() =
                    view.mediaNodes(merged = true).filter { node ->
                        node.config
                            .getOrNull(SemanticsActions.CustomActions)
                            .orEmpty()
                            .any { it.label == label }
                    }

                fun scroll(delta: Float) {
                    assertTrue(checkNotNull(view.timelineNode().config[SemanticsActions.ScrollBy].action)(0f, delta))
                    view.settleChat(36)
                }

                view.settleChat(20)
                assertTrue(checkNotNull(view.timelineNode().config[SemanticsActions.ScrollToIndex].action)(10))
                view.settleChat(36)
                val first =
                    targets()
                        .filter { it.layoutInfo.isPlaced && !it.boundsInRoot.isEmpty }
                        .minBy { it.boundsInRoot.top }
                val delta = first.boundsInRoot.bottom - view.timelineNode().boundsInRoot.top + 11f

                fun action(placed: Boolean): () -> Boolean {
                    val node = targets().single { it.id == first.id }
                    assertEquals(placed, node.layoutInfo.isPlaced)
                    return node.config[SemanticsActions.CustomActions].single { it.label == label }.action
                }

                val saved = action(true)
                scroll(-delta)
                val cached = action(false)
                scroll(delta)
                val fresh = action(true)
                assertFalse(saved())
                assertFalse(cached())
                assertTrue(fresh())
                view.settleChat(20)
                assertTrue(view.mediaNodes().any { it.config.getOrNull(SemanticsProperties.PaneTitle) == title })
                val after = chat.session.state.value
                assertEquals(before.readThrough, after.readThrough)
                assertEquals(before.viewState.readThrough, after.viewState.readThrough)
                assertEquals(before.committedInputs, after.committedInputs)
                assertEquals(before.playback, after.playback)
            }
        }
    }

    @Test
    fun sentExcerptSpeaksTheWholeQuoteAndJumpsWithoutSubmitting() {
        val words = "At the east entrance, the inspector checked the seal on our documents. ".repeat(LINES).trimEnd()
        val pack = passage(words)
        fixture.playing(pack).use { time ->
            val chat = TimelinePassage(fixture, time, pack)
            chat.session.intent(Intent.SetPace(Pace.INSTANT))
            chat.open()
            chat.until { it.interaction?.present == Presentation.PROOF }
            chat.readThrough(chat.items.size)
            val anchor =
                chat.items
                    .filterIsInstance<Item.Bubble>()
                    .first()
                    .seq
            val before = chat.session.state.value.committedInputs
            chat.mount(ChatViewport(scale = LARGE), reduced = true) { view, graph ->
                val sender =
                    fixture.cast.contacts
                        .single { it.kind != ContactKind.ME }
                        .name
                val speech = graph.host.lex.text(LexKeys.LIVE_ANNOUNCE, "sender" to sender, "body" to words)
                val proof = SubmittedProof(FIRST, anchor, "pass", ACCEPTED_AT, null)
                checkNotNull(graph.host.chatPlayback()).submitted.accept(fixture.thread, chat.items.last().seq, proof)
                view.settleChat()

                fun sourceVisible() =
                    view.mediaNodes(merged = true).any {
                        !it.boundsInRoot.isEmpty && SemanticsActions.OnLongClick in it.config &&
                            words in it.chatLabel().orEmpty()
                    }
                assertTrue(!sourceVisible())
                assertTrue(view.visibleLabels().any { "Entry pass" in it })
                view.tapSentQuote(words, speech)
                view.settleChat()
                assertTrue(sourceVisible())
                assertEquals(before, chat.session.state.value.committedInputs)
            }
        }
    }

    private fun passage(quote: String? = null): EpisodePack {
        val people = fixture.cast.contacts
        val player = people.single { it.kind == ContactKind.ME }.id
        val sender = people.single { it.kind != ContactKind.ME }.id
        val pin = PinId("pass")
        val answer = OptionDef("Pass", pins = listOf(pin))
        val ask = InteractionDef(Presentation.PROOF, null, Resolution.PATIENCE, "Show", null, listOf(answer))
        val steps =
            buildList {
                add(Op.Enter(fixture.context))
                add(Op.Grant(pin, GrantMode.AUTO))
                if (quote == null) {
                    add(Op.Say(player, Body.Text(OUTGOING)))
                    add(Op.Say(sender, Body.Text(INCOMING)))
                } else {
                    add(Op.Say(sender, Body.Text(quote)))
                    repeat(ROWS) { add(Op.Say(sender, Body.Text("Other row $it"))) }
                }
                add(Op.Ask(FIRST))
                add(Op.Lock("Done", true))
            }
        return EpisodePack(
            fixture.pack.header,
            steps,
            listOf(ask),
            pins = listOf(PinDef(pin, "Entry pass", "")),
        ).withHashes()
    }

    private companion object {
        const val FIRST = 0
        const val ACCEPTED_AT = 0L
        const val LARGE = 2f
        const val LINES = 3
        const val ROWS = 32
        const val OUTGOING = "At the entrance"
        const val INCOMING = "Your pass?"
    }
}
