@file:UseSerializers(AppIdSerializer::class)

package studio.script.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.UseSerializers
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import studio.kernel.AppId
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.model.ir.Op
import studio.script.model.ir.StreamCue
import studio.script.model.ir.StreamCueKind

/** A broadcast on [app], as an ordered list of script lines. It exists only where its opening line is revealed. */
@Serializable
public data class StreamDef(
    val id: String,
    val app: AppId,
    @Serializable(with = FrozenListSerializer::class)
    val cues: List<StreamCue>,
) {
    public fun problems(ops: List<Op>): List<Problem> =
        buildList {
            val opens = cues.count { it.kind == StreamCueKind.Open }
            if (opens != ONCE || cues.first().kind != StreamCueKind.Open) add(refuse("'$id' must open once, first"))
            if (cues.zipWithNext { one, next -> next.item < one.item }.any { it }) add(refuse("'$id' runs backwards"))
            for (cue in cues) {
                if (cue.item !in ops.indices) add(refuse("'$id' points at line ${cue.item}, outside the episode"))
                if ((cue.kind == StreamCueKind.Effect) != (cue.effect != null)) {
                    add(refuse("'$id', line ${cue.item}: an effect cue names an effect, and no other cue does"))
                }
            }
        }

    /** The table `stream` of an episode. */
    @Serializable
    private data class Table(
        @Serializable(with = FrozenListSerializer::class)
        val streams: List<StreamDef> = emptyList(),
    )

    public companion object {
        public const val NAME: String = "stream"
        private const val ONCE = 1

        public fun table(streams: List<StreamDef>): JsonObject =
            Json.encodeToJsonElement(Table.serializer(), Table(streams)) as JsonObject

        public fun read(table: JsonObject?): Outcome<List<StreamDef>> =
            try {
                Outcome.Ok(table?.let { Json.decodeFromJsonElement(Table.serializer(), it).streams }.orEmpty())
            } catch (failure: SerializationException) {
                Outcome.Err(listOf(refuse("The stream table cannot be read: ${failure.message}")))
            }

        private fun refuse(text: String) = Problem(ProblemCode.BIND_INVALID, Severity.ERROR, text)
    }
}
