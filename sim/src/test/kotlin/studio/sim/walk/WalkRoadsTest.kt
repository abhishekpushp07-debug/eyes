package studio.sim.walk

import org.junit.Test
import studio.engine.vm.Input
import studio.engine.world.Carry
import studio.engine.world.World
import studio.kernel.EndingId
import studio.kernel.FlagId
import studio.kernel.PinId
import studio.kernel.Rng
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PinDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.story.EndingTable
import studio.sim.CompiledInputs
import studio.sim.OptionKey
import studio.sim.Random
import studio.sim.VmRun
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The practice titles as they are, and one small evening with a door that nobody can open. */
@Suppress("MagicNumber") // Places in the small evening, written where they are read.
internal class WalkRoadsTest {
    private val sample = WalkSample
    private val stayOrGo = sample.reply(OptionDef("Stay", flags = setOf(FlagId("STAYED"))), OptionDef("Go"))

    @Test
    fun `the roads of every practice title take all that four hundred players took`() {
        for (inputs in sample.practice()) {
            var before = Carry()
            for (pack in inputs.episodes) {
                val cover = WalkRoads.of(inputs.title, pack, before)
                val plans = cover.roads.map { WalkPlan.of(inputs.title, pack, it, before) }
                val name = "${inputs.title.manifest.id.value} ${pack.header.episode}"
                System.out.appendLine("$name: ${cover.roads.size} roads, untaken ${cover.untaken}")
                val taken = plans.flatMapTo(mutableSetOf()) { it.picks }
                assertEquals(emptySet(), picksOfMany(inputs, pack, before) - taken, name)
                assertTrue(cover.roads.size <= 12, name)
                before = WalkPlan.of(inputs.title, pack, before = before).after
            }
        }
    }

    private fun picksOfMany(
        inputs: CompiledInputs,
        pack: EpisodePack,
        before: Carry,
    ): Set<OptionKey> {
        val start = World.start(inputs.title, pack, before)
        val play = VmRun(pack, inputs.title.manifest.vocab)
        return (0L until 400L).flatMapTo(mutableSetOf()) { play.play(start, Random<Input>(), Rng(it)).picks.keys }
    }

    @Test
    fun `what nobody can reach is named once and by its place`() {
        val door = sample.reply(OptionDef("Knock"), OptionDef("Wait"))
        val pack =
            sample.evening(
                1,
                listOf(stayOrGo, door),
                Op.Ask(0),
                Op.JumpUnless(sample.only("STAYED"), 5),
                sample.says("Good"),
                Op.JumpUnless(sample.only("NEVER"), 9),
                sample.says("The door is open"),
                Op.Ask(1),
                sample.says("Come in"),
            )
        val cover = WalkRoads.of(sample.title(), pack, runs = 40)
        assertEquals(2, cover.roads.size)
        assertEquals(listOf<Place>(Place.Passage(6)), cover.untaken)
    }

    @Test
    fun `every ending of the last evening has its road, and what hangs on an earlier one is no fault`() {
        fun ending(
            id: String,
            flags: String?,
            vararg chose: EndingTable.Settled,
        ) = EndingTable.Ending(EndingId(id), id, listOf(EndingTable.Row(flags?.let(sample::only), chose.toList())))
        val table =
            EndingTable(
                2,
                listOf(
                    ending("home", "STAYED"),
                    ending("away", null, EndingTable.Settled(2, 0, 1)),
                    ending("nowhere", "NEVER"),
                    ending("earlier", null, EndingTable.Settled(1, 0, 1)),
                ),
            )
        val title = sample.title(EndingTable.TABLE.name to EndingTable.TABLE.encode(table))
        val cover = WalkRoads.of(title, sample.evening(2, listOf(stayOrGo), Op.Ask(0)), runs = 40)
        assertEquals(2, cover.roads.size)
        assertEquals(listOf<Place>(Place.Ending(2)), cover.untaken)
    }

    /** Eight right answers in a row, a pin that lies behind them and a word that must never have been said. */
    @Test
    fun `what the dice would find once in twenty thousand evenings is found on purpose`() {
        val key = PinId("P01")
        val stone = PinId("P02")
        val asks =
            List(8) { sample.reply(OptionDef("Yes", flags = setOf(FlagId("F$it"))), OptionDef("No"), OptionDef("Why")) }
        val slip = sample.reply(OptionDef("Say it", flags = setOf(FlagId("SAID"))), OptionDef("Say nothing"))
        val proof =
            InteractionDef(
                Presentation.PROOF,
                null,
                Resolution.COMMIT,
                "Show me",
                null,
                listOf(OptionDef("The key", pins = setOf(key)), OptionDef("A stone", pins = setOf(stone))),
            )
        val all = List(8) { "F$it" }.joinToString("+")
        val guard = 3 + 9
        val pack =
            sample.evening(
                1,
                asks + slip + proof,
                Op.Grant(stone),
                *Array(9) { Op.Ask(it) },
                Op.JumpUnless(sample.only("$all-SAID"), guard + 3),
                Op.Grant(key),
                sample.says("Take the key"),
                Op.Ask(9),
                pins = listOf(PinDef(key, "Key", "A key"), PinDef(stone, "Stone", "A stone")),
            )
        val table =
            EndingTable(
                1,
                listOf(EndingTable.Ending(EndingId("out"), "Out", listOf(EndingTable.Row(sample.only(all))))),
            )
        val title = sample.title(EndingTable.TABLE.name to EndingTable.TABLE.encode(table))
        assertEquals(emptyList(), WalkRoads.of(title, pack, runs = 40).untaken)
        val road = Road.Toward(Place.Answer(guard + 3, 0), 0)
        assertEquals(WalkPlan.of(title, pack, road).beats, WalkPlan.of(title, pack, road).beats)
    }

    /** One wrong proof too many and nobody asks for the third. */
    @Test
    fun `a wrong answer that needs a patience nobody has lost is found by answering right before`() {
        val inputs = sample.practice().single { it.title.manifest.id.value == "big" }
        val pack = inputs.episodes.first()
        val last =
            pack.ops.indexOfLast {
                (it as? Op.Ask)?.let { ask -> pack.interactions[ask.interaction].present } ==
                    Presentation.PROOF
            }
        val road = Road.Toward(Place.Answer(last, 1), 0)
        val question = (pack.ops[last] as Op.Ask).interaction
        assertTrue(OptionKey(question, 1) in WalkPlan.of(inputs.title, pack, road).picks)
    }

    @Test
    fun `there are never more than twelve roads, and what they leave out is said`() {
        val many = sample.reply(*Array(15) { OptionDef("Answer $it") })
        val cover = WalkRoads.of(sample.title(), sample.evening(1, listOf(many), Op.Ask(0)))
        assertEquals(12, cover.roads.size)
        assertEquals(3, cover.untaken.size)
        assertTrue(cover.untaken.all { it is Place.Answer && it.op == 2 })
    }
}
