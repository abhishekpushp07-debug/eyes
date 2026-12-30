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
        ): Outcome<DeadlineBinding> {
            fun invalid() = Outcome.Err(listOf(
                Problem(ProblemCode.BIND_INVALID, Severity.ERROR, "BIND_DEADLINE_INVALID", ref),
            ))
            if (refs.size != program.size) return invalid()
            val pc = refs.indices.singleOrNull { refs[it] == ref && program[it] is Op.Ask } ?: return invalid()
            val now = times[ref] ?: return invalid()
            var depth = 0
            var found = false
            var next: StoryInstant? = null
            for (item in episode.items) {
                when {
                    item.ref == ref -> {
                        if (found || item !is Item.Choice) return invalid()
                        found = true
                    }
                    item is Item.BranchOpen -> depth++
                    item is Item.BranchClose -> if (--depth < 0) return invalid()
                    found && depth == 0 && next == null && item.authoredClock(classify) != null ->
                        next = times[item.ref] ?: return invalid()
                }
            }
            if (!found || depth != 0) return invalid()
            return bind(fields, ref, program, pc, interactions, now, next, priorFlags)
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
                if (!hasContinuation(program, pc, priorFlags, interactions)) return fail("BIND_TIMEOUT_NO_PATH")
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

        // Passing sets no new flags. Follow only the reachable arm until a concrete continuation.
        private fun hasContinuation(
            program: List<Op>,
            ask: Int,
            flags: Set<FlagId>,
            interactions: List<InteractionDef>,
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
                    is Op.Enter, is Op.Hold -> cursor + 1
                    is Op.Ask -> return op.interaction in interactions.indices
                    else -> return true
                }
                if (next <= cursor) return false
                cursor = next
            }
            return false
        }
    }
}
