package studio.apps.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.proof.PatienceHeader
import studio.apps.chat.proof.PatiencePips
import studio.apps.chat.proof.ProofAnchor
import studio.apps.chat.proof.ProofFlow
import studio.apps.chat.proof.ProofQuote
import studio.apps.chat.proof.ProofStage
import studio.apps.chat.timeline.QuotedLine
import studio.apps.evidence.picker.ProofPicker
import studio.apps.evidence.picker.ProofPin
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.Op
import studio.script.model.ir.Presentation
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.Text
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ProofFlowShotsTest {
    private val anchor = ProofAnchor("open", "1")
    private val pins =
        listOf("Station map", "Return ticket", "West entrance", "Clock tower", "Forecast", "Timetable")
            .mapIndexed { n, label -> ProofPin(n.toString(), label, CONTACT) }

    @Test
    fun firstProofQuoteAndResponseInBothThemes() {
        val packs = ProofPacks()
        val pack = packs.episode
        val first = pack.interactions.indexOfFirst { it.present == Presentation.PROOF }
        val answer = pack.interactions[first].options.first { it.result == ChoiceResult.RIGHT }
        val reply = answer.outcome.filterIsInstance<Op.Say>().first { it.body is Body.Text }
        val contact =
            packs.title.cast.contacts
                .single { it.id == reply.from }
                .name
        val line =
            pack.ops
                .takeWhile { it != Op.Ask(first) }
                .filterIsInstance<Op.Say>()
                .last { it.from == reply.from }
        val grant = pack.pins.single { it.id == answer.pins.first() }
        val pin = ProofPin(grant.id.value, grant.title, pack.header.name)
        for (dark in listOf(false, true)) {
            Shot.capture("proof-episode-reply", ShotConfig.PhoneTall.copy(dark = dark)) {
                StudioTheme(dark = dark) {
                    Column(Modifier.fillMaxSize().background(Studio.colors.surface0)) {
                        PatienceHeader(contact, null)
                        val text = (line.body as Body.Text).text
                        Bubble(text)
                        val quote = QuotedLine(LINE, contact, text, Studio.colors.accent)
                        ProofQuote(quote, {}, sent = true) { pin.Row() }
                        Bubble((reply.body as Body.Text).text)
                    }
                }
            }
        }
    }

    @Test
    fun swipeAttachAndCommit() {
        for (dark in listOf(false, true)) {
            val sheet = ShotConfig.PhoneTall.copy(dark = dark)
            val small = ShotConfig.PhoneSmall.copy(dark = dark, fontScale = ShotConfig.LARGE_FONT)
            val flow = ProofFlow()
            flow.swipe(anchor.line, anchor)
            val pin = pins.first()
            val allowed = pins.map { it.key }.toSet()
            val picker =
                ProofPicker(pins, emptySet(), emptyList(), { flow.stage is ProofStage.Picking }) {
                    flow.select(it, anchor, allowed, START_MS) { error("Unrelated quote") }
                }
            for (config in listOf(sheet, small)) {
                Shot.capture("proof-picker", config) {
                    StudioTheme(dark = dark, reduceMotion = true) {
                        picker.Layer(true, {}, { ProofQuote(quote(), {}) }) { Conversation() }
                    }
                }
            }
            check(picker.choose(pin.key))
            check(flow.stage is ProofStage.Attached)
            Shot.capture("proof-composer", sheet) {
                StudioTheme(dark = dark) { Conversation(pin) }
            }
            var sent = false
            flow.advance(ProofFlow.SEND_MS, anchor, allowed) { _, key -> sent = key == pin.key }
            check(sent && flow.stage is ProofStage.Idle)
            Shot.capture("proof-sent", sheet) {
                StudioTheme(dark = dark) { Conversation(pin, sent = true) }
            }
            Shot.capture("proof-patience", sheet) {
                StudioTheme(dark = dark) { Conversation(pin, sent = true, pips = PatiencePips(TWO, FULL)) }
            }
        }
    }

    @Composable
    private fun quote() = QuotedLine(LINE, CONTACT, PREVIEW, Studio.colors.accent)

    @Composable
    private fun Conversation(
        pin: ProofPin? = null,
        sent: Boolean = false,
        pips: PatiencePips? = null,
    ) {
        Box(Modifier.fillMaxSize().background(Studio.colors.surface0)) {
            Column {
                PatienceHeader(CONTACT, pips)
                Bubble(PREVIEW)
                if (sent && pin != null) {
                    ProofQuote(quote(), {}, sent = true) { pin.Row() }
                    Bubble(REPLY)
                }
            }
            if (!sent && pin != null) {
                Box(Modifier.align(Alignment.BottomCenter).padding(Studio.dimens.space12)) {
                    ProofQuote(quote(), {}) { pin.Row() }
                }
            }
        }
    }

    @Composable
    private fun Bubble(text: String) {
        Text(
            text,
            Modifier
                .padding(Studio.dimens.space16)
                .background(Studio.colors.bubbleIn, Studio.shapes.card)
                .padding(Studio.dimens.space12),
            color = Studio.colors.onBubbleIn,
        )
    }

    private companion object {
        const val CONTACT = "Station desk"
        const val PREVIEW = "The exit was closed."
        const val REPLY = "That was the old entrance."
        const val TWO = 2
        const val FULL = 3
    }
}

private const val START_MS = 0L
private const val LINE = 1L
