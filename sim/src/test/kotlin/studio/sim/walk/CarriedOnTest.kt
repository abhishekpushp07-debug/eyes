package studio.sim.walk

import kotlinx.collections.immutable.persistentMapOf
import org.junit.Test
import studio.engine.world.Carry
import studio.kernel.FlagId
import studio.kernel.MeterId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.pack.TitlePack
import studio.sim.OptionKey
import studio.sim.wordsBeside
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals

/** Every practice season from every beginning, and one small season whose beginnings can be counted by hand. */
@Suppress("MagicNumber") // Places in the small season, written where they are read.
internal class CarriedOnTest {
    private val sample = WalkSample

    /** A case ends with its right answer and with no other. So nobody has these two scenes of p72, where it is unsolved. */
    private val solved = setOf(FlagId("WICK"), FlagId("SHOP"))

    @Test
    fun `from every beginning every practice evening ends, and together they enter every passage`() {
        for (inputs in sample.practice()) {
            inputs.episodes.forEachIndexed { index, pack ->
                val all = CarriedOn.beginnings(inputs.title, inputs.episodes.take(index))
                val name = "${inputs.title.manifest.id.value} ${pack.header.episode}"
                val missed = all.missed(inputs.title, pack)
                System.out.appendLine("$name: ${all.size} beginnings, never entered $missed")
                // At a table that lies open beside a question he has papers and no words. These answers and no others.
                assertEquals(pack.wordsBeside(), missed.filterNot { pack.isUnsolved(it) }.toSet(), name)
            }
        }
    }

    private fun EpisodePack.isUnsolved(place: Any): Boolean =
        ops.withIndex().any { (at, op) ->
            op is Op.JumpUnless && place in at until op.to && op.expr.terms.any { it.negated && it.flag in solved }
        }

    /** Passages and answers that no cover of any beginning takes. */
    private fun List<Beginning>.missed(
        title: TitlePack,
        pack: EpisodePack,
    ): List<Any> {
        val passages = pack.ops.indices.toMutableSet()
        val answers =
            pack.interactions
                .flatMapIndexed { question, def -> def.options.indices.map { OptionKey(question, it) } }
                .toMutableSet()
        for (start in this) {
            for (road in listOf(Road.Best, Road.WrongFirst) + WalkRoads.of(title, pack, start.before).roads) {
                val run = road.play(title, pack, start.before)
                passages.removeAll(run.ops::get)
                answers.removeAll(run.picks.keys)
            }
        }
        return passages.toList() + answers
    }

    @Test
    fun `two evenings leave six beginnings, and the farthest two are lived again by their ways`() {
        val stay = sample.reply(OptionDef("Stay", flags = setOf(FlagId("STAYED"))), OptionDef("Go"))
        val promise =
            sample.reply(
                OptionDef("Promise", flags = setOf(FlagId("WORD"), FlagId("DEBT"))),
                OptionDef("Say it", flags = setOf(FlagId("WORD"))),
                OptionDef("Leave"),
            )
        val evenings = listOf(sample.evening(1, listOf(stay), Op.Ask(0)), sample.evening(2, listOf(promise), Op.Ask(0)))
        val all = CarriedOn.beginnings(sample.title(), evenings, runs = 40)
        assertEquals(6, all.map { it.before.flags }.distinct().size)
        assertEquals(6, all.size)

        val (one, other) = CarriedOn.farthest(all)
        assertEquals(3, one.farFrom(other))
        for (start in listOf(one, other)) {
            val lived =
                evenings.zip(start.way).fold(Carry()) { carry, (evening, road) ->
                    WalkPlan.of(sample.title(), evening, road, carry).after
                }
            assertEquals(start.before, lived)
        }
    }

    @Test
    fun `a meter that stands elsewhere is another beginning`() {
        fun trust(value: Int) = Beginning(Carry(meters = persistentMapOf(MeterId("trust") to value)), emptyList())
        val (low, high) = listOf(1, 2).map(::trust)
        assertNotEquals(low.key, high.key)
        assertEquals(1, low.farFrom(high))
    }

    @Test
    fun `a season with more beginnings than anybody can walk says so`() {
        val asks = List(12) { sample.reply(OptionDef("Yes", flags = setOf(FlagId("F$it"))), OptionDef("No")) }
        val evening = sample.evening(1, asks, *Array(12) { Op.Ask(it) })
        val fault =
            assertFailsWith<IllegalStateException> {
                CarriedOn.beginnings(sample.title(), listOf(evening), runs = 10_000)
            }
        assertEquals("Episode 1 ends in more than 2000 ways, take fewer runs", fault.message)
    }
}
