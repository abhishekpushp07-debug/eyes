package studio.sim

import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.world.Status
import studio.engine.world.World
import studio.kernel.ContactId
import studio.kernel.FlagId
import studio.kernel.PinId
import studio.kernel.Rng
import studio.script.model.Vocab
import studio.script.model.ir.ClaimId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileDef
import java.util.PriorityQueue

/** Where a road ends: at an instruction that has just played or waits for the player, or with one answer given. */
internal class RoadGoal(
    val ops: Set<Int>,
    val answer: OptionKey? = null,
) {
    fun met(
        step: Step,
        given: OptionKey?,
    ): Boolean {
        if (answer != null) return given == answer
        return step.visited.any { it in ops } || step.world.cursor.pc in ops
    }

    fun asked(world: World): Boolean =
        answer != null &&
            (answer.interaction == world.pending.interaction || answer.interaction in world.pending.optional)
}

/** What came of looking for a road. [GAVE_UP] is not a no: the search reached its limit, or the engine refused a move. */
public enum class DeskRoad { THERE, NONE, GAVE_UP }

/** A road, or why there is none here. The engine should have taken every move in [refused]: each one is a fault to report. */
internal class RoadResult(
    val road: List<Move<Input>>?,
    val refused: Set<Input>,
    tired: Boolean,
) {
    val end: DeskRoad =
        when {
            road != null -> DeskRoad.THERE
            tired || refused.isNotEmpty() -> DeskRoad.GAVE_UP
            else -> DeskRoad.NONE
        }
}

/**
 * The robot's own moves in the real engine, so a road that is found is a road that plays. The first walk goes straight
 * for the goal and tells whether there is a road at all. The second looks for the fewest inputs. Neither goes on for
 * ever: without a limit an episode with many early choices would hold the desk for minutes.
 */
internal class RoadSearch(
    private val pack: EpisodePack,
    private val vocab: Vocab?,
    private val goal: RoadGoal,
    private val sources: List<MoveSource> = MoveSources.all,
    private val files: List<FileDef> = emptyList(),
) {
    /** By the shortest road that he can walk with what is in his [hand] by then, or by any at all without one. */
    fun from(
        start: Step,
        hand: Vm.Hand? = null,
    ): RoadResult {
        val stand = Stand(start, hand)
        val ahead = RoadAhead(pack, start.world.player, goal.ops, files)
        val first = Walk(ahead, null)
        val direct = first.run(stand) ?: return RoadResult(null, first.refused, first.tired)
        val second = Walk(ahead, direct.length)
        return RoadResult((second.run(stand) ?: direct).road(), first.refused + second.refused, false)
    }

    /** [known] is the length of the road that a shorter one has to beat. */
    private inner class Walk(
        private val ahead: RoadAhead,
        private val known: Int?,
    ) {
        private val reads = if (known == null) ahead.needed else ahead.flags
        private val nearest =
            compareBy<Node>({
                if (known ==
                    null
                ) {
                    it.left
                } else {
                    it.length + it.left
                }
            }, { it.left }, { it.length }, { it.order })
        private val open = PriorityQueue(nearest)
        private val seen = mutableSetOf<Place>()
        private var order = NONE
        val refused = mutableSetOf<Input>()
        val tired: Boolean get() = seen.size >= if (known == null) BUDGET else POLISH

        fun run(start: Stand): Node? {
            add(start, null, null)
            while (!tired) {
                val node = open.poll() ?: return null
                if (goal.met(node.step, node.move?.key)) return node
                if (!seen.add(place(node))) continue
                for (move in VmMoves.valid(pack, node.step, SAMPLE, vocab, sources, node.stand.hand)) {
                    val next = Vm.apply(pack, node.step.world, move.input).getOrNull()
                    if (next == null) refused += move.input else add(node.stand.next(next), move, node)
                }
            }
            return null
        }

        private fun add(
            stand: Stand,
            move: Move<Input>?,
            from: Node?,
        ) {
            val left = left(stand.step, move)
            val lines = from?.met?.lines.orEmpty() + stand.step.visited.filter { it in ahead.heard }
            val answers = from?.met?.answers.orEmpty() + listOfNotNull(move?.key?.takeIf { it in ahead.told })
            val node = Node(stand, move, from, Costs(left, order++), Met(lines, answers))
            if (left != RoadAhead.NEVER && (known == null || node.length + left < known)) open.add(node)
        }

        private fun left(
            step: Step,
            move: Move<Input>?,
        ): Int {
            val world = step.world
            val way = ahead.inputs(world.cursor.pc)
            return when {
                goal.met(step, move?.key) -> NONE
                world.status != Status.RUNNING -> RoadAhead.NEVER
                goal.asked(world) -> ONE
                way == RoadAhead.NEVER || !ahead.possible(world.cursor.pc, world.flags) -> RoadAhead.NEVER
                else -> way + if (goal.answer == null) NONE else ONE
            }
        }

        private fun place(node: Node): Place {
            val world = node.step.world
            val pc = world.cursor.pc

            fun <T> Iterable<T>.still(last: Map<T, Int>) =
                filterTo(mutableSetOf()) { fact ->
                    last[fact]?.let { it >= pc } ==
                        true
                }
            val questions = world.pending.optional + listOfNotNull(world.pending.interaction)
            return Place(
                pc,
                world.flags.still(reads),
                world.inventory.pins.keys
                    .still(ahead.pins) to
                    world.pending.offers.keys
                        .still(ahead.pins),
                Talk(
                    Met(node.met.lines.still(ahead.heard), node.met.answers.still(ahead.told)),
                    if (pc <= ahead.tested) node.patience else emptyMap(),
                    RoomTable.heard(pack, world),
                ),
                questions.associateWith { world.pending.attempt(it).let { given -> given.tried to given.pins.size } },
            )
        }
    }

    private class Costs(
        val left: Int,
        val order: Int,
    )

    private class Node(
        val stand: Stand,
        val move: Move<Input>?,
        val from: Node?,
        costs: Costs,
        val met: Met,
    ) {
        val step: Step get() = stand.step
        val left: Int = costs.left
        val order: Int = costs.order
        val length: Int = from?.length?.inc() ?: NONE

        /** What is left of it, for each contact who has lost some since the start of the search. */
        val patience: Map<ContactId, Int> =
            from?.patience.orEmpty() +
                step.emits.filterIsInstance<Emit.PatienceChanged>().associate { it.contact to it.left }

        fun road(): List<Move<Input>> = generateSequence(this) { it.from }.mapNotNull { it.move }.toList().asReversed()
    }

    /** What only some roads bring and an answer points at: lines of the script, and answers that came with something. */
    private data class Met(
        val lines: Set<Int>,
        val answers: Set<OptionKey>,
    )

    private data class Talk(
        val met: Met,
        val patience: Map<ContactId, Int>,
        /** What stands on the record of a sitting, for the papers that can be laid against it. */
        val record: Set<Pair<Int, ClaimId>>,
    )

    /** Everything the rest of the way can depend on. Only the first road to a place is followed. */
    private data class Place(
        val pc: Int,
        val flags: Set<FlagId>,
        val pins: Pair<Set<PinId>, Set<PinId>>,
        val talk: Talk,
        val tried: Map<Int, Pair<Set<Int>, Int>>,
    )

    private companion object {
        const val NONE = 0
        const val ONE = 1

        // Places to compare. No shorter road was ever found after the first 5000, in 222 searches through five titles.
        const val BUDGET = 20_000
        const val POLISH = 5_000
        const val SEED = 1L
        val SAMPLE = Rng(SEED)
    }
}
