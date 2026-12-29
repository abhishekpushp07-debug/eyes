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
import studio.script.model.ir.Target
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** What the robot thinks of by itself outside. The engine has to take all of it, and every evening goes on after it. */
internal class FieldMovesTest {
    private val inputs = LocalSimulation.field
    private val pack = inputs.episodes.single()
    private val start = World.start(inputs.title, pack)

    @Test
    fun twoThousandOrdersForEachSceneEndEveryWayAndReplay() {
        for (index in pack.interactions.indices) {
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
        for (index in pack.interactions.indices) {
            val step = Vm.run(pack, start).until(index, Rng(LAST)).step
            val moves = VmMoves.valid(pack, step, Rng(LAST)).map { it.input }
            val examples = pack.interactions[index].options.flatMap { it.targets }
            assertEquals<List<Input>>(examples.map { Input.Submit(index, it) }, moves.take(examples.size))
            val own = moves.drop(examples.size)
            assertEquals(Input.Timeout(index), own.last())
            assertTrue(own.dropLast(ONE).all { (it as Input.Submit).target is Target.Sequence })
        }
    }

    @Test
    fun whoUnderstoodTheSceneLosesFarLessOftenThanWhoGuesses() {
        for (index in pack.interactions.indices) {
            val step = Vm.run(pack, start).until(index, Rng(LAST)).step
            val orders = SEEDS.map { FieldMoves(Rng(it)).moves(pack, step) }
            val (understood, guessed) = listOf(NONE, ONE).map { nth -> orders.count { it[nth].right == false } }
            assertTrue(understood * TWO < guessed, "scene $index: lost $understood, guessed $guessed")
            System.out.appendLine("scene $index: lost $understood, guessed $guessed")
        }
    }

    @Test
    fun whoLetsTheTimePassGoesOnToo() {
        val silent =
            object : Policy<Input> {
                override fun choose(
                    moves: List<Move<Input>>,
                    history: List<Input>,
                    rng: Rng,
                ) = moves.single { it.input is Input.Timeout }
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
