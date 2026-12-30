package studio.engine.night

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Test
import studio.kernel.StoryInstant
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Op
import studio.script.model.story.TimelineTable
import studio.testkit.Bench
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The tool asks for the board on each new frame of the story, so a long list of calls must cost next to nothing. */
internal class BigBoardTest {
    @Test
    fun threeHundredCallsAreLaidWithinAFrame() =
        Night(manyCalls()).use { night ->
            measure(night, NOTHING)
            for (row in ONE..KEPT) night.keepRow(row = RING.copy(number = row))
            measure(night, KEPT)
        }

    private fun measure(
        night: Night,
        kept: Int,
    ) {
        val spent = Bench.ownMedianMs(WARM, RUNS) { assertEquals(kept, night.board().entries.size) }
        assertTrue(spent <= LIMIT_MS, "$kept of $CALLS calls kept: $spent ms")
    }

    private fun manyCalls(): EpisodePack {
        val first = checkNotNull(nightPack().ops.firstNotNullOf { (it as? Op.Say)?.at })
        val times = List(CALLS) { first + it.toLong() }
        val desk = nightTable.lanes.last().id
        val facts = times.mapIndexed { index, at -> TimelineTable.Fact(RING.copy(number = index.inc()), desk, at) }
        val pack = nightPack(nightTable.copy(facts = facts))
        return pack.withTables(pack.tables, mapOf("log.calls" to Json.parseToJsonElement(list(times)).jsonObject))
    }

    private fun list(times: List<StoryInstant>): String {
        val rows = times.map { """{"time":"${it.clock}","text":"out","cells":["40114","0:41","Mill"]}""" }
        return """{"form":"calls","columns":["Number","Length","Tower"],"rows":$rows}"""
    }

    private companion object {
        const val NOTHING = 0
        const val CALLS = 300
        const val KEPT = 60
        const val WARM = 20
        const val RUNS = 21
        const val LIMIT_MS = 5.0
    }
}
