package studio.sim.moves

import studio.engine.vm.Input
import studio.kernel.Rng
import studio.kernel.StoryInstant
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Nothing as EmptyAnswer
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.sim.Move
import studio.sim.MoveKind
import studio.sim.OptionKey

/** Resolve against every option, including tried ones, on the same immutable view. */
internal class ForensicMoves(
    private val index: Int,
    private val question: InteractionDef,
    private val tried: Set<Int>,
    private val seed: Rng,
    private val resolve: (Target) -> Int?,
) {
    data class Batch(val moves: List<Move<Input.Submit>>, val unavailable: Int, val overflow: Boolean) {
        val misses get() = moves.count { it.key == null }
    }

    fun openWhileViewing(): Boolean = seed.fork("view").nextInt(2).first == 0

    /** Time carries no date. Never collapse clock readings across days. */
    fun lanes(dots: Collection<StoryInstant>): Batch {
        val day = dots.firstOrNull()?.epochMinute?.floorDiv(1440L)
        val sameDay = dots.all { it.epochMinute.floorDiv(1440L) == day }
        val axis = if (sameDay) dots.map { it.clock }.distinct().sortedBy { it.minuteOfDay } else emptyList()
        val points = axis.toSet()
        val samples = sequence {
            val order = seed.fork("dots").shuffled(axis.indices.toList()).first
            for (gap in 1..axis.size / 2) {
                for (i in order) {
                    val j = (i + gap) % axis.size
                    yield(Target.Time(axis[minOf(i, j)], axis[maxOf(i, j)]))
                }
            }
        }
        return collect(samples) {
            it is Target.Time && it.from in points && it.to in points && it.from.minuteOfDay <= it.to.minuteOfDay
        }
    }

    fun lists(columns: List<List<Target>>): Batch {
        val columnOf = mutableMapOf<Target, Int>()
        val valid = columns.size in 2..4 && columns.withIndex().all { (column, rows) ->
            rows.isNotEmpty() && rows.all { row ->
                (row is LogRowTarget && row.number > 0 || row is Target.Line && row.number > 0) &&
                    columnOf.put(row, column) == null
            }
        }
        val samples = sequence {
            if (!valid) return@sequence
            val bags = columns.mapIndexed { i, rows -> seed.fork("column$i").shuffled(rows).first }
            val cursor = IntArray(bags.size)
            // Sample lazily instead of allocating the Cartesian product.
            while (true) {
                yield(SetOf(bags.mapIndexed { i, bag -> bag[cursor[i]] }))
                val next = bags.indices.firstOrNull { cursor[it] + 1 < bags[it].size } ?: break
                cursor.fill(0, 0, next)
                cursor[next]++
            }
        }
        return collect(samples) { target ->
            valid && (target == EmptyAnswer || target is SetOf && target.items.size in 2..columns.size &&
                target.items.mapNotNull { columnOf[it] }.distinct().size == target.items.size)
        }
    }

    private fun collect(probes: Sequence<Target>, eligible: (Target) -> Boolean): Batch {
        require(index >= 0)
        val moves = mutableListOf<Move<Input.Submit>>()
        val listed = question.options.flatMap { it.targets }.toSet()
        val seen = mutableSetOf<Target>()
        var unavailable = 0
        var overflow = false
        for ((number, option) in question.options.withIndex()) {
            if (number in tried) continue
            for (target in option.targets.distinct()) {
                if (!eligible(target) || resolve(target) != number) {
                    unavailable++
                    continue
                }
                if (!seen.add(target)) continue
                if (moves.size == ReadingMoves.LIMIT) {
                    overflow = true
                    continue
                }
                moves.add(Move(Input.Submit(index, target), MoveKind.TARGET, OptionKey(index, number),
                    option.result == ChoiceResult.RIGHT))
            }
        }
        if (moves.isNotEmpty() && moves.size < ReadingMoves.LIMIT) {
            for (target in probes.take(MAX_ATTEMPTS)) {
                if (target in listed || !seen.add(target) || resolve(target) != null) continue
                moves.add(Move(Input.Submit(index, target), MoveKind.TARGET, right = false))
                if (moves.size == ReadingMoves.LIMIT) break
            }
        }
        return Batch(moves, unavailable, overflow)
    }

    private companion object {
        const val MAX_ATTEMPTS = 96
    }
}
