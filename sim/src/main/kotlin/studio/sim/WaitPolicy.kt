package studio.sim

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import studio.engine.vm.Input
import studio.kernel.Rng
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.story.FieldTable

/** At a question with a clock the player does nothing once in a while. Everywhere else he does what [other] does. */
internal class WaitPolicy<I : Any>(
    private val other: Policy<I>,
) : Policy<I> {
    override fun choose(
        moves: List<Move<I>>,
        history: List<I>,
        rng: Rng,
    ): Move<I> {
        val (waits, acts) = moves.partition { it.kind == MoveKind.WAIT }
        if (waits.isEmpty()) return other.choose(moves, history, rng)
        val nothing = acts.isEmpty() || rng.fork("wait").nextInt(ONCE_IN).first == ZERO
        return if (nothing) waits.first() else other.choose(acts, history, rng)
    }

    private companion object {
        const val ONCE_IN = 4
        const val ZERO = 0
    }
}

/** The questions with a clock, each with the instruction that asks it. */
internal fun EpisodePack.clocks(): Map<Int, Int> =
    buildMap {
        for ((pc, op) in ops.withIndex()) {
            if (op is Op.Ask && field(pc, "deadline") != null) putIfAbsent(op.interaction, pc)
        }
    }

/**
 * Doing nothing until the time is over. What comes of it is an option, or nothing, and the question closes. What it means
 * in a scene outside [FieldMoves] knows.
 */
internal fun EpisodePack.waiting(index: Int): Move<Input>? {
    val pc = clocks()[index]?.takeUnless { interactions[index].tool == FieldTable.TABLE.name } ?: return null
    val options = interactions[index].options
    val option = field(pc, "onTimeout")?.takeIf { it in options.indices }
    val right = option?.let { options[it].result == ChoiceResult.RIGHT }
    return Move(Input.Timeout(index), MoveKind.WAIT, option?.let { OptionKey(index, it) }, right)
}

private fun EpisodePack.field(
    pc: Int,
    name: String,
): Int? = (direction["choice.$pc"]?.get(name) as? JsonPrimitive)?.intOrNull
