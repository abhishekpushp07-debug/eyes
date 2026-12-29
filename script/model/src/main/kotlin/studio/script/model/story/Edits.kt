package studio.script.model.story

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.model.FrozenListSerializer
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext

/**
 * The system line at [item] changes the message at [of]. Its kind says how: [EDITED] brings new words in its
 * field [WORDS], [DELETED] takes the message down. A negative [of] is a message from before the episode.
 */
@Serializable
public data class Edit(
    val item: Int,
    val of: Int,
) {
    public companion object {
        public const val EDITED: String = "msg.edited"
        public const val DELETED: String = "msg.deleted"
        public const val WORDS: String = "text"
    }
}

/** The table `edits` of an episode. A system line that no row names keeps its meaning of before. */
@Serializable
public data class EditTable(
    @Serializable(with = FrozenListSerializer::class)
    val edits: List<Edit> = emptyList(),
) {
    public fun encode(): JsonObject = Json.encodeToJsonElement(serializer(), this) as JsonObject

    /** Everything a compiler or a pack reader must refuse. [ops] is the episode the rows point into. */
    public fun problems(ops: List<Op>): List<Problem> {
        val contexts = ops.runningFold<Op, OpContext?>(null) { before, op -> (op as? Op.Enter)?.context ?: before }
        val twice = edits.groupBy { it.item }.filterValues { it.size > ONCE }.keys
        return twice.map { refuse("Line $it changes two messages") } +
            edits.mapNotNull { edit -> edit.fault(ops, contexts)?.let { refuse("Line ${edit.item} $it") } }
    }

    private fun Edit.fault(
        ops: List<Op>,
        contexts: List<OpContext?>,
    ): String? {
        val event = (ops.getOrNull(item) as? Op.Sys)?.event
        return when {
            event?.kind != Edit.EDITED && event?.kind != Edit.DELETED -> "must be '${Edit.EDITED}' or '${Edit.DELETED}'"
            event.kind == Edit.EDITED && event.fields[Edit.WORDS].isNullOrBlank() -> "brings no new words"
            of < FIRST -> null
            ops.getOrNull(of) !is Op.Say -> "must change a message, not line $of"
            of > item -> "changes line $of, which comes later"
            contexts[of] != contexts[item] -> "changes line $of of another thread"
            else -> null
        }
    }

    public companion object {
        public const val NAME: String = "edits"
        private const val FIRST = 0
        private const val ONCE = 1

        /** An episode without the table has an empty one. */
        public fun read(table: JsonObject?): Outcome<EditTable> =
            try {
                Outcome.Ok(table?.let { Json.decodeFromJsonElement(serializer(), it) } ?: EditTable())
            } catch (failure: SerializationException) {
                Outcome.Err(listOf(refuse("The edits table cannot be read: ${failure.message}")))
            }

        private fun refuse(text: String) = Problem(ProblemCode.BIND_INVALID, Severity.ERROR, text)
    }
}
