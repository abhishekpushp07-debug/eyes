package studio.script.compiler.bind

import java.text.Normalizer
import studio.kernel.ContactId
import studio.kernel.FlagId
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.kernel.StoryInstant
import studio.script.compiler.ast.Item
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef

internal object ReceiptBinding {
    enum class State { SENT, DELIVERED, READ }
    data class Receipt(val state: State, val delayMs: Long)
    data class Line(val sender: ContactId, val text: String)

    data class OptionAnchor(val ref: SourceRef, val line: Line?)

    /** A pass has no anchor. A silent selection still has a source for NO_LINE diagnostics. */
    fun timeoutAnchor(
        player: ContactId,
        source: Item.Choice,
        fields: DeadlineFields,
        program: List<Op>,
        refs: List<SourceRef>,
        interactions: List<InteractionDef>,
        now: StoryInstant,
        nextMainTime: StoryInstant?,
        priorFlags: Set<FlagId>,
        state: ContinuationState,
    ): Outcome<OptionAnchor?> {
        fun invalid() = Outcome.Err(
            listOf(Problem(ProblemCode.BIND_INVALID, Severity.ERROR, "BIND_RECEIPT_ANCHOR", source.ref)),
        )
        if (refs.size != program.size) return invalid()
        val pc = refs.indices.singleOrNull { refs[it] == source.ref && program[it] is Op.Ask } ?: return invalid()
        val ask = program[pc] as Op.Ask
        val choice = interactions.getOrNull(ask.interaction) ?: return invalid()
        val options = source.options
        if (choice.prompt != source.prompt || options.size != choice.options.size) return invalid()
        val anchors = mutableSetOf(source.ref)
        for ((i, option) in options.withIndex()) {
            if (!anchors.add(option.ref)) return invalid()
            val lowered = choice.options[i]
            if (option.label != lowered.label || option.result.name != lowered.result.name) return invalid()
        }
        return DeadlineBinding.bind(
            fields, source.ref, program, pc, interactions, now, nextMainTime, priorFlags, state,
        ).map { deadline ->
            deadline.optionIndex?.let { index ->
                OptionAnchor(options[index].ref, optionLine(player, choice.options, index))
            }
        }
    }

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
