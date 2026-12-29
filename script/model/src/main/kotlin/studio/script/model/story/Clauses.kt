@file:UseSerializers(AssetIdSerializer::class, ContactIdSerializer::class)

package studio.script.model.story

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.script.model.AssetIdSerializer
import studio.script.model.ContactIdSerializer
import studio.script.model.FrozenListSerializer

/** A piece of a statement. [slot] pieces shut each other out; [says] names what a rule or a ledger may look for. */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
public data class Clause(
    val id: String,
    val text: String,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val slot: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @Serializable(with = FrozenListSerializer::class)
    val says: List<String> = emptyList(),
)

/** What the paper itself insists on before it can be signed. [why] is the sentence the player reads when it does not hold. */
@Serializable
public sealed interface ClauseRule {
    public val says: String
    public val why: String

    @Serializable
    @SerialName("needs")
    public data class Needs(
        override val says: String,
        override val why: String,
    ) : ClauseRule

    @Serializable
    @SerialName("bars")
    public data class Bars(
        override val says: String,
        override val why: String,
    ) : ClauseRule
}

/**
 * Everything one composed text can be, for the question [ask]. The order of [clauses] is the order on the paper,
 * except in a reply, which reads in the order the words were picked.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
@Suppress("LongParameterList")
public data class Statement(
    val ask: Int,
    val kind: Kind,
    @Serializable(with = FrozenListSerializer::class)
    val clauses: List<Clause>,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @Serializable(with = FrozenListSerializer::class)
    val rules: List<ClauseRule> = emptyList(),
    /** The signed paper this becomes. A reply is sent as a message and becomes none. */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val paper: Paper? = null,
    /** How many words were asked for. A longer reply can be sent; what it gives away is the story's business. */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val words: Int? = null,
    /** Written with a pen: a line taken back stays on the paper, struck out. */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val pen: Boolean = false,
) {
    @Serializable
    public enum class Kind { STATEMENT, REPLY }

    /** The printed form around the clauses. */
    @Serializable
    public data class Paper(
        val id: AssetId,
        val title: String,
        val by: ContactId,
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        @Serializable(with = FrozenListSerializer::class)
        val head: List<String> = emptyList(),
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        @Serializable(with = FrozenListSerializer::class)
        val foot: List<String> = emptyList(),
    )
}

/** Table `clauses` of an episode: one [Statement] for each composed answer, by its id. */
public object Clauses {
    public const val TABLE: String = "clauses"

    /** A record this build cannot read is left out: its question then plays through the option list. */
    public fun read(tables: Map<String, JsonObject>): Map<String, Statement> =
        buildMap {
            for ((id, record) in tables[TABLE].orEmpty()) {
                val statement = runCatching { Json.decodeFromJsonElement(Statement.serializer(), record) }
                statement.getOrNull()?.let { put(id, it) }
            }
        }
}
