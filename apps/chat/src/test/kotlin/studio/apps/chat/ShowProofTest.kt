package studio.apps.chat

import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.kernel.PinId
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PinDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.ui.testkit.audit.readAloud
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Somebody waits for a page. When the writer says that she has asked for it in so many words, the way to show one stands
 * where he would write, at once. When nobody has asked, there is only the quiet hint, late, and nothing to touch.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h568dp-mdpi")
internal class ShowProofTest {
    private val fixture = MediaSessionFixture()
    private val pins = listOf(PinId("ticket"), PinId("slip"))

    @Test
    fun whoIsAskedOpensWhatHeHoldsFromThePlaceWhereHeWouldWrite() =
        asked(true) { view, graph ->
            val heard = view.readAloud()
            assertTrue(SHOW in heard, "$heard")
            val button = assertNotNull(view.named(SHOW))
            assertEquals(Role.Button, button.config.getOrNull(SemanticsProperties.Role))
            assertTrue(button.boundsInRoot.height >= TARGET && button.boundsInRoot.bottom <= view.height, "$button")
            assertEquals(emptyList(), view.cut(), "Cut words")
            assertTrue(button.press())
            view.settleChat(OPENS)
            val held = view.readAloud()
            for (pin in pins) assertTrue(held.any { pin.value in it }, "${pin.value}: $held")
            // Which of them is right is for him to say.
            assertTrue(view.nodes { node -> node.words().any { pins.last().value in it } }.first().press())
            view.settleChat(OPENS)
            graph.settle()
            view.settleChat(OPENS)
            assertNull(view.named(SHOW), "It is answered")
        }

    @Test
    fun theHintOfAStoryInWhichNobodyAsksStaysAHint() =
        asked(false) { view, graph ->
            val hint = graph.host.lex.text(LexKeys.PROOF_STRIP)
            assertFalse(SHOW in view.readAloud())
            assertFalse(hint in view.readAloud(), "Too early")
            view.settleChat(LONG_WAIT)
            val heard = view.readAloud()
            assertTrue(hint in heard, "$heard")
            assertFalse(SHOW in heard, "$heard")
            val line = assertNotNull(view.named(hint))
            assertFalse(SemanticsActions.OnClick in line.config, "It looks like a line and is one")
        }

    @Test
    fun whoHasTheButtonIsNotToldTheSameOnceMoreInRiddles() =
        asked(true) { view, graph ->
            view.settleChat(LONG_WAIT)
            val heard = view.readAloud()
            assertTrue(SHOW in heard, "$heard")
            assertFalse(graph.host.lex.text(LexKeys.PROOF_STRIP) in heard, "$heard")
        }

    /** The smallest phone with the largest letters. */
    private fun asked(
        openly: Boolean,
        look: (ComposeView, Waiting) -> Unit,
    ) {
        val pack = episode(openly)
        fixture.playing(pack).use { time ->
            val chat = TimelinePassage(fixture, time, pack)
            chat.session.intent(Intent.SetPace(Pace.INSTANT))
            chat.open()
            time.advanceUntilIdle()
            assertEquals(Presentation.PROOF, assertNotNull(chat.session.state.value.interaction).present)
            chat.readThrough(chat.items.size)
            chat.mount(ChatViewport(WIDTH, HEIGHT, LARGE), reduced = true) { view, graph ->
                view.settleChat(OPENS)
                look(view, Waiting(graph) { time.advanceUntilIdle() })
            }
        }
    }

    private class Waiting(
        graph: InstalledChat,
        val settle: () -> Unit,
    ) {
        val host = graph.host
    }

    private fun ComposeView.nodes(want: (SemanticsNode) -> Boolean) = mediaNodes(merged = true).filter(want)

    private fun ComposeView.named(words: String) = nodes { words in it.words() }.firstOrNull()

    private fun SemanticsNode.words() =
        config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
            config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()

    private fun SemanticsNode.press() = config.getOrNull(SemanticsActions.OnClick)?.action?.invoke() == true

    private fun ComposeView.cut(): List<String> =
        nodes { SHOW in it.words() }.mapNotNull { node ->
            val drawn = mutableListOf<TextLayoutResult>()
            val read = node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action ?: return@mapNotNull null
            assertTrue(read(drawn))
            SHOW.takeIf { drawn.any { it.hasVisualOverflow } }
        }

    private fun episode(openly: Boolean): EpisodePack {
        val sender =
            fixture.cast.contacts
                .first { it.kind != ContactKind.ME }
                .id
        val answers = pins.map { OptionDef(it.value, pins = listOf(it)) }
        val proof = InteractionDef(Presentation.PROOF, null, Resolution.COMMIT, "Which one?", null, answers)
        val steps =
            listOf(Op.Enter(fixture.context)) + pins.map { Op.Grant(it) } +
                listOf(Op.Say(sender, Body.Text("Show me one page.")), Op.Ask(ONLY), Op.Lock("Done", true))
        val at = "choice.${steps.indexOf(Op.Ask(ONLY))}"
        val told = if (openly) mapOf(at to buildJsonObject { put("asked", true) }) else emptyMap()
        val cards = pins.map { PinDef(it, "The ${it.value}", "") }
        return EpisodePack(fixture.pack.header, steps, listOf(proof), pins = cards, direction = told).withHashes()
    }

    private companion object {
        const val SHOW = "Show something you have"
        const val ONLY = 0
        const val WIDTH = 360
        const val HEIGHT = 568
        const val LARGE = 2f
        const val TARGET = 48f
        const val OPENS = 40

        /** 26 seconds in frames. */
        const val LONG_WAIT = 1_625
    }
}
