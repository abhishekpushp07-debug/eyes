package studio.sim

import org.junit.Test
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Vm
import studio.engine.world.World
import studio.kernel.PinId
import studio.script.model.ir.Op
import studio.script.model.story.FieldBrief
import studio.script.model.story.FieldTable
import studio.script.model.story.FieldTruth
import studio.script.model.story.Order
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull

/** The fixture of the three scenes outside: every end can be reached, and each one is told apart from the others. */
internal class FieldFixtureTest {
    private val title = LocalSimulation.field.title
    private val pack =
        LocalSimulation.field.episodes
            .single()

    private val scenes = assertNotNull(FieldTable.TABLE.of(pack)).scenes.keys

    /** What everybody has in the end, also without a picture. */
    private val scrap = PinId("P02")

    /** The campaign of `simTitles`, with its runs and its seed. */
    @Test
    fun theRobotsReachNineEndsAndNoneIsStuck() {
        val report = Playtest(title, LocalPacks.field, emptyList()).run(RUNS, SEED).report
        assertEquals(mapOf(Stop.ENDED to RUNS), report.stops.single())
        val ends = pack.interactions.flatMapIndexed { index, it -> it.options.indices.map { OptionKey(index, it) } }
        assertEquals(NINE, ends.count { it.interaction in scenes })
        assertEquals(ends.toSet(), report.visits.single().keys)
    }

    @Test
    fun nineEveningsEndWithNineDifferentSetsOfFlags() {
        for ((name, evening) in evenings) {
            val (orders, flags) = evening
            assertEquals(flags, played(orders).flags.map { it.value }.toSet(), name)
        }
        assertEquals(NINE, evenings.values.distinctBy { it.second }.size)
    }

    @Test
    fun everyEndSaysALineOfItsOwn() {
        val said =
            scenes.flatMap { pack.interactions[it].options }.map {
                it.outcome
                    .filterIsInstance<Op.Say>()
                    .single()
                    .body
            }
        assertEquals(NINE, said.toSet().size)
    }

    /** All he can go by is what he reads. How many people are about decides how close he may come, so every corner says it. */
    @Test
    fun everyCueSaysWhetherTheStreetIsFull() {
        val table = assertNotNull(FieldTable.TABLE.of(pack))
        val walk = table.scenes.values.single { it.brief is FieldBrief.Follow }
        val turns = assertIs<FieldTruth.Follow>(walk.truth).corners
        for ((corner, turn) in assertIs<FieldBrief.Follow>(walk.brief).corners.zip(turns)) {
            val said = listOf(FULL, EMPTY).map { words -> words.any { it in corner.cue } }
            assertEquals(listOf(turn.crowded, !turn.crowded), said, corner.cue)
        }
    }

    private fun played(orders: List<Order>): World {
        val start = Vm.run(pack, World.start(title, pack))
        val end =
            orders.fold(start) { step, order ->
                val open = assertIs<Block.NeedsChoice>(step.block)
                assertNotNull(Vm.apply(pack, step.world, Input.Submit(open.interaction, order.target())).getOrNull())
            }
        val asked = assertIs<Block.NeedsChoice>(end.block)
        val last = assertNotNull(Vm.apply(pack, end.world, Input.Present(asked.interaction, scrap)).getOrNull())
        assertEquals(Block.Ended, last.block)
        return last.world
    }

    /** None of these orders stands in the binding, so the scene itself has to know where each one ends. */
    private companion object {
        const val RUNS = 400
        const val SEED = 1L
        const val NINE = 9
        val FULL = listOf("Shoulder to shoulder", "full of")
        val EMPTY = listOf("empty", "Nobody else")

        val lamp = pictures("310 1000 1450")
        val umbrella = pictures("900 1700")
        val rain = pictures("300 2100")

        /** He was noticed once, and once does no harm. */
        val quiet = walk("tram.near", "bridge.near", "steps.far", "lane.near", "dust.far")
        val loud = walk("tram.near", "bridge.near", "steps.far", "lane.near", "dust.near")
        val lost = walk("tram.near", "bridge.far", "wall.far", "square.near")

        val both = raid("gate" to "one", "roof" to "two")
        val printer = raid("back" to "one", "gate" to "two")
        val roof = raid("back" to "two", "roof" to "three")

        val evenings =
            mapOf(
                "a face, a loud walk, and all of them at the roof" to
                    evening("FACE SEEN EMPTY", lamp, loud, roof),
                "only an umbrella, a loud walk, and all of them at the roof" to
                    evening("UMBRELLA SEEN EMPTY", umbrella, loud, roof),
                "nothing goes well" to evening("BLIND SEEN EMPTY", rain, loud, roof),
                "nothing on the roll, and then nothing goes wrong" to evening("BLIND TAILED HELD", rain, quiet, both),
                "a bad start, a loud walk, a good end" to evening("BLIND SEEN HELD", rain, loud, both),
                "lost on the way, and a good end" to evening("BLIND GONE HELD", rain, lost, both),
                "a face is enough" to evening("FACE GONE HELD", lamp, lost, both),
                "a face, and the boy gets away" to evening("FACE GONE PRICE", lamp, lost, printer),
                "a face, and nobody to go with it" to evening("FACE GONE EMPTY", lamp, lost, roof),
            )

        fun evening(
            flags: String,
            vararg orders: Order,
        ) = orders.toList() to flags.split(" ").toSet()

        fun pictures(frames: String) = Order(frames.split(" ").map { Order.Move("yard-gate", it) })

        fun walk(vararg steps: String) =
            Order(listOf("stalls", "stop", "bridge", "theatre", "lane").zip(steps) { at, step -> Order.Move(at, step) })

        fun raid(vararg posts: Pair<String, String>) = Order(posts.map { (door, unit) -> Order.Move(door, unit) })
    }
}
