package studio.apps.chat

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.CHAT_TARGET_DP
import studio.engine.director.Pace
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
import kotlin.test.Test
import kotlin.test.assertEquals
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

    private fun passage(): EpisodePack {
        val people = fixture.cast.contacts
        val player = people.single { it.kind == ContactKind.ME }.id
        val sender = people.single { it.kind != ContactKind.ME }.id
        val pin = PinId("pass")
        val answer = OptionDef("Pass", pins = listOf(pin))
        val ask = InteractionDef(Presentation.PROOF, null, Resolution.PATIENCE, "Show", null, listOf(answer))
        val steps =
            listOf(
                Op.Enter(fixture.context),
                Op.Grant(pin, GrantMode.AUTO),
                Op.Say(player, Body.Text(OUTGOING)),
                Op.Say(sender, Body.Text(INCOMING)),
                Op.Ask(FIRST),
                Op.Lock("Done", true),
            )
        return EpisodePack(
            fixture.pack.header,
            steps,
            listOf(ask),
            pins = listOf(PinDef(pin, "Entry pass", "")),
        ).withHashes()
    }

    private companion object {
        const val FIRST = 0
        const val OUTGOING = "At the entrance"
        const val INCOMING = "Your pass?"
    }
}
