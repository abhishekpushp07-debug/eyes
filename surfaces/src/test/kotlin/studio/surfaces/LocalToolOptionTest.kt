package studio.surfaces

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import org.junit.Test
import studio.engine.query.submitAnswer
import studio.engine.vm.Input
import studio.kernel.PinId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.surfaces.search.SearchFeedback

internal class LocalToolOptionTest {
    @Test
    fun aNamedCrossOptionRemainsHiddenUntilTheLimitAndUsesTheRealActorReceipt() {
        ToolSession(::crossFeedbackFixture).use { phone ->
            val frame = phone.state
            val tools = SearchFeedback(phone.session).choices
            val wrong =
                Input.Submit(
                    phone.index,
                    Target.Pin(
                        phone.pack.pins
                            .first()
                            .id,
                    ),
                )
            repeat(LIMIT) {
                check(tools.options(frame).isEmpty())
                check(phone.session.submitAnswer(frame, wrong, tools::missed))
                phone.verify()
                check(phone.state === frame)
            }
            phone.acceptOnlyVisibleOption(tools)
        }
    }

    @Test
    fun delayedComparisonAcceptsOnlyTheRevealedPinAndCannotReuseTheOldLabel() {
        ToolSession(::picker).use { phone ->
            val frame = phone.state
            val tools = SearchFeedback(phone.session).choices
            tools.elapsed(frame, DELAY.dec())
            check(tools.options(frame).isEmpty())
            tools.elapsed(frame, DELAY)
            phone.acceptOnlyVisibleOption(tools)
        }
    }

    private fun ToolSession.acceptOnlyVisibleOption(tools: studio.surfaces.tool.ToolFeedback) {
        val frame = state
        val label = tools.options(frame).single()
        check(label.index == FIRST && label.label == choice.options.first().label)
        check(checkNotNull(frame.interaction).options.isEmpty())
        check(tools.options(frame).single() === label)
        check(!tools.confirm(frame.copy(), label) { error("Stale offer") })
        check(!tools.confirm(frame, label.copy()) { error("Unpublished offer") })
        check(!tools.confirm(frame, label.copy(index = label.index.inc())) { error("Forged offer") })
        var accepted = false
        play(Input.Submit(index, Target.Pin(pack.pins.last().id))) {
            check(tools.confirm(frame, label) { accepted = it })
        }
        check(accepted && state.view.ended)
        check(!tools.confirm(frame, label) { error("Repeated offer") })
    }

    private fun picker(source: EpisodePack): EpisodePack {
        val seed = crossFeedbackFixture(source)
        val visible = Target.Pin(seed.pins.last().id)
        val hidden = Target.Pin(PinId("P99"))
        val options = listOf(OptionDef("Seen", targets = listOf(visible)), OptionDef("Later", targets = listOf(hidden)))
        val choice = InteractionDef(Presentation.TOOL, "compare", Resolution.COMMIT, "Compare", null, options)
        val key = "choice." + seed.ops.indexOfFirst { it is Op.Ask }
        val config =
            buildJsonObject {
                put("optionDelayMs", DELAY)
                put("form", "pick")
                put(
                    "reference",
                    "pin(" +
                        seed.pins
                            .first()
                            .id.value + ")",
                )
                putJsonArray("kinds") { add(JsonPrimitive("pin")) }
            }
        return EpisodePack(
            seed.header,
            seed.ops,
            listOf(choice),
            pins = seed.pins,
            direction = mapOf(key to config),
        ).withHashes()
    }

    private companion object {
        const val LIMIT = 3
        const val DELAY = 750L
        const val FIRST = 0
    }
}
