package studio.sim.moves

import studio.engine.world.Item
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.ChoiceResult
import studio.sim.Move
import studio.sim.MoveKind
import studio.sim.OptionKey
import studio.kernel.Fold
import studio.kernel.Rng
import studio.script.model.ir.Details
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Nothing as EmptyAnswer
import studio.script.model.ir.Phrase
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target

/** Rebuild from one open question. The caller supplies only unambiguous, selectable items in display order. */
internal object ReadingMoves {
    const val LIMIT = 24
    data class Batch(
        val moves: List<Move<Input.Submit>>,
        val overflow: Boolean,
        val unavailable: Int,
        val ambiguous: Int,
    ) {
        val inputs get() = moves.map { it.input }
        val probes get() = moves.count { it.key == null }
    }

    /** Materialize only selectable rows from this step. Duplicate identities cannot be disambiguated by Submit. */
    data class Visible(
        val lines: List<Pair<Target, String>>,
        val chips: List<Target>,
        val capacity: Int,
        val panels: List<Target>,
    )

    private fun List<Target>.uniqueRows(): List<Target> =
        groupingBy { it }.eachCount().filterValues { it == 1 }.keys.toList()

    /** Run miss probes on the same immutable fork. No history or option credit is committed here. */
    fun inspect(pack: EpisodePack, step: Step, seed: Rng, visible: (Step) -> Visible?): Batch? {
        val index = (step.block as? Block.NeedsChoice)?.interaction ?: return null
        val pending = step.world.pending
        if (pending.interaction != index) return null
        val question = pack.interactions.getOrNull(index) ?: return null
        val rows = visible(step) ?: return null
        if (rows.capacity < 0) return null
        val lines = rows.lines.groupBy { it.first }.filterValues { it.size == 1 }.mapValues { it.value.single().second }
        val tried = pending.attempt(index).tried
        val batch = collect(index, question, tried, lines, rows.chips.uniqueRows(), rows.capacity,
            rows.panels.uniqueRows(), seed)
        for (move in batch.moves) {
            if (move.key != null) continue
            val next = Vm.apply(pack, step.world, move.input).getOrNull() ?: return null
            if (next.block != step.block || next.world.pending.interaction != index ||
                next.world.pending.attempt(index).tried != tried) return null
        }
        return batch
    }

    /** Chat-only phrase question. Never read a cached transcript, a media caption or a deleted preview. */
    fun inspectChat(
        pack: EpisodePack,
        step: Step,
        seed: Rng,
        displayed: Map<ThreadId, Set<Int>>,
    ): Batch? = inspect(pack, step, seed) { current ->
        val lines = mutableListOf<Pair<Target, String>>()
        for ((thread, visible) in displayed.entries.sortedBy { it.key.value }) {
            val items = current.world.threads[thread]?.items ?: continue
            val seen = mutableSetOf<Int>()
            for (item in items) {
                if (item.seq !in visible) continue
                if (!seen.add(item.seq)) return@inspect null
                val bubble = item as? Item.Bubble ?: continue
                val text = (bubble.body as? Body.Text)?.text ?: continue
                val folded = Fold.normalize(text)
                if (folded.isNotBlank()) lines.add(Target.Message(thread, folded) to text)
            }
        }
        Visible(lines, emptyList(), 0, emptyList())
    }

    fun collect(
        index: Int,
        question: InteractionDef,
        tried: Set<Int>,
        words: Map<Target, String>,
        chips: List<Target>,
        capacity: Int,
        panels: List<Target>,
        seed: Rng,
    ): Batch {
        require(index >= 0 && capacity >= 0)
        // Reserve tried answers too. A collision must never become a probe or a different option.
        val owners = mutableMapOf<Target, Int>()
        val conflicts = mutableSetOf<Target>()
        for ((number, option) in question.options.withIndex()) {
            for (target in option.targets) {
                if (owners.getOrPut(target) { number } != number) conflicts.add(target)
            }
        }
        val all = owners.keys
        val offered = linkedSetOf<Target>()
        val sources = linkedMapOf<Target, List<String>>()
        val sets = mutableListOf<SetOf>()
        val unique = chips.distinct()
        var missing = 0
        var overflow = false
        fun offer(target: Target) {
            if (offered.size < LIMIT) offered.add(target) else if (target !in offered) overflow = true
        }

        for ((number, option) in question.options.withIndex()) {
            if (number in tried) continue
            for (answer in option.targets) {
                if (answer in conflicts) continue
                val available = when (answer) {
                    is Phrase -> {
                        val tokens = words[answer.of]?.let(Fold::tokens).orEmpty()
                        val run = Fold.tokens(answer.words)
                        val found = run.isNotEmpty() && tokens.asSequence().windowed(run.size).any { it == run }
                        if (found) sources[answer.of] = tokens
                        found
                    }
                    is SetOf -> (answer.items.size in 2..capacity && unique.containsAll(answer.items))
                        .also { if (it) sets.add(answer) }
                    EmptyAnswer -> true
                    is Details -> answer.of in panels
                    else -> continue
                }
                if (available) offer(answer) else missing++
            }
        }

        // Sample without building all substrings. A cyclic pass can still find rare unbound runs.
        var remaining = 3
        for ((source, tokens) in seed.fork("items").shuffled(sources.entries.toList()).first) {
            val start = seed.fork("start").nextInt(tokens.size).first
            val lengths = seed.fork("lengths").shuffled(listOf(1, 2, 3)).first
            for (offset in tokens.indices) {
                val i = (start + offset) % tokens.size
                for (length in lengths) {
                    if (i + length > tokens.size) continue
                    val miss = Phrase(source, tokens.subList(i, i + length).joinToString(" "))
                    if (miss in all || miss in offered) continue
                    offer(miss)
                    remaining--
                    if (remaining == 0) break
                }
                if (remaining == 0) break
            }
            if (remaining == 0) break
        }
        val order = seed.fork("chips").shuffled(unique).first
        var larger = false
        for (answer in sets) {
            val members = order.filter { it in answer.items }
            if (!larger && members.size < capacity) {
                for (extra in order) {
                    if (extra in answer.items) continue
                    val miss = SetOf(members + extra)
                    if (miss in all) continue
                    offer(miss)
                    larger = true
                    break
                }
            }
            for (part in listOf(members.take(1), members.drop(1))) {
                val miss = SetOf(part)
                if (miss !in all) offer(miss)
            }
        }
        if (offered.any { it is Details }) {
            seed.fork("panels").shuffled(panels.distinct()).first.firstOrNull { Details(it) !in all }
                ?.let { offer(Details(it)) }
        }
        val moves = offered.map { target ->
            val owner = owners[target]
            val key = owner?.let { OptionKey(index, it) }
            val right = owner != null && question.options[owner].result == ChoiceResult.RIGHT
            Move(Input.Submit(index, target), MoveKind.TARGET, key, right)
        }
        return Batch(moves, overflow, missing, conflicts.size)
    }
}
