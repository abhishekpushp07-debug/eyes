package studio.surfaces.grounds

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.clearAndSetSemantics
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.query.Cases
import studio.engine.session.Intent
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.script.model.Words
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.Target
import studio.script.model.words.P72Words
import studio.surfaces.AS_WRITTEN
import studio.surfaces.SpokenScreen
import studio.surfaces.ToolSession
import studio.surfaces.activate
import studio.surfaces.clickable
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.tokens.ColorTokens
import studio.ui.phone.envelope.WaitingEnvelope
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfaceRequest
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The compiled fixture of this phase, on the evening on which the envelopes are opened. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class EnvelopePluginTest {
    @Test
    fun theStoryWaitsForHisFingerAtEachOfThemAndOneActionOpensIt() =
        ToolSession("p72").use { phone ->
            val said = phone.playToTheEnvelope()
            spokenScreen({ phone.Screen() }) {
                val seen =
                    List(TWICE) {
                        phone.playToTheEnvelope()
                        open(phone)
                    }
                val (days, words) = seen.unzip()
                assertEquals(TWICE, days.distinct().size, "$days")
                assertEquals(TWICE, words.distinct().size, "$words")
                assertTrue(said.containsAll(words), "$words")
            }
        }

    /** What stands on the envelope that waits, and what lies in it. */
    private fun SpokenScreen.open(phone: ToolSession): Pair<String, String> {
        val asked = assertNotNull(phone.state.interaction)
        val before = phone.state.view.revealed
        waits(phone)
        val closed = nodes().single { it.spoken.isNotEmpty() || it.clickable }
        assertTrue(Regex("Day \\d+\\. $OPEN").matches(closed.spoken), closed.spoken)
        assertEquals(listOf(closed.spoken), readAloud())
        closed.activate()
        waits(phone)
        val (question, words, away) = nodes().map { it.spoken }.filter(String::isNotEmpty)
        val lies = nodes().single { it.spoken == words }.boundsInRoot
        assertEquals(PAPER, drawn().getPixel(lies.left.toInt() + EDGE, lies.bottom.toInt() - ABOVE), "he sees it too")
        assertEquals(listOf(asked.prompt, AWAY), listOf(question, away))
        assertEquals(setOf(question, words, away), readAloud().toSet())
        assertEquals(before, phone.state.view.revealed)
        phone.play(Input.Choose(asked.index, ONLY)) { pick(AWAY) }
        assertTrue(phone.state.view.revealed > before)
        return closed.spoken to words
    }

    @Test
    fun backPutsItAwayToo() =
        ToolSession("p72").use { phone ->
            phone.playToTheEnvelope()
            spokenScreen({ phone.Screen() }) {
                val asked = assertNotNull(phone.state.interaction)
                nodes().single { it.spoken.isNotEmpty() || it.clickable }.activate()
                nodes()
                phone.play(Input.Choose(asked.index, ONLY)) { back() }
            }
        }

    /** The second of two quick taps falls where the way out stands, also when his phone has no animations at all. */
    @Test
    fun nobodyPutsItAwayBeforeHeHasReadIt() {
        for (motion in listOf(AS_WRITTEN, SWITCHED_OFF)) {
            ToolSession("p72").use { phone ->
                phone.playToTheEnvelope()
                spokenScreen(motion, content = { phone.Screen() }) {
                    val asked = assertNotNull(phone.state.interaction)
                    nodes().single { it.spoken.isNotEmpty() || it.clickable }.activate()
                    pick(AWAY)
                    waits(phone)
                    assertEquals(asked, phone.state.interaction)
                    phone.play(Input.Choose(asked.index, ONLY)) { pick(AWAY) }
                }
            }
        }
    }

    /** That tap is not lost: it ends the opening, on the way out as anywhere else, and his words lie there at once. */
    @Test
    fun aTapEndsTheOpeningWhereverItFalls() {
        val beside = Offset(ABOVE.toFloat(), EDGE.toFloat())
        for (tap in listOf<SpokenScreen.() -> Unit>({ pick(AWAY) }, { touch(beside) })) {
            ToolSession("p72").use { phone ->
                phone.playToTheEnvelope()
                spokenScreen({ phone.Screen() }) {
                    nodes().single { it.spoken.isNotEmpty() || it.clickable }.activate()
                    // His words are read from the evening on which he said them.
                    nodes()
                    phone.time.advanceUntilIdle()
                    val opening = drawn()
                    tap()
                    val open = drawn()
                    advance(SECOND)
                    assertTrue(open.sameAs(drawn()) && !open.sameAs(opening))
                }
            }
        }
    }

    /** However long he looks at it, nothing comes. */
    private fun SpokenScreen.waits(phone: ToolSession) {
        val question = phone.state.interaction
        repeat(TWICE) {
            advance(SECOND)
            phone.time.advance(HOUR)
        }
        advance(SECOND)
        assertEquals(question, phone.state.interaction)
    }

    /** All that he could say on the way. */
    private fun ToolSession.playToTheEnvelope(): List<String> {
        val said = mutableListOf<String>()
        while (step.block == Block.Ended || choice.tool != Cases.ENVELOPE) {
            if (step.block == Block.Ended) {
                nextEpisode()
            } else {
                choice.options.mapTo(said) { it.label }
                play(answer())
            }
        }
        return said
    }

    private fun ToolSession.answer(): Input {
        val offer =
            step.world.pending.offers.keys
                .firstOrNull()
        if (offer != null) return Input.PinIt(offer)
        val right = choice.options.indexOfFirst { it.result == ChoiceResult.RIGHT }
        return Input.Choose(index, right.coerceAtLeast(ONLY))
    }

    @Composable
    private fun ToolSession.Screen() {
        val frame = session.state.collectAsState().value
        val asked = frame.interaction ?: return
        var opened by remember { mutableStateOf<Int?>(null) }
        val plugin = remember { EnvelopePlugin(session) }
        CompositionLocalProvider(LocalStudioLexicon provides lexicon) {
            // As on the phone: the conversation stays under what lies over it.
            val over = opened == asked.index
            Box(if (over) Modifier.clearAndSetSemantics {} else Modifier) {
                WaitingEnvelope(session, frame) { opened = asked.index }
            }
            if (over) plugin.Surface(SurfaceRequest(plugin.kind, asked), host)
        }
    }

    private val ToolSession.host get() =
        object : SurfaceHost<Target> {
            override fun submit(target: Target) = error("No paper is asked for")

            override fun choose(optionIndex: Int) = session.intent(Intent.Play(Input.Choose(index, optionIndex)))

            override fun dismiss() = error("It has an answer")
        }

    private val SemanticsNode.spoken get() = label + description

    private companion object {
        val lexicon = Words.of("en")
        val OPEN = lexicon.text(P72Words.FINGER)
        val AWAY = lexicon.text(P72Words.AWAY)
        val PAPER = ColorTokens.Light.paper.toArgb()

        /** A place on the sheet that lies over the open envelope, beside its words. */
        const val EDGE = 20
        const val ABOVE = 140
        const val ONLY = 0
        const val SWITCHED_OFF = 0f
        const val TWICE = 2
        const val SECOND = 1_000L
        const val HOUR = 3_600_000L
    }
}
