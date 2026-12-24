package studio.surfaces

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test
import studio.engine.vm.Input
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.Target
import studio.surfaces.search.SearchFeedback

internal class MissPolicyTest {
    @Test
    fun thirdComparisonMissUnlocksTheQuestionBarAndCountsContinue() {
        ToolSession(::comparisonFixture).use { phone ->
            val bar = SearchFeedback(phone.session).choices
            val frame = phone.state
            repeat(DEFAULT) { previous ->
                check(bar.options(frame).isEmpty())
                check(bar.comparison.record(frame) == previous.inc())
            }
            check(bar.options(frame).isNotEmpty())
            check(bar.comparison.record(frame) == DEFAULT.inc())
            check(bar.statistics(frame) == mapOf(phone.index to DEFAULT.inc()))
            check(bar.costs(frame).isEmpty())
            check(bar.statistics(frame.copy()).isEmpty())
            phone.verify()
        }
    }

    @Test
    fun oneMissOverrideAppliesOnlyToTheMountedComparison() {
        ToolSession { early(comparisonFixture(it)) }.use { phone ->
            val bar = SearchFeedback(phone.session).choices
            val frame = phone.state
            check(bar.options(frame).isEmpty())
            check(bar.comparison.record(frame.copy()) == NONE)
            check(bar.comparison.record(frame) == FIRST)
            check(bar.options(frame).isNotEmpty())
            check(bar.statistics(frame) == mapOf(phone.index to FIRST))
            check(bar.costs(frame) == mapOf(phone.index to RATE.toLong()))
            phone.verify()
        }
    }

    @Test
    fun aCrossOverridePublishesRowsAndChargesOnlyTheRejectedPin() {
        ToolSession { early(crossFeedbackFixture(it)) }.use { phone ->
            val bar = SearchFeedback(phone.session).choices
            val before = phone.state
            val index = phone.index
            val granted = phone.pack.pins
            val wrong = Target.Pin(granted.first().id)
            val correct = Target.Pin(granted.last().id)
            check(
                correct in
                    phone.choice.options
                        .single()
                        .targets && wrong != correct,
            )
            check(checkNotNull(before.interaction).options.isEmpty())
            check(bar.statistics(before).isEmpty() && bar.costs(before).isEmpty())
            val attempt = Input.Submit(index, wrong)
            phone.play(attempt) {
                phone.session.playFrom(before, attempt) { accepted, _ -> check(accepted) }
            }
            val current = phone.state
            val row = checkNotNull(current.interaction).options.single()
            check(
                !row.tried && row.label ==
                    phone.choice.options
                        .single()
                        .label,
            )
            check(bar.statistics(current) == mapOf(index to FIRST))
            check(bar.costs(current) == mapOf(index to RATE.toLong()))
            check(bar.statistics(before).isEmpty() && bar.costs(before).isEmpty())
            phone.play(Input.Choose(index, row.index))
            check(phone.state.view.ended)
        }
    }

    private fun early(pack: EpisodePack): EpisodePack {
        val key = "choice.${pack.ops.indexOfFirst { it is Op.Ask }}"
        val fields = pack.direction.getValue(key) - setOf("optionPolicy", "optionDelayMs")
        val rule = mapOf("missLimit" to JsonPrimitive(FIRST), "missCost" to JsonPrimitive(RATE))
        return EpisodePack(
            pack.header,
            pack.ops,
            pack.interactions,
            pins = pack.pins,
            direction = pack.direction + (key to JsonObject(fields + rule)),
        ).withHashes()
    }

    private companion object {
        const val NONE = 0
        const val FIRST = 1
        const val RATE = 2
        const val DEFAULT = 3
    }
}
