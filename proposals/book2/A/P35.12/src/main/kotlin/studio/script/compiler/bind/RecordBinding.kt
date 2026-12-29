package studio.script.compiler.bind

import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.report.DecisionLedger
import studio.script.compiler.report.DecisionLedger.Kind
import studio.script.model.MeterDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution

/** Compiler-only listing. The adapter must supply all final bindings in AST order. */
internal object RecordBinding {
    data class Input(val ast: EpisodeAst, val choices: List<Bound>)
    data class Bound(
        val source: Item.Choice,
        val index: Int,
        val present: Presentation,
        val resolve: Resolution,
        val record: Boolean? = null,
        val shorthand: Boolean = false,
    )

    enum class Reason { CARRIED, PROMISE, OVERRIDE }
    enum class Warning { NONE_LISTED, MORE_THAN_EIGHT }

    class Entry(
        val index: Int,
        val line: Int,
        val reason: Reason,
        private val incoming: List<Int>,
    ) {
        /** Only revealed messages from this conversation and edition at the original decision are eligible. */
        fun incomingLine(deliveredInContext: Set<Int>): Int? = incoming.lastOrNull { it in deliveredInContext }
    }

    class Listing(val episode: Int, val entries: List<Entry>) {
        val warning: Warning? = when {
            entries.isEmpty() -> Warning.NONE_LISTED
            entries.size > 8 -> Warning.MORE_THAN_EIGHT
            else -> null
        }

        val report: String = buildString {
            appendLine("episode=$episode")
            for (entry in entries) appendLine("index=${entry.index} line=${entry.line} reason=${entry.reason}")
            if (warning != null) appendLine("warning=$warning")
        }
    }

    fun build(episodes: List<Input>, meters: List<MeterDef> = emptyList()): Outcome<List<Listing>> {
        val ledger = DecisionLedger.build(episodes.map { it.ast }, meters)
        if (ledger.problems.isNotEmpty()) return Outcome.Err(ledger.problems)
        val reasons = mutableMapOf<Pair<Int, Int>, Reason>()
        for (flag in ledger.flags.values) {
            val reason = when (flag.kind) {
                Kind.CARRIED -> Reason.CARRIED
                Kind.PROMISE -> Reason.PROMISE
                else -> continue
            }
            for (setter in flag.setters) {
                val key = setter.episode to setter.choiceLine
                if (reasons[key] != Reason.CARRIED) reasons[key] = reason
            }
        }
        val result = mutableListOf<Listing>()
        for ((ast, choices) in episodes.sortedBy { it.ast.number }) {
            val incoming = mutableListOf<Int>()
            val listed = mutableListOf<Entry>()
            val indexes = mutableSetOf<Int>()
            val iterator = choices.iterator()
            var lastLine = 0
            for (item in ast.items) {
                if (item.ref.line <= lastLine) return invalid()
                lastLine = item.ref.line
                if (item is Item.Message && !item.me && item.text.isNotBlank()) incoming += lastLine
                if (item !is Item.Choice) continue
                if (!iterator.hasNext()) return invalid()
                val bound = iterator.next()
                if (bound.source !== item || bound.index < 0 || !indexes.add(bound.index)) return invalid()
                if (!bound.eligible() || bound.record == false) continue
                val reason = if (bound.record == true) Reason.OVERRIDE else reasons[ast.number to lastLine] ?: continue
                val shorthand = bound.shorthand || item.prompt.trim().equals("Reply", ignoreCase = true)
                listed += Entry(bound.index, lastLine, reason, if (shorthand) incoming.toList() else emptyList())
            }
            if (iterator.hasNext()) return invalid()
            result += Listing(ast.number, java.util.List.copyOf(listed))
        }
        return Outcome.Ok(java.util.List.copyOf(result))
    }

    private fun Bound.eligible(): Boolean = resolve == Resolution.COMMIT && when (present) {
        Presentation.CARD, Presentation.DIALOG, Presentation.REPLY -> true
        Presentation.PROOF, Presentation.ACTION, Presentation.TOOL -> false
    }

    private fun invalid() = Outcome.Err(listOf(Problem(
        ProblemCode.BIND_INVALID,
        Severity.ERROR,
        "Match each source choice in order to a distinct interaction in this episode.",
    )))
}
