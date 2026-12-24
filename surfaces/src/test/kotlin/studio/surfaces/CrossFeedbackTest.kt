package studio.surfaces

import androidx.compose.runtime.CompositionLocalProvider
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.SessionState
import studio.engine.vm.Input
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class CrossFeedbackTest {
    @Test
    fun theBoardReturnsWithTheSubmittedPinAndAQuestionSpecificMissAfterEachReply() {
        ToolSession(::crossFeedbackFixture).use { phone ->
            val controls = SearchFeedback(phone.session).choices
            val host = SpokenTarget()
            val plugin = CrossPlugin(phone.session, host)
            val pin = phone.pack.pins.first()
            repeat(LIMIT) { count ->
                phone.mountBoard(plugin, host, count)
                val expected = Input.Submit(phone.index, Target.Pin(pin.id))
                phone.play(expected) {
                    val selected = host.sent.single()
                    check(selected == expected.target)
                    phone.session.playFrom(
                        phone.state,
                        Input.Submit(phone.index, selected),
                    ) { accepted, reason ->
                        check(accepted) {
                            reason.orEmpty()
                        }
                    }
                    host.sent.clear()
                }
                check(controls.statistics(phone.state) == mapOf(phone.index to count.inc()))
                check(controls.costs(phone.state) == mapOf(phone.index to COST.toLong() * count.inc()))
            }
            check(checkNotNull(phone.state.interaction).options.single().label == OPTION)
        }
    }

    @Test
    fun choosingEvidenceElsewhereDoesNotCommitUntilTheBoardIsConfirmed() {
        ToolSession(::crossFeedbackFixture).use { phone ->
            val host = SpokenTarget()
            val plugin = CrossPlugin(phone.session, host)
            val request = SurfaceRequest(plugin.kind, checkNotNull(phone.state.interaction))
            val pin = phone.pack.pins.first()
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
            val pin = phone.pack.pins.first()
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

    private fun ToolSession.mountBoard(
        plugin: CrossPlugin,
        host: SpokenTarget,
        count: Int,
    ) {
        val request = SurfaceRequest(plugin.kind, checkNotNull(state.interaction))
        check(request.interaction.options.isEmpty())
        val attach = Lexicons.defaults.text(LexKeys.EVIDENCE_ATTACH)
        val name = pack.pins.first().title
        spokenScreen({ plugin.Surface(request, host) }) {
            if (count == FIRST) {
                nodes().first { it.clickable && attach in it.label }.activate()
                pick(name)
            } else {
                check(nodes().any { it.label == MESSAGE })
                check(nodes().any { name in it.label })
                advance(PAST_MISS)
                check(nodes().none { it.label == MESSAGE })
            }
            pick(Lexicons.defaults.text(LexKeys.DECISION_CONFIRM))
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
private const val PAST_MISS = 2_100L
private const val MESSAGE = "Try a different note."
private const val OPTION = "Check note"
