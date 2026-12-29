package studio.sim.moves

import studio.engine.vm.Input
import studio.kernel.Rng
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Target
import studio.sim.Move
import studio.sim.MoveKind
import studio.sim.OptionKey

/** Resolve against all options on one snapshot, including tried answers. */
internal class CaseMoves(
    private val index: Int,
    private val question: InteractionDef,
    tried: Set<Int>,
    private val resolve: (Target) -> Int?,
) {
    private val remaining = question.options.indices.filterNot(tried::contains)

    init {
        require(index >= 0)
    }

    data class Batch(val moves: List<Move<Input>>, val unavailable: Int, val overflow: Boolean)

    fun case(exhibits: List<Target>, seed: Rng): Batch {
        val tray = exhibits.filter { it is Target.File || it is Target.Pin }.distinct()
        val available = tray.toSet()
        val bound = linkedMapOf<Target, Int>()
        var missing = 0
        var longest = 0
        for (option in remaining) {
            for (pattern in question.options[option].targets.distinct()) {
                if (pattern !is Target.Sequence) continue
                val items = pattern.items
                val closed = Target.Sequence(items)
                if (items.isEmpty() || items.distinct().size != items.size ||
                    !available.containsAll(items) || resolve(closed) != option
                ) {
                    missing++
                    continue
                }
                bound[closed] = option
                longest = maxOf(longest, items.size)
            }
        }
        val samples = sequence {
            val order = seed.fork("case").shuffled(tray).first
            for (start in order.indices) {
                for (length in 1..longest) {
                    yield(Target.Sequence(List(length) { order[(start + it) % order.size] }))
                }
            }
        }
        return submit(bound, samples.take(4 * ReadingMoves.LIMIT), missing)
    }

    /** Supply only answer-lane rows, or only the visible document's numbered lines. */
    fun rows(visible: List<Target>): Batch {
        val rows = visible.distinct().filter {
            it is Target.Line && it.number > 0 || it is LogRowTarget && it.number > 0
        }
        val bound = linkedMapOf<Target, Int>()
        val misses = mutableListOf<Target>()
        for (row in rows) {
            val option = resolve(row)
            if (option == null) misses.add(row) else if (option in remaining) bound[row] = option
        }
        val missing = remaining.sumOf { i -> question.options[i].targets.distinct().count { bound[it] != i } }
        return submit(bound, misses.asSequence(), missing)
    }

    fun foundDate(): Batch {
        val moves = remaining.take(ReadingMoves.LIMIT).map { i ->
            Move<Input>(Input.Choose(index, i), MoveKind.CHOOSE, OptionKey(index, i), right(i))
        }
        return Batch(moves, 0, remaining.size > moves.size)
    }

    private fun right(i: Int) = question.options[i].result == ChoiceResult.RIGHT

    private fun submit(bound: Map<Target, Int>, probes: Sequence<Target>, missing: Int): Batch {
        val moves = mutableListOf<Move<Input>>()
        for ((target, i) in bound) {
            if (moves.size == ReadingMoves.LIMIT) return Batch(moves, missing, true)
            moves.add(Move(Input.Submit(index, target), MoveKind.TARGET, OptionKey(index, i), right(i)))
        }
        if (moves.isNotEmpty()) {
            for (probe in probes) {
                if (moves.size == ReadingMoves.LIMIT) break
                if (probe !in bound && resolve(probe) == null) {
                    moves.add(Move(Input.Submit(index, probe), MoveKind.TARGET, right = false))
                }
            }
        }
        return Batch(moves, missing, false)
    }

    /** Time advancement may replace or retire this particular lock occurrence. */
    class Lock(private val settleSeconds: Int) {
        private var sent = false

        init {
            require(settleSeconds >= 0)
        }

        fun resume(elapsedMs: Long, current: () -> Lock?, advance: (Long) -> Unit, wake: () -> Unit) {
            require(elapsedMs >= 0)
            if (sent || current() !== this) return
            val delay = settleSeconds * 1000L - elapsedMs
            if (delay > 0) advance(delay)
            if (sent || current() !== this) return
            sent = true
            wake()
        }
    }
}
