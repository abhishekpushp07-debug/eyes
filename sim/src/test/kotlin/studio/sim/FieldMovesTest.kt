package studio.sim

import kotlinx.collections.immutable.toPersistentList
import org.junit.Test
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.engine.world.World
import studio.kernel.Rng
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Target
import studio.script.model.story.FieldBrief
import studio.script.model.story.FieldTable
import studio.script.model.story.FieldTruth
import studio.script.model.story.Order
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** What the robot thinks of by itself outside. The engine has to take all of it, and every evening goes on after it. */
internal class FieldMovesTest {
    private val inputs = LocalSimulation.field
    private val pack = inputs.episodes.single()
    private val start = World.start(inputs.title, pack)

    /** The three scenes. The last question of the evening asks for a proof. */
    private val outside = checkNotNull(FieldTable.TABLE.of(pack)).scenes.keys

    @Test
    fun twoThousandOrdersForEachSceneEndEveryWayAndReplay() {
        for (index in outside) {
            val ends = mutableMapOf<Int, Int>()
            var orders = NONE
            for (seed in SEEDS) {
                val waiting = Vm.run(pack, start).until(index, Rng(seed))
                val own = FieldMoves(Rng(seed)).moves(pack, waiting.step).filter { it.input is Input.Submit }
                orders += own.size
                for (move in own) ends.merge(played(waiting, move, Rng(seed)), ONE, Int::plus)
            }
            assertEquals(ORDERS, orders)
            assertEquals(
                pack.interactions[index]
                    .options.indices
                    .toSet(),
                ends.keys,
            )
            assertTrue(ends.values.all { it >= OFTEN }, "scene $index: $ends")
            System.out.appendLine("scene $index: $orders orders, ends $ends")
        }
    }

    /** One evening with [move] at this question. The option it ends on has to be the one the robot expected. */
    private fun played(
        waiting: Waiting,
        move: Move<Input>,
        rng: Rng,
    ): Int {
        val index = (waiting.step.block as Block.NeedsChoice).interaction
        val after = assertNotNull(Vm.apply(pack, waiting.step.world, move.input).getOrNull(), "${move.input}")
        val tail = Bot.play(pack, after.world, Random(), rng)
        assertEquals(Stop.ENDED, tail.stop, "${move.input}")

        val journal = Journal((waiting.journal + move.input + tail.journal).toPersistentList())
        val again = assertIs<ReplayResult.Finished>(Replayer.replay(pack, start, journal)).step.world
        assertEquals(WorldHash.of(tail.world), WorldHash.of(again))
        assertEquals(tail.world.pending, again.pending)
        return again.pending
            .attempt(index)
            .tried
            .single()
            .also { assertEquals(OptionKey(index, it), move.key) }
    }

    private class Waiting(
        val step: Step,
        val journal: List<Input>,
    )

    /** Random answers until this question is open. */
    private fun Step.until(
        index: Int,
        rng: Rng,
    ): Waiting {
        var step = this
        val journal = mutableListOf<Input>()
        while (step.block != Block.NeedsChoice(index)) {
            val input = Random<Input>().choose(VmMoves.valid(pack, step, rng), journal, rng).input
            step = assertNotNull(Vm.apply(pack, step.world, input).getOrNull(), "$input")
            journal += input
        }
        return Waiting(step, journal)
    }

    @Test
    fun theRobotIsOfferedTheExamplesFirstThenItsOwnIdeasAndThenSilence() {
        for (index in outside) {
            val step = Vm.run(pack, start).until(index, Rng(LAST)).step
            // A picture that lies there to be kept is no answer to this question.
            val moves = VmMoves.valid(pack, step, Rng(LAST)).map { it.input }.filterNot { it is Input.PinIt }
            val examples = pack.interactions[index].options.flatMap { it.targets }
            assertEquals<List<Input>>(examples.map { Input.Submit(index, it) }, moves.take(examples.size))
            val own = moves.drop(examples.size)
            assertEquals(Input.Timeout(index), own.last())
            assertTrue(own.dropLast(ONE).all { (it as Input.Submit).target is Target.Sequence })
        }
    }

