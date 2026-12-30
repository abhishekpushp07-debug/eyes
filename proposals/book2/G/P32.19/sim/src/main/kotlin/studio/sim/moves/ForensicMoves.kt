package studio.sim.moves

import studio.engine.vm.Input
import studio.engine.vm.Block
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Resolution
import studio.kernel.Rng
import studio.kernel.StoryInstant
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Nothing as EmptyAnswer
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.ir.ViewCue
import studio.script.model.ir.ViewKey
import studio.sim.Move
import studio.sim.MoveKind
import studio.sim.OptionKey

/** Resolve against every option, including tried ones, on the same immutable view. */
internal class ForensicMoves(
    private val index: Int,
    private val question: InteractionDef,
    private val tried: Set<Int>,
    private val seed: Rng,
    private val listOnly: Map<Int, String> = emptyMap(),
    private val resolve: (Target) -> Int?,
) {
    data class Batch(val moves: List<Move<Input>>, val unavailable: Int, val overflow: Boolean) {
        val misses get() = moves.count { it.key == null }
    }

    fun openWhileViewing(): Boolean = opens(seed)

    data class Viewing(val show: ViewKey?, val expectedMs: Long)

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
        return collect(samples, axis.isNotEmpty()) {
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
        return collect(samples, valid) { target ->
            valid && (target == EmptyAnswer || target is SetOf && target.items.size in 2..columns.size &&
                target.items.mapNotNull { columnOf[it] }.distinct().size == target.items.size)
        }
    }

    private fun collect(probes: Sequence<Target>, validView: Boolean, eligible: (Target) -> Boolean): Batch {
        require(index >= 0)
        val moves = mutableListOf<Move<Input>>()
        val aliases = mutableListOf<Move<Input>>()
        val listed = question.options.flatMap { it.targets }.toSet()
        val seen = mutableSetOf<Target>()
        var unavailable = 0
        var overflow = false
        for ((number, option) in question.options.withIndex()) {
            if (number in tried) continue
            if (option.targets.isEmpty()) {
                when {
                    !validView || listOnly[number].isNullOrBlank() -> unavailable++
                    moves.size == ReadingMoves.LIMIT -> overflow = true
                    else -> moves.add(Move(Input.Choose(index, number), MoveKind.CHOOSE, OptionKey(index, number),
                        option.result == ChoiceResult.RIGHT))
                }
            }
            var represented = false
            for (target in option.targets.distinct()) {
                if (!eligible(target) || resolve(target) != number) {
                    unavailable++
                    continue
                }
                if (!seen.add(target)) continue
                // Reserve a slot per reachable option before filling unused slots with alternative targets.
                val destination = if (represented) aliases else moves
                if (destination.size == ReadingMoves.LIMIT) {
                    overflow = true
                    continue
                }
                destination.add(Move(Input.Submit(index, target), MoveKind.TARGET, OptionKey(index, number),
                    option.result == ChoiceResult.RIGHT))
                represented = true
            }
        }
        if (moves.size + aliases.size > ReadingMoves.LIMIT) overflow = true
        moves.addAll(aliases.take(ReadingMoves.LIMIT - moves.size))
        if (moves.isNotEmpty() && moves.size < ReadingMoves.LIMIT) {
            for (target in probes.take(MAX_ATTEMPTS)) {
                if (target in listed || !seen.add(target) || resolve(target) != null) continue
                moves.add(Move(Input.Submit(index, target), MoveKind.TARGET, right = false))
                if (moves.size == ReadingMoves.LIMIT) break
            }
        }
        return Batch(moves, unavailable, overflow)
    }

    /** Capture at lowering, before question numbers can be reused by another publication. */
    class ListReasons(val pack: EpisodePack, reasons: Map<OptionKey, String>) {
        private val entries = reasons.toMap()

        fun forQuestion(index: Int): Map<Int, String> =
            entries.filterKeys { it.interaction == index }.mapKeys { it.key.option }
    }

    sealed interface View {
        val step: Step

        class Lanes(override val step: Step, dots: Collection<StoryInstant>) : View {
            val dots = dots.toList()
        }

        class Lists(override val step: Step, columns: List<List<Target>>) : View {
            val columns = columns.map { it.toList() }
        }
    }

    companion object {
        private const val MAX_ATTEMPTS = 96

        private fun opens(seed: Rng) = seed.fork("view").nextInt(2).first == 0

        /** Supply one seed per arrival, even when no question is open. */
        fun viewing(seed: Rng, cue: ViewCue, instant: Boolean): Viewing = when {
            instant -> Viewing(null, 0L)
            opens(seed) -> Viewing(cue.target, cue.settle * 1000L)
            else -> Viewing(null, cue.fallback * 1000L)
        }

        /** Probe commit outcomes on forks of the original view, without publishing any resulting world. */
        fun inspect(
            pack: EpisodePack,
            step: Step,
            seed: Rng,
            listOnly: ListReasons,
            resolve: (InteractionDef, Target) -> Int?,
            visible: (Step) -> View?,
        ): Batch? {
            val index = (step.block as? Block.NeedsChoice)?.interaction ?: return null
            if (step.world.pending.interaction != index) return null
            val question = pack.interactions.getOrNull(index) ?: return null
            val tried = step.world.pending.attempt(index).tried
            if (listOnly.pack !== pack) return null
            val reasons = listOnly.forQuestion(index)
            if (reasons.keys.any { question.options.getOrNull(it)?.targets?.isEmpty() != true }) return null
            val robot = ForensicMoves(index, question, tried, seed, reasons) { resolve(question, it) }
            val rows = visible(step) ?: return null
            if (rows.step !== step) return null
            val batch = when (rows) {
                is View.Lanes -> robot.lanes(rows.dots)
                is View.Lists -> robot.lists(rows.columns)
            }
            if (question.resolve != Resolution.COMMIT) return batch
            for (move in batch.moves) {
                val next = Vm.apply(pack, step.world, move.input).getOrNull() ?: return null
                if (next.block == Block.Faulted) return null
                val pending = next.world.pending
                if (move.key == null) {
                    if (next.block != step.block || pending.interaction != index ||
                        pending.attempt(index).tried != tried) return null
                } else if (next.block == step.block || pending.interaction == index) {
                    return null
                }
            }
            return batch
        }
    }
}
