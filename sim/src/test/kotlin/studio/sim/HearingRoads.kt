package studio.sim

import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.world.Status
import studio.engine.world.World
import studio.kernel.Rng
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack
import studio.script.model.story.Sitting
import studio.script.model.story.question
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** One answer to a move of the sitting, and the last row before it. A clock that ran out leaves the option of the silence. */
internal data class Given(
    val ask: Int,
    val option: Int,
    val input: Input,
    val seq: Int,
)

/** Everything a player did from the first line on, and what he has in [hand] by now. */
internal class Road(
    val step: Step,
    val hand: Vm.Hand,
    val inputs: List<Input> = emptyList(),
    val journal: Journal = Journal(),
    val given: List<Given> = emptyList(),
) {
    val answers get() = given.map { it.ask to it.option }
}

/** Walks a sitting as a player can: every answer, every paper on every claim, every clock left to run out. */
internal class HearingRoads(
    private val title: TitlePack,
    private val pack: EpisodePack,
    private val sitting: Sitting,
) {
    private val asked = sitting.moves.mapNotNull(pack::question).toSet()

    /** The first road to everything that the machine took, and what it sent back to the table. */
    private val taken = mutableMapOf<Input, Road>()
    private val missed = mutableSetOf<Input>()

    /** What the machine took. */
    val accepted: Set<Input> get() = taken.keys

    /** All that he has tried. */
    val tried: Set<Input> get() = taken.keys + missed

    /** Where he stands with something to do, once for all the roads that lead there with the same things in hand. */
    val stands = mutableMapOf<Any, Road>()

    /** Every road once. Two are the same when the same options were taken in the same order. */
    fun all(heard: (Road) -> Unit) = walk({ it.step.world.standing() to it.answers }, heard)

    /** A road for everything that is ever taken, whichever of the many ways led there. */
    fun few(): List<Road> {
        walk({ it.step.world.standing() }) {}
        return taken.values.toList().map(::finish)
    }

    /** Goes on with the first answer that is taken, until the machine has left the sitting. */
    private fun finish(road: Road): Road {
        var end = road
        while (!end.left()) end = go(end, moves(end).first { it.input !in missed })
        return end
    }

    /** Hands a road over when the machine has left the sitting, and goes on until the episode is over. */
    private fun walk(
        same: (Road) -> Any,
        heard: (Road) -> Unit,
    ) {
        val walked =
            Exhaustive<Road, Move<Input>, Any, Stop>(
                hash = same,
                ending = { road -> Stop.ENDED.takeIf { road.step.world.status == Status.ENDED } },
                moves = ::moves,
                apply = { road, move -> go(road, move).also { if (!road.left() && it.left()) heard(it) } },
            ).explore(start(), BUDGET)
        assertEquals(setOf(Stop.ENDED), walked.endings.keys)
        assertEquals(ExplorationFailures(NONE, NONE) to false, walked.failures to walked.budgetExceeded)
    }

    private fun start(): Road {
        val world = World.start(title, pack)
        val step = Vm.run(pack, world)
        return Road(step, Vm.hand(title, pack, world).after(step))
    }

    private fun Road.left() = step.world.cursor.pc >= sitting.until.pc

    private fun moves(road: Road): List<Move<Input>> {
        stands.putIfAbsent(road.step.world.standing(), road)
        return VmMoves.valid(pack, road.step, Rng(SEED), title.manifest.vocab, hand = road.hand).filter { move ->
            val wrong = (move.input as? Input.Submit)?.takeIf { move.key == null }
            wrong == null || road.step.world.pending
                .attempt(wrong.interaction)
                .misses == NONE
        }
    }

    /** What the robot expects of a paper has to come of it, else he would lay it down for ever. */
    private fun go(
        road: Road,
        move: Move<Input>,
    ): Road {
        val input = move.input
        val before = road.step.world
        val next = assertNotNull(Vm.apply(pack, before, input).getOrNull(), "The machine refuses $input")
        val given =
            asked.flatMap { ask ->
                val tried =
                    next.world.pending
                        .attempt(ask)
                        .tried - before.pending.attempt(ask).tried
                tried.map { Given(ask, it, input, before.seq) }
            }
        if (input is Input.Submit) {
            assertEquals(move.key, given.singleOrNull()?.let { OptionKey(it.ask, it.option) }, "What comes of $input")
        }
        val journal = road.journal.append(input, before, next)
        return Road(next, road.hand.after(next), road.inputs + input, journal, road.given + given).also {
            if (given.isNotEmpty()) {
                taken.putIfAbsent(input, it)
            } else if (input is Input.Submit) {
                missed += input
            }
        }
    }

    private companion object {
        const val BUDGET = 200_000
        const val SEED = 0L
        const val NONE = 0
    }
}
