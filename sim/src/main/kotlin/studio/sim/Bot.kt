package studio.sim

import studio.kernel.Rng
import java.util.BitSet
import java.util.EnumMap

internal fun interface Policy<I : Any> {
    fun choose(
        moves: List<Move<I>>,
        history: List<I>,
        rng: Rng,
    ): Move<I>
}

/** Capture the immutable pack in the supplied VM functions. Only accepted inputs advance the journal. */
internal class Bot<W : Any, I : Any>(
    private val terminal: (W) -> Stop?,
    private val valid: (W, Rng) -> List<Move<I>>,
    private val apply: (W, I, BitSet) -> W?,
) {
    fun play(
        start: W,
        policy: Policy<I>,
        rng: Rng,
        budget: Int = DEFAULT_BUDGET,
    ): RunTrace<W, I> {
        require(budget >= ZERO)
        val journal = mutableListOf<I>()
        val picks = mutableMapOf<OptionKey, Int>()
        val counts = EnumMap<MoveKind, Int>(MoveKind::class.java)
        val ops = BitSet()
        var world = start
        var random = rng

        fun finish(stop: Stop) =
            RunTrace(journal.toList(), world, ExecutionCounts(ops, picks.toMap(), counts.toMap()), stop)
        while (true) {
            terminal(world)?.let { return finish(it) }
            if (journal.size == budget) return finish(Stop.BUDGET)
            val (draw, next) = random.nextLong()
            random = next
            val moves = valid(world, Rng(draw))
            if (moves.isEmpty()) return finish(Stop.SOFT_LOCK)
            val move = policy.choose(moves, journal, Rng(draw).fork("policy"))
            if (move !in moves) return finish(Stop.FAULTED)
            val after = apply(world, move.input, ops) ?: return finish(Stop.FAULTED)
            world = after
            journal.add(move.input)
            counts.merge(move.kind, ONE, Int::plus)
            move.key?.let { picks.merge(it, ONE, Int::plus) }
        }
    }

    companion object {
        const val DEFAULT_BUDGET = 5000
    }
}

private const val ONE = 1
private const val ZERO = 0
