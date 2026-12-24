package studio.engine.vm

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import studio.script.model.LexKeys
import studio.script.model.Lexicons

internal fun Execution.hint(input: Input.Hint): String? {
    val index = input.interaction
    if (open(index) == null) return "Interaction is not open for a hint"
    val pending = world.pending
    val record = pending.attempt(index)
    val hints = pack.choiceDirection(index)?.get("hints") as? JsonArray
    val text =
        when {
            !hints.isNullOrEmpty() -> (hints.getOrNull(record.hints) as? JsonPrimitive)?.content
            record.hints == NONE -> world.lexicon[LexKeys.HINT_DEFAULT] ?: Lexicons.defaults.text(LexKeys.HINT_DEFAULT)
            else -> null
        } ?: return null
    val next = record.copy(hints = record.hints.inc())
    world = world.copy(pending = pending.update(index, next))
    recordInput(input)
    emits.add(Emit.HintRevealed(index, text))
    return null
}

private const val NONE = 0
