package studio.sim

import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.world.Status
import studio.engine.world.World
import studio.kernel.Rng
import studio.script.model.Vocab
import studio.script.model.ir.EpisodePack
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
) {
    fun from(start: Step): RoadResult {
        val ahead = RoadAhead(pack, start.world.player, goal.ops)
        val first = Walk(ahead, null)
        val direct = first.run(start) ?: return RoadResult(null, first.refused, first.tired)
        val second = Walk(ahead, direct.length)
        return RoadResult((second.run(start) ?: direct).road(), first.refused + second.refused, false)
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
        private val seen = mutableSetOf<RoadPlace>()
        private var order = NONE
        val refused = mutableSetOf<Input>()
        val tired: Boolean get() = seen.size >= if (known == null) BUDGET else POLISH

        fun run(start: Step): Node? {
            add(start, null, null)
            while (!tired) {
                val node = open.poll() ?: return null
                if (goal.met(node.step, node.move?.key)) return node
                if (!seen.add(ahead.place(node.step.world, node.told, reads))) continue
                for (move in VmMoves.valid(pack, node.step, SAMPLE, vocab, sources)) {
                    val next = Vm.apply(pack, node.step.world, move.input).getOrNull()
                    if (next == null) refused += move.input else add(next, move, node)
                }
            }
            return null
        }

        private fun add(
            step: Step,
            move: Move<Input>?,
            from: Node?,
        ) {
            val left = left(step, move)
            val told = (from?.told ?: RoadTold()).after(step, move?.key, ahead)
            val node = Node(step, move, from, Costs(left, order++), told)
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
    }

    private class Costs(
        val left: Int,
        val order: Int,
    )

    private class Node(
        val step: Step,
        val move: Move<Input>?,
        val from: Node?,
        costs: Costs,
        val told: RoadTold,
    ) {
        val left: Int = costs.left
        val order: Int = costs.order
        val length: Int = from?.length?.inc() ?: NONE

        fun road(): List<Move<Input>> = generateSequence(this) { it.from }.mapNotNull { it.move }.toList().asReversed()
    }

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