    @Test
    fun whoUnderstoodTheSceneLosesFarLessOftenThanWhoGuesses() {
        for (index in outside) {
            val step = Vm.run(pack, start).until(index, Rng(LAST)).step
            val orders = SEEDS.map { FieldMoves(Rng(it)).moves(pack, step) }
            val (understood, guessed) = listOf(NONE, ONE).map { nth -> orders.count { it[nth].right == false } }
            assertTrue(understood * TWO < guessed, "scene $index: lost $understood, guessed $guessed")
            System.out.appendLine("scene $index: lost $understood, guessed $guessed")
        }
    }

    @Test
    fun aGuessMayBeNothingAndMayBeEverythingAndNoMoveIsOfferedTwice() {
        for (index in outside) {
            val step = Vm.run(pack, start).until(index, Rng(LAST)).step
            val orders = SEEDS.map { FieldMoves(Rng(it)).moves(pack, step)[ONE].order() }
            val sizes =
                when (val brief = checkNotNull(FieldTable.TABLE.of(pack)).scenes.getValue(index).brief) {
                    is FieldBrief.Watch -> NONE..brief.shots
                    is FieldBrief.Follow -> brief.corners.size..brief.corners.size
                    is FieldBrief.Raid -> NONE..brief.units.size
                }.toSet()
            assertEquals(sizes, orders.map { it.moves.size }.toSet(), "scene $index")
            for (seed in SEEDS) {
                val moves = VmMoves.valid(pack, step, Rng(seed)).map { it.input }
                assertEquals(moves.distinct(), moves)
            }
        }
    }

    /** What the fixture does not have: a door that nobody runs to, and a question that waits for ever. */
    @Test
    fun whoUnderstoodGuardsNoDoorInVainAndNobodyIsSilentWithoutADeadline() {
        val raid = outside.max()
        val step = Vm.run(pack, start).until(raid, Rng(LAST)).step
        val scenes = checkNotNull(FieldTable.TABLE.of(pack)).scenes
        val scene = scenes.getValue(raid)
        val printer = FieldTruth.Raid((scene.truth as FieldTruth.Raid).runners.take(ONE))
        val table = FieldTable(scenes + (raid to scene.copy(truth = printer)))
        val scenery = mapOf(FieldTable.TABLE.name to FieldTable.TABLE.encode(table))
        val calm = EpisodePack(pack.header, pack.ops, pack.interactions, direction = scenery)
        val moves = SEEDS.flatMap { FieldMoves(Rng(it)).moves(calm, step).also { own -> assertEquals(TWO, own.size) } }
        assertTrue(moves.all { it.input is Input.Submit })
        val doors = moves.filterIndexed { nth, _ -> nth % TWO == NONE }.flatMap { it.order().moves }.map { it.at }
        assertEquals(setOf("back", "gate"), doors.toSet())
    }

    private fun Move<Input>.order() = assertNotNull(Order.of((input as Input.Submit).target))

    @Test
    fun whoLetsTheTimePassGoesOnToo() {
        val silent =
            object : Policy<Input> {
                override fun choose(
                    moves: List<Move<Input>>,
                    history: List<Input>,
                    rng: Rng,
                ) = moves.find { it.input is Input.Timeout } ?: moves.first { it.input is Input.Present }
            }
        val trace = Bot.play(pack, start, silent, Rng(LAST))
        assertEquals(Stop.ENDED, trace.stop)
        assertEquals(
            setOf("BLIND", "GONE", "EMPTY"),
            trace.world.flags
                .map { it.value }
                .toSet(),
        )
        assertEquals(pack.interactions.size, trace.picks.size, "each silence counts for its option")
        for ((key, _) in trace.picks) {
            assertEquals(
                setOf(key.option),
                trace.world.pending
                    .attempt(key.interaction)
                    .tried,
            )
        }
        val replay = Replayer.replay(pack, start, Journal(trace.journal.toPersistentList()))
        assertEquals(trace.world.pending, assertIs<ReplayResult.Finished>(replay).step.world.pending)
    }

    private companion object {
        /** Each seed gives one order that makes sense and one that need not. */
        const val LAST = 1000L
        val SEEDS = ONE..LAST
        const val NONE = 0
        const val ONE = 1
        const val TWO = 2
        const val ORDERS = 2000
        const val OFTEN = 50
    }
}
