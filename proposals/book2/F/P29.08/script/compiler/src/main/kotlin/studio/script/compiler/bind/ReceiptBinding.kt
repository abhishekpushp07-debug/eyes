package studio.script.compiler.bind

import java.text.Normalizer
import studio.kernel.ContactId
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.model.ir.OptionDef

internal object ReceiptBinding {
    enum class State { SENT, DELIVERED, READ }
    data class Receipt(val state: State, val delayMs: Long)
    data class Line(val sender: ContactId, val text: String)

    /** Lowering resolves overrides and inference into say. Later outcome beats are separate anchors. */
    fun optionLine(player: ContactId, options: List<OptionDef>, selected: Int?): Line? {
        val option = selected?.let(options::getOrNull) ?: return null
        return option.say?.takeIf { it.isNotBlank() }?.let { Line(player, it) }
    }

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
        if (words.isEmpty() || narration.isEmpty()) return Outcome.Ok(bound)
        fun nfc(text: String) = Normalizer.normalize(text, Normalizer.Form.NFC)
        val beats = narration.map(::nfc)
        for ((phrase, expected) in words) {
            if (phrase.isBlank() || state == expected) continue
            // Consume the left delimiter as a code point. A lookbehind can split a surrogate pair.
            val word = """\p{L}\p{M}\p{N}_"""
            val literal = Regex.escape(nfc(phrase))
            val match = Regex("(?:^|[^$word])$literal(?![$word])", RegexOption.IGNORE_CASE)
            if (beats.any(match::containsMatchIn)) {
                val warning = Problem(ProblemCode.BIND_INVALID, Severity.WARNING, "BIND_RECEIPT_MISMATCH", ref)
                return Outcome.Ok(bound, listOf(warning))
            }
        }
        return Outcome.Ok(bound)
    }
}
