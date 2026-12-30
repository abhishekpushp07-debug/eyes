package studio.script.compiler.bind

import studio.kernel.FlagId
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.resolve.authoredClock
import studio.script.compiler.sem.EventDef
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.Resolution

internal data class DeadlineFields(
    val deadline: Any?,
    val onTimeout: String,
    val seconds: Int? = null,
    val allowWrongTimeout: Boolean = false,
)

/** One reachable VM state. Page count comes from the same lowered pack as the operations. */
internal data class ContinuationState(
    val pageCount: Int,
    val completedPages: Set<Int> = emptySet(),
    val attemptedInteractions: Set<Int> = emptySet(),
)

internal data class DeadlineBinding(
    val closesAt: StoryInstant?,
    val seconds: Int?,
    val optionIndex: Int?,
) {
    companion object {
        private val clock = Regex("[0-9]{2}:[0-9]{2}")

        /** Join LoweringRun's parallel op/source lists to TimeResolver's per-item instants. */
        fun bindResolved(
            fields: DeadlineFields,
            ref: SourceRef,
            episode: EpisodeAst,
            times: Map<SourceRef, StoryInstant>,
            classify: (String) -> EventDef?,
            program: List<Op>,
            refs: List<SourceRef>,
            interactions: List<InteractionDef>,
            priorFlags: Set<FlagId>,
            state: ContinuationState = ContinuationState(0),
        ): Outcome<DeadlineBinding> {
            fun invalid() = Outcome.Err(listOf(
                Problem(ProblemCode.BIND_INVALID, Severity.ERROR, "BIND_DEADLINE_INVALID", ref),
            ))
            if (refs.size != program.size) return invalid()
            val pc = refs.indices.singleOrNull { refs[it] == ref && program[it] is Op.Ask } ?: return invalid()
            val ask = program[pc] as Op.Ask
            val choice = interactions.getOrNull(ask.interaction) ?: return invalid()
            val now = times[ref] ?: return invalid()
            var depth = 0
            var found = false
            var next: StoryInstant? = null
            for (item in episode.items) {
                when {
                    item.ref == ref -> {
                        if (found || item !is Item.Choice) return invalid()
                        if (item.prompt != choice.prompt || item.options.size != choice.options.size) return invalid()
                        for ((index, option) in item.options.withIndex()) {
                            val lowered = choice.options[index]
                            if (option.label != lowered.label || option.result.name != lowered.result.name) {
                                return invalid()
                            }
                        }
                        found = true
                    }
                    item is Item.BranchOpen -> depth++
                    item is Item.BranchClose -> if (--depth < 0) return invalid()
                    found && depth == 0 && next == null && item.authoredClock(classify) != null ->
                        next = times[item.ref] ?: return invalid()
                }
            }
            if (!found || depth != 0) return invalid()
            return bind(fields, ref, program, pc, interactions, now, next, priorFlags, state)
        }

        /** Bind at a resolved Ask. Branch targets are absolute indices in the full program. */
        fun bind(
            fields: DeadlineFields,
            ref: SourceRef,
            program: List<Op>,
            pc: Int,
            interactions: List<InteractionDef>,
            now: StoryInstant,
            nextMainTime: StoryInstant?,
            priorFlags: Set<FlagId>,
            state: ContinuationState = ContinuationState(0),
        ): Outcome<DeadlineBinding> {
            fun fail(code: String = "BIND_DEADLINE_INVALID") =
                Outcome.Err(listOf(Problem(ProblemCode.BIND_INVALID, Severity.ERROR, code, ref)))

            val ask = program.getOrNull(pc) as? Op.Ask ?: return fail()
            val choice = interactions.getOrNull(ask.interaction) ?: return fail()
            if (choice.resolve == Resolution.RETRY) return fail("BIND_DEADLINE_RETRY")
            if (choice.options.isEmpty() || fields.onTimeout.isBlank()) return fail()
            val closes: StoryInstant?
            val seconds: Int?
            when (val raw = fields.deadline) {
                is String -> {
                    if (!clock.matches(raw)) return fail()
                    val time = StoryClock.parse(raw).getOrNull() ?: return fail()
                    val delta = time.minuteOfDay - now.clock.minuteOfDay
                    if (delta <= 0) return fail("BIND_DEADLINE_PAST")
                    if (now.epochMinute > Long.MAX_VALUE - delta) return fail()
                    closes = now + delta.toLong()
                    if (nextMainTime != null && closes > nextMainTime) return fail("BIND_DEADLINE_LATE")
                    seconds = fields.seconds
                }
                is Int -> {
                    if (fields.seconds != null) return fail()
                    closes = null
                    seconds = raw
                }
                else -> return fail()
            }
            if (seconds != null && seconds <= 0) return fail()
            if (fields.onTimeout == "none") {
                if (!hasContinuation(program, pc, ask.interaction, priorFlags, interactions, state)) {
                    return fail("BIND_TIMEOUT_NO_PATH")
                }
                return Outcome.Ok(DeadlineBinding(closes, seconds, null))
            }
            val index = choice.options.indices.singleOrNull {
                choice.options[it].label.startsWith(fields.onTimeout)
            } ?: return fail("BIND_TIMEOUT_OPTION")
            if (choice.options[index].result == ChoiceResult.WRONG && !fields.allowWrongTimeout) {
                return fail("BIND_TIMEOUT_WRONG")
            }
            return Outcome.Ok(DeadlineBinding(closes, seconds, index))
        }

        // Passing sets no new flags. Follow only the reachable arm until a blocking choice, page or ending.
        private fun hasContinuation(
            program: List<Op>,
            ask: Int,
            current: Int,
            flags: Set<FlagId>,
            interactions: List<InteractionDef>,
            state: ContinuationState,
        ): Boolean {
            var cursor = ask + 1
            while (cursor in program.indices) {
                val next = when (val op = program[cursor]) {
                    is Op.Jump -> op.to
                    is Op.JumpUnless -> {
                        // Execution.jump validates the target even on fallthrough.
                        if (op.to <= cursor || op.to >= program.size) return false
                        if (op.expr.holds(flags)) cursor + 1 else op.to
                    }
                    is Op.Enter, is Op.Hold, is Op.Say, is Op.Sys, is Op.Narrate, is Op.Scene, is Op.Grant -> cursor + 1
                    is Op.Lock -> if (op.endsEpisode) return true else cursor + 1
                    is Op.Ask -> {
                        val nextAsk = interactions.getOrNull(op.interaction) ?: return false
                        // The current attempt exists before the timeout fires, even on a pass.
                        if (op.interaction != current && op.interaction !in state.attemptedInteractions &&
                            nextAsk.resolve != Resolution.OPTIONAL
                        ) return true
                        cursor + 1
                    }
                    is Op.Page -> {
                        // OpsBlock skips completed pages before it looks in the pack.
                        if (op.page !in state.completedPages) return op.page in 0 until state.pageCount
                        cursor + 1
                    }
                }
                if (next <= cursor) return false
                cursor = next
            }
            return false
        }
    }
}
