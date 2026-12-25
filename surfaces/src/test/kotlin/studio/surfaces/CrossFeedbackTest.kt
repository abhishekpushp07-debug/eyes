package studio.surfaces

import androidx.compose.runtime.CompositionLocalProvider
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.query.routeAnswer
import studio.engine.session.SessionState
import studio.engine.vm.Input
import studio.kernel.PinId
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
import studio.surfaces.cross.CrossPlugin
import studio.surfaces.search.SearchFeedback
import studio.ui.phone.plugin.ArgumentOffers
import studio.ui.phone.plugin.LocalArgumentLinks
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.LocalAnswerMiss

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class CrossFeedbackTest {
    @Test
    fun unmatchedEvidenceStaysEditableAndOnlyNamedAnswersEnterTheJournal() {
        ToolSession(::crossFeedbackFixture).use { phone ->
            val controls = SearchFeedback(phone.session).choices
            val host = SpokenTarget()
            val plugin = CrossPlugin(phone.session, host)
            val before = phone.state
            val request = SurfaceRequest(plugin.kind, checkNotNull(before.interaction))
            val pin = phone.pack.pins.first()
            val attach = Lexicons.defaults.text(LexKeys.EVIDENCE_ATTACH)
            val confirm = Lexicons.defaults.text(LexKeys.DECISION_CONFIRM)
            val report = { frame: SessionState ->
                check(frame === before && frame.toolMissLine == MESSAGE)
                controls.missed(frame)
            }
            spokenScreen({
                CompositionLocalProvider(LocalAnswerMiss provides report) { plugin.Surface(request, host) }
            }) {
                nodes().first { it.clickable && attach in it.label }.activate()
                pick(pin.title)
                repeat(LIMIT) { count ->
                    check(controls.options(before).isEmpty())
                    pick(confirm)
                    check(nodes().any { it.clickable && pin.title in it.label })
                    check(controls.statistics(before) == mapOf(phone.index to count.inc()))
                    check(controls.costs(before) == mapOf(phone.index to COST.toLong() * count.inc()))
                    check(phone.state === before && host.sent.isEmpty())
                }
                check(controls.options(before).single().label == OPTION)
                nodes().first { it.clickable && pin.title in it.label }.activate()
                val named = phone.pack.pins.last()
                pick(named.title)
                pick(confirm)
                check(host.sent.single() == Target.Pin(named.id))
            }
            phone.verify()
        }
    }

    @Test
    fun anUnseenPinAndRetiredViewCannotCountAsMissesOrSendAnswers() {
        ToolSession(::crossFeedbackFixture).use { phone ->
            val before = phone.state
            val pin =
                Target.Pin(
                    phone.pack.pins
                        .last()
                        .id,
                )
            val hidden = Target.Pin(PinId("P99"))
            check(phone.pack.pins.none { it.id == hidden.id })
            val visible = Input.Submit(phone.index, pin)
            val invalid = listOf(visible.copy(target = hidden), visible.copy(saved = true), visible.copy(seq = FIRST))
            for (input in invalid) {
                check(!phone.session.routeAnswer(before, input, { error("Miss") }) { error("Sent") })
            }
            check(!phone.session.routeAnswer(before.copy(), visible, { error("Miss") }) { error("Sent") })
            phone.verify()
        }
    }

    @Test
    fun choosingEvidenceElsewhereDoesNotCommitUntilTheBoardIsConfirmed() {
        ToolSession(::crossFeedbackFixture).use { phone ->
            val host = SpokenTarget()
            val plugin = CrossPlugin(phone.session, host)
            val request = SurfaceRequest(plugin.kind, checkNotNull(phone.state.interaction))
            val pin = phone.pack.pins.last()
            val selected = Target.Pin(pin.id)
            val links = WaitingSlot()
            val before = phone.state.committedInputs
            val attach = Lexicons.defaults.text(LexKeys.EVIDENCE_ATTACH)
            spokenScreen({
                CompositionLocalProvider(LocalArgumentLinks provides links) {
                    plugin.Surface(request, host)
                }
            }) {
                check(links.offer(selected) == null)
                nodes().first { it.clickable && attach in it.label }.activate()
                nodes()
                val accept = checkNotNull(links.offer(selected))
                check(accept() && !accept())
                check(nodes().any { pin.title in it.label })
                check(host.sent.isEmpty() && phone.state.committedInputs == before)
                pick(Lexicons.defaults.text(LexKeys.DECISION_CONFIRM))
                check(host.sent.single() == selected)
            }
            check(links.offer(selected) == null)
        }
    }

    @Test
    fun aPersonalBookmarkDuringFindRetiresThePickerWithoutErasingTheDraft() {
        ToolSession(::bookmarkableCross).use { phone ->
            val host = SpokenTarget()
            val plugin = CrossPlugin(phone.session, host)
            val request = SurfaceRequest(plugin.kind, checkNotNull(phone.state.interaction))
            val pin = phone.pack.pins.last()
            val links = WaitingSlot()
            val attach = Lexicons.defaults.text(LexKeys.EVIDENCE_ATTACH)
            spokenScreen({
                CompositionLocalProvider(LocalArgumentLinks provides links) {
                    plugin.Surface(request, host)
                }
            }) {
                nodes().first { it.clickable && attach in it.label }.activate()
                pick(pin.title)
                nodes().first { it.clickable && pin.title in it.label }.activate()
                nodes()
                check(links.offer(Target.Pin(pin.id)) != null)
                val before = phone.state
                val chat = before.director.focus as OpContext.InThread
                phone.play(
                    Input.SavePin(
                        chat.id,
                        before.view
                            .items(chat)
                            .first()
                            .seq,
                    ),
                )
                check(phone.state.view !== before.view && phone.state.interaction == request.interaction)
                val board = nodes()
                check(links.offer(Target.Pin(pin.id)) == null)
                check(board.any { it.clickable && pin.title in it.label })
                check(host.sent.isEmpty() && phone.state.committedInputs == before.committedInputs.inc())
                pick(Lexicons.defaults.text(LexKeys.DECISION_CONFIRM))
                check(host.sent.single() == Target.Pin(pin.id))
            }
        }
    }

    private fun bookmarkableCross(source: EpisodePack): EpisodePack {
        val fixture = crossFeedbackFixture(source)
        val peer =
            source.ops
                .filterIsInstance<Op.Say>()
                .first()
                .from
        val ops = fixture.ops.toMutableList()
        ops.add(ops.indexOfFirst { it is Op.Enter }.inc(), Op.Say(peer, Body.Text("Meeting notes")))
        val direction = mapOf("choice.${ops.indexOfFirst { it is Op.Ask }}" to fixture.direction.values.single())
        return EpisodePack(
            source.header,
            ops,
            fixture.interactions,
            pins = fixture.pins,
            direction = direction,
        ).withHashes()
    }

    private class WaitingSlot : ArgumentOffers {
        private var receiver: ((Target) -> Boolean)? = null

        override fun offer(target: Target): (() -> Boolean)? = receiver?.let { submit -> { submit(target) } }

        override fun find(
            frame: SessionState,
            attach: (Target) -> Boolean,
        ): AutoCloseable {
            check(frame.interaction?.tool == "cross")
            receiver = attach
            return AutoCloseable { if (receiver === attach) receiver = null }
        }
    }
}

internal fun crossFeedbackFixture(source: EpisodePack): EpisodePack {
    val pins = source.pins.take(PINS)
    val room = source.ops.filterIsInstance<Op.Enter>().first { it.context is OpContext.InThread }
    val ops = listOf(room, Op.Grant(pins.first().id), Op.Grant(pins.last().id), Op.Ask(FIRST), Op.Lock("End", true))
    val option = OptionDef(OPTION, targets = listOf(Target.Pin(pins.last().id)))
    val prompt = InteractionDef(Presentation.TOOL, "cross", Resolution.RETRY, "Evidence", null, listOf(option))
    val fields = JsonObject(mapOf("missLine" to JsonPrimitive(MESSAGE), "missCost" to JsonPrimitive(COST)))
    val direction = mapOf("choice.${ops.indexOfFirst { it is Op.Ask }}" to fields)
    return EpisodePack(source.header, ops, listOf(prompt), pins = pins, direction = direction).withHashes()
}

private const val FIRST = 0
private const val PINS = 2
private const val LIMIT = 3
private const val COST = 2
private const val MESSAGE = "Try a different note."
private const val OPTION = "Check note"
