package studio.surfaces

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test
import studio.script.model.ir.EpisodePack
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

    private fun early(pack: EpisodePack): EpisodePack {
        val fields = pack.direction.getValue(KEY) - setOf("optionPolicy", "optionDelayMs")
        val rule = mapOf("missLimit" to JsonPrimitive(FIRST), "missCost" to JsonPrimitive(RATE))
        return EpisodePack(
            pack.header,
            pack.ops,
            pack.interactions,
            direction = pack.direction + (KEY to JsonObject(fields + rule)),
        ).withHashes()
    }

    private companion object {
        const val KEY = "choice.0"
        const val NONE = 0
        const val FIRST = 1
        const val RATE = 2
        const val DEFAULT = 3
    }
}
