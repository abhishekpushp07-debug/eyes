package studio.script.compiler.bind

import studio.kernel.ContactId
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef

internal object ReceiptBinding {
    enum class State { SENT, DELIVERED, READ }
    data class Receipt(val state: State, val delayMs: Long)
    data class Line(val sender: ContactId, val text: String)

    /** The caller supplies the actual sent line after option speech resolution, never a fallback label. */
    fun bind(
        ref: SourceRef,
        player: ContactId,
        line: Line?,
        ticks: Boolean,
        receipt: String?,
        delayMs: Long? = null,
        narration: List<String> = emptyList(),
        words: Map<String, State> = emptyMap(),
    ): Outcome<Receipt?> {
        fun reject(code: String) = Outcome.Err(
            listOf(Problem(ProblemCode.BIND_INVALID, Severity.ERROR, "BIND_RECEIPT_$code", ref)),
        )
        if (receipt == null && delayMs == null) return Outcome.Ok(null)
        if (line == null || line.text.isBlank()) return reject("NO_LINE")
        if (line.sender != player) return reject("NOT_PLAYER")
        val state = State.entries.firstOrNull { it.name.lowercase() == receipt } ?: return reject("STATE")
        if (state == State.READ && !ticks) return reject("NO_TICKS")
        if (delayMs != null && delayMs < 0) return reject("DELAY")
        val bound = Receipt(state, delayMs ?: 0L)
        for ((phrase, expected) in words) {
            if (phrase.isBlank() || state == expected) continue
            val boundary = """[\p{L}\p{M}\p{N}_]"""
            val match = Regex("(?<!$boundary)${Regex.escape(phrase)}(?!$boundary)", RegexOption.IGNORE_CASE)
            if (narration.any(match::containsMatchIn)) {
                val warning = Problem(ProblemCode.BIND_INVALID, Severity.WARNING, "BIND_RECEIPT_MISMATCH", ref)
                return Outcome.Ok(bound, listOf(warning))
            }
        }
        return Outcome.Ok(bound)
    }
}
